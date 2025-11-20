package com.learningsystemdesign.loadbalancer.proxy;

import com.learningsystemdesign.loadbalancer.backend.Backend;
import com.learningsystemdesign.loadbalancer.health.HealthChecker;
import com.sun.net.httpserver.HttpExchange;
import org.apache.hc.client5.http.classic.methods.*;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ConnectionKeepAliveStrategy;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HeaderElement;
import org.apache.hc.core5.http.HttpResponse;
import org.apache.hc.core5.http.message.MessageSupport;
import org.apache.hc.core5.http.protocol.HttpContext;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.TimeValue;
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
 * Phase 5: Connection Management
 * - Connection pooling for reusing connections
 * - Keep-alive strategy for persistent connections
 * - Connection eviction for cleaning up stale connections
 * - Advanced timeout configuration
 * 
 * Key Learning:
 * - HTTP request/response forwarding
 * - Connection pooling benefits and configuration
 * - Keep-alive and connection reuse
 * - Header propagation
 * - Request body handling
 * - Error handling and timeouts
 * 
 * Interview Topics:
 * - Why use Apache HttpClient instead of HttpURLConnection?
 * - Connection pooling benefits: avoid TCP handshake, reduce latency
 * - Keep-alive strategy: when to reuse connections
 * - Connection pool sizing: how to determine max connections
 * - Connection timeout vs socket timeout vs request timeout
 * - How to handle request/response bodies?
 * - Which headers should NOT be forwarded? (Hop-by-hop headers)
 */
public class HttpForwarder {
    private static final Logger logger = LoggerFactory.getLogger(HttpForwarder.class);
    
    // Phase 5: Connection pool configuration
    // Interview Question: How to size connection pool?
    // Answer: Based on expected concurrency and backend capacity
    private static final int MAX_TOTAL_CONNECTIONS = 200;
    private static final int MAX_PER_ROUTE_CONNECTIONS = 50;
    private static final int DEFAULT_KEEP_ALIVE_MS = 60000; // 60 seconds
    
    private final CloseableHttpClient httpClient;
    private final PoolingHttpClientConnectionManager connectionManager;
    
    // Headers that should NOT be forwarded (hop-by-hop headers)
    // Interview Tip: Discuss HTTP header types
    private static final List<String> HOP_BY_HOP_HEADERS = List.of(
        "Connection", "Keep-Alive", "Proxy-Authenticate", 
        "Proxy-Authorization", "TE", "Trailers", "Transfer-Encoding", "Upgrade"
    );
    
    /**
     * Phase 5: Enhanced constructor with connection pooling.
     * 
     * Interview Details:
     * - Connection pooling avoids creating new TCP connections for each request
     * - Keep-alive reuses connections for multiple requests
     * - Timeouts prevent hanging requests
     * 
     * Benefits:
     * - Reduced latency (no TCP handshake overhead)
     * - Lower resource usage (fewer sockets, threads)
     * - Better throughput (parallel requests)
     * - Connection reuse with keep-alive
     */
    public HttpForwarder(int connectionTimeout, int socketTimeout) {
        // Phase 5: Create connection pool manager
        // Interview Question: Why pooling?
        // Answer: TCP connection setup is expensive (3-way handshake + TLS)
        // Pooling reuses connections, reducing latency by 50-100ms per request
        this.connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
            .setMaxConnTotal(MAX_TOTAL_CONNECTIONS)
            .setMaxConnPerRoute(MAX_PER_ROUTE_CONNECTIONS)
            .build();
        
        logger.info("Connection pool initialized: maxTotal={}, maxPerRoute={}",
            MAX_TOTAL_CONNECTIONS, MAX_PER_ROUTE_CONNECTIONS);
        
        // Configure timeouts
        // Interview Question: Different types of timeouts?
        // - Connection timeout: time to establish TCP connection
        // - Socket timeout (response timeout): time waiting for data
        // - Connection request timeout: time waiting for connection from pool
        Timeout connTimeout = Timeout.of(connectionTimeout, TimeUnit.MILLISECONDS);
        Timeout sockTimeout = Timeout.of(socketTimeout, TimeUnit.MILLISECONDS);
        
        RequestConfig requestConfig = RequestConfig.custom()
            .setConnectionRequestTimeout(connTimeout) // Wait for connection from pool
            .setResponseTimeout(sockTimeout)          // Wait for response data
            .build();
        
        // Phase 5: Custom keep-alive strategy
        // Interview Question: How does keep-alive work?
        // Answer: HTTP/1.1 keep-alive reuses TCP connection for multiple requests
        // Server sends "Connection: keep-alive" and "Keep-Alive: timeout=X"
        // Client keeps connection open for X seconds
        ConnectionKeepAliveStrategy keepAliveStrategy = new ConnectionKeepAliveStrategy() {
            @Override
            public TimeValue getKeepAliveDuration(HttpResponse response, HttpContext context) {
                // Check if server specifies keep-alive timeout
                Header keepAliveHeader = response.getFirstHeader("Keep-Alive");
                if (keepAliveHeader != null) {
                    for (HeaderElement element : MessageSupport.parse(keepAliveHeader)) {
                        String param = element.getName();
                        String value = element.getValue();
                        if (value != null && param.equalsIgnoreCase("timeout")) {
                            try {
                                long timeout = Long.parseLong(value) * 1000;
                                logger.debug("Server keep-alive timeout: {}ms", timeout);
                                return TimeValue.of(timeout, TimeUnit.MILLISECONDS);
                            } catch (NumberFormatException ignore) {
                                // Invalid timeout value, use default
                            }
                        }
                    }
                }
                // Default keep-alive: 60 seconds
                return TimeValue.of(DEFAULT_KEEP_ALIVE_MS, TimeUnit.MILLISECONDS);
            }
        };
        
        // Build HTTP client with pooling and keep-alive
        // Interview Question: Why not create new client per request?
        // Answer: 
        // 1. Connection pooling only works with shared client
        // 2. Client manages pool lifecycle
        // 3. Thread-safe, can be shared across threads
        this.httpClient = HttpClients.custom()
            .setConnectionManager(connectionManager)
            .setDefaultRequestConfig(requestConfig)
            .setKeepAliveStrategy(keepAliveStrategy)
            .evictIdleConnections(TimeValue.ofSeconds(30)) // Close idle connections
            .build();
        
        logger.info("HttpForwarder initialized with connection pooling");
        logger.info("Timeouts - connection: {}ms, socket: {}ms, keep-alive: {}ms",
            connectionTimeout, socketTimeout, DEFAULT_KEEP_ALIVE_MS);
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
     * Phase 5: Get connection pool statistics.
     * 
     * Interview Question: How to monitor connection pool health?
     * Answer: Track metrics like:
     * - Total connections (leased + available)
     * - Leased connections (in use)
     * - Available connections (idle in pool)
     * - Pending requests (waiting for connection)
     * 
     * Useful for:
     * - Detecting connection leaks
     * - Tuning pool size
     * - Identifying bottlenecks
     * - Capacity planning
     */
    public String getConnectionPoolStats() {
        if (connectionManager == null) {
            return "Connection pooling not enabled";
        }
        
        var stats = connectionManager.getTotalStats();
        return String.format(
            "Connection Pool Stats - Total: %d, Leased: %d, Available: %d, Pending: %d, Max: %d",
            stats.getLeased() + stats.getAvailable(),
            stats.getLeased(),
            stats.getAvailable(),
            stats.getPending(),
            stats.getMax()
        );
    }
    
    /**
     * Phase 5: Enhanced close with connection pool cleanup.
     * 
     * Interview Question: Why close connection manager separately?
     * Answer: Connection manager holds resources (threads, sockets)
     * Must be properly closed to avoid resource leaks
     * 
     * Graceful shutdown steps:
     * 1. Close HTTP client (stops accepting new requests)
     * 2. Close connection manager (closes all connections)
     * 3. Log final statistics
     */
    public void close() {
        try {
            // Log final statistics before closing
            if (connectionManager != null) {
                logger.info("Final stats: {}", getConnectionPoolStats());
            }
            
            // Close HTTP client first
            httpClient.close();
            
            // Close connection manager
            if (connectionManager != null) {
                connectionManager.close();
            }
            
            logger.info("HttpForwarder closed (connection pool shut down)");
        } catch (IOException e) {
            logger.error("Error closing HTTP client: {}", e.getMessage());
        }
    }
}

