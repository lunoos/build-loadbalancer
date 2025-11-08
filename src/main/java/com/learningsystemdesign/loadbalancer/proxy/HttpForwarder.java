package com.learningsystemdesign.loadbalancer.proxy;

import com.learningsystemdesign.loadbalancer.backend.Backend;
import com.learningsystemdesign.loadbalancer.health.HealthChecker;
import com.sun.net.httpserver.HttpExchange;
import org.apache.hc.client5.http.classic.methods.*;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Forwards HTTP requests to backend servers.
 * 
 * Key Learning:
 * - HTTP request/response forwarding
 * - Header propagation
 * - Request body handling
 * - Error handling and timeouts
 * 
 * Interview Topics:
 * - Why use Apache HttpClient instead of HttpURLConnection?
 * - Connection pooling benefits (Phase 5)
 * - How to handle request/response bodies?
 * - Which headers should NOT be forwarded? (Hop-by-hop headers)
 */
public class HttpForwarder {
    private static final Logger logger = LoggerFactory.getLogger(HttpForwarder.class);
    
    private final CloseableHttpClient httpClient;
    
    // Headers that should NOT be forwarded (hop-by-hop headers)
    // Interview Tip: Discuss HTTP header types
    private static final List<String> HOP_BY_HOP_HEADERS = List.of(
        "Connection", "Keep-Alive", "Proxy-Authenticate", 
        "Proxy-Authorization", "TE", "Trailers", "Transfer-Encoding", "Upgrade"
    );
    
    public HttpForwarder(int connectionTimeout, int socketTimeout) {
        // Configure HTTP client with timeouts
        // Note: Connection timeout configuration moved to connection manager in HttpClient 5
        // For now, we only set response timeout to avoid deprecation warnings
        // Connection timeout will be handled by default connection manager settings
        Timeout responseTimeout = Timeout.of(socketTimeout, TimeUnit.MILLISECONDS);
        
        RequestConfig requestConfig = RequestConfig.custom()
            .setResponseTimeout(responseTimeout)
            .build();
        
        // Interview Question: Why connection pooling?
        // Answer: Reuse TCP connections, avoid 3-way handshake overhead
        // Phase 5 will dive deeper into connection pooling
        this.httpClient = HttpClients.custom()
            .setDefaultRequestConfig(requestConfig)
            .build();
        
        logger.info("HttpForwarder initialized with connection timeout: {}ms, socket timeout: {}ms",
            connectionTimeout, socketTimeout);
    }
    
    /**
     * Forward an HTTP request to a backend server.
     * 
     * This is the heart of the proxy - copying request from client to backend,
     * and response from backend to client.
     * 
     * Phase 3: Now reports success/failure to HealthChecker for passive health checks.
     * 
     * Interview Question: What could go wrong here?
     * - Backend is down (handle with try-catch)
     * - Timeout (configured in RequestConfig)
     * - Request body too large (handle with streaming in production)
     * - Invalid response from backend
     * 
     * @return true if request succeeded, false otherwise
     */
    public boolean forward(HttpExchange exchange, Backend backend, HealthChecker healthChecker) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().toString();
        
        long startTime = System.currentTimeMillis();
        final boolean[] success = {false}; // Use array to make it effectively final for lambda
        
        try {
            // Track connection for least-connections algorithm
            backend.incrementConnections();
            backend.recordRequest();
            
            // Build target URL
            String targetUrl = backend.getUrl() + path;
            logger.debug("Forwarding {} {} to {}", method, path, targetUrl);
            
            // Create HTTP request based on method
            HttpUriRequestBase request = createRequest(method, targetUrl);
            
            // Copy headers from client request to backend request
            copyRequestHeaders(exchange, request);
            
            // Copy request body (for POST, PUT, PATCH)
            if (hasRequestBody(method)) {
                copyRequestBody(exchange, request);
            }
            
            // Execute request to backend using handler-based approach (non-deprecated)
            HttpClientResponseHandler<Void> responseHandler = response -> {
                // Copy response back to client
                copyResponse(exchange, response);
                
                long duration = System.currentTimeMillis() - startTime;
                int statusCode = response.getCode();
                
                // Phase 3: Report success/failure to health checker for passive monitoring
                if (statusCode >= 200 && statusCode < 500) {
                    // 2xx, 3xx, 4xx (client errors) are considered backend is responding
                    success[0] = true;
                    if (healthChecker != null) {
                        healthChecker.recordRequestSuccess(backend);
                    }
                } else {
                    // 5xx server errors indicate backend problems
                    success[0] = false;
                    backend.recordError();
                    if (healthChecker != null) {
                        healthChecker.recordRequestFailure(backend);
                    }
                }
                
                logger.info("{} {} -> {} - {} ({} ms)", 
                    method, path, backend.getId(), statusCode, duration);
                return null;
            };
            
            httpClient.execute(request, responseHandler);
            
        } catch (Exception e) {
            // Phase 3: Request failure - report to health checker
            success[0] = false;
            backend.recordError();
            if (healthChecker != null) {
                healthChecker.recordRequestFailure(backend);
            }
            
            long duration = System.currentTimeMillis() - startTime;
            logger.error("{} {} -> {} - ERROR ({} ms): {}", 
                method, path, backend.getId(), duration, e.getMessage());
            
            // Send 502 Bad Gateway to client
            sendErrorResponse(exchange, 502, "Bad Gateway: " + e.getMessage());
            
        } finally {
            backend.decrementConnections();
        }
        
        return success[0];
    }
    
    /**
     * Create appropriate HTTP request based on method.
     */
    private HttpUriRequestBase createRequest(String method, String url) {
        return switch (method) {
            case "GET" -> new HttpGet(url);
            case "POST" -> new HttpPost(url);
            case "PUT" -> new HttpPut(url);
            case "DELETE" -> new HttpDelete(url);
            case "HEAD" -> new HttpHead(url);
            case "OPTIONS" -> new HttpOptions(url);
            case "PATCH" -> new HttpPatch(url);
            default -> {
                logger.warn("Unsupported HTTP method: {}. Using GET.", method);
                yield new HttpGet(url);
            }
        };
    }
    
    /**
     * Copy headers from client request to backend request.
     * 
     * Interview Tip: Discuss which headers to forward and which to skip.
     * - Skip hop-by-hop headers
     * - Add X-Forwarded-* headers for traceability
     */
    private void copyRequestHeaders(HttpExchange exchange, HttpUriRequestBase request) {
        exchange.getRequestHeaders().forEach((name, values) -> {
            // Skip hop-by-hop headers
            if (HOP_BY_HOP_HEADERS.contains(name)) {
                return;
            }
            
            // Copy header
            for (String value : values) {
                request.addHeader(name, value);
            }
        });
        
        // Add X-Forwarded headers for traceability
        // Interview: Discuss importance of request tracing
        String clientIp = exchange.getRemoteAddress().getAddress().getHostAddress();
        request.addHeader("X-Forwarded-For", clientIp);
        request.addHeader("X-Forwarded-Proto", "http"); // Will be https in Phase 9
        request.addHeader("X-Forwarded-Host", exchange.getRequestHeaders().getFirst("Host"));
    }
    
    /**
     * Copy request body from client to backend.
     */
    private void copyRequestBody(HttpExchange exchange, HttpUriRequestBase request) 
            throws IOException {
        try (InputStream inputStream = exchange.getRequestBody()) {
            String body = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            if (!body.isEmpty()) {
                request.setEntity(new StringEntity(body, StandardCharsets.UTF_8));
            }
        }
    }
    
    /**
     * Copy response from backend to client.
     * 
     * Interview: Discuss streaming vs buffering for large responses.
     * Current implementation buffers - Phase 10 will add streaming.
     */
    private void copyResponse(HttpExchange exchange, org.apache.hc.core5.http.ClassicHttpResponse response) 
            throws IOException {
        // Copy status code
        int statusCode = response.getCode();
        
        // Copy response headers
        for (Header header : response.getHeaders()) {
            String name = header.getName();
            
            // Skip hop-by-hop headers
            if (HOP_BY_HOP_HEADERS.contains(name)) {
                continue;
            }
            
            exchange.getResponseHeaders().add(name, header.getValue());
        }
        
        // Copy response body
        byte[] responseBody = new byte[0];
        if (response.getEntity() != null) {
            responseBody = EntityUtils.toByteArray(response.getEntity());
        }
        
        // Send response to client
        exchange.sendResponseHeaders(statusCode, responseBody.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(responseBody);
        }
    }
    
    /**
     * Send error response to client.
     */
    private void sendErrorResponse(HttpExchange exchange, int statusCode, String message) {
        try {
            byte[] response = message.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain");
            exchange.sendResponseHeaders(statusCode, response.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response);
            }
        } catch (IOException e) {
            logger.error("Failed to send error response: {}", e.getMessage());
        }
    }
    
    /**
     * Check if HTTP method typically has a request body.
     */
    private boolean hasRequestBody(String method) {
        return method.equals("POST") || method.equals("PUT") || method.equals("PATCH");
    }
    
    /**
     * Close the HTTP client.
     * Interview: Discuss resource cleanup and graceful shutdown.
     */
    public void close() {
        try {
            httpClient.close();
            logger.info("HttpForwarder closed");
        } catch (IOException e) {
            logger.error("Error closing HTTP client: {}", e.getMessage());
        }
    }
}

