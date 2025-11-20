package com.learningsystemdesign.loadbalancer.server;

import com.learningsystemdesign.loadbalancer.backend.Backend;
import com.learningsystemdesign.loadbalancer.backend.BackendManager;
import com.learningsystemdesign.loadbalancer.health.HealthChecker;
import com.learningsystemdesign.loadbalancer.proxy.HttpForwarder;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Handles incoming HTTP requests to the load balancer.
 * 
 * Key Learning:
 * - Request routing logic
 * - Backend selection
 * - Error handling
 * - Passive health checks (Phase 3)
 * 
 * Flow:
 * 1. Receive request from client
 * 2. Select backend using BackendManager
 * 3. Forward request using HttpForwarder
 * 4. Record success/failure for passive health checks
 * 5. Return response to client
 */
public class RequestHandler implements HttpHandler {
    private static final Logger logger = LoggerFactory.getLogger(RequestHandler.class);
    
    private final BackendManager backendManager;
    private final HttpForwarder httpForwarder;
    private final HealthChecker healthChecker; // Phase 3: For passive health checks
    
    public RequestHandler(BackendManager backendManager, HttpForwarder httpForwarder, HealthChecker healthChecker) {
        this.backendManager = backendManager;
        this.httpForwarder = httpForwarder;
        this.healthChecker = healthChecker;
    }
    
    /**
     * Handle incoming HTTP request.
     * 
     * Interview Question: What happens when a request arrives?
     * 1. Select a backend (load balancing algorithm)
     * 2. Forward request to selected backend
     * 3. Return response to client
     * 4. Handle errors gracefully
     */
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().toString();
        String clientIp = exchange.getRemoteAddress().getAddress().getHostAddress();
        
        logger.debug("Received {} {} from {}", method, path, clientIp);
        
        try {
            // Special endpoint for health check (Phase 3 will expand this)
            if (path.equals("/health")) {
                handleHealthCheck(exchange);
                return;
            }
            
            // Special endpoint for stats (Phase 8 will expand this)
            if (path.equals("/stats")) {
                handleStats(exchange);
                return;
            }
            
            // Phase 3: Health check stats endpoint
            if (path.equals("/health/stats")) {
                handleHealthStats(exchange);
                return;
            }
            
            // Select backend using load balancing algorithm
            // Phase 4: Pass client IP for IP_HASH algorithm
            Backend backend = backendManager.selectBackend(clientIp);
            
            if (backend == null) {
                // No healthy backends available
                logger.error("No healthy backends available for {} {}", method, path);
                sendError(exchange, 503, "Service Unavailable: No healthy backends");
                return;
            }
            
            // Forward request to selected backend
            // Phase 3: HttpForwarder will report success/failure to healthChecker for passive monitoring
            httpForwarder.forward(exchange, backend, healthChecker);
            
        } catch (Exception e) {
            logger.error("Error handling request {} {}: {}", method, path, e.getMessage(), e);
            sendError(exchange, 500, "Internal Server Error: " + e.getMessage());
        }
    }
    
    /**
     * Handle health check endpoint.
     * Interview: Discuss importance of load balancer health checks.
     * This allows external systems (like AWS ALB) to monitor our LB.
     */
    private void handleHealthCheck(HttpExchange exchange) throws IOException {
        int healthyBackends = backendManager.getHealthyBackendCount();
        int totalBackends = backendManager.getBackendCount();
        
        String response;
        int statusCode;
        
        if (healthyBackends > 0) {
            response = String.format("OK: %d/%d backends healthy", healthyBackends, totalBackends);
            statusCode = 200;
        } else {
            response = String.format("UNHEALTHY: %d/%d backends healthy", healthyBackends, totalBackends);
            statusCode = 503;
        }
        
        sendResponse(exchange, statusCode, response);
    }
    
    /**
     * Handle stats endpoint.
     * Phase 5: Added connection pool statistics.
     * Phase 8 will make this much more comprehensive.
     */
    private void handleStats(HttpExchange exchange) throws IOException {
        StringBuilder stats = new StringBuilder();
        stats.append("=== Load Balancer Statistics ===\n\n");
        stats.append(String.format("Total Backends: %d\n", backendManager.getBackendCount()));
        stats.append(String.format("Healthy Backends: %d\n\n", backendManager.getHealthyBackendCount()));
        
        // Phase 5: Connection pool statistics
        stats.append("Connection Pool:\n");
        stats.append("  ").append(httpForwarder.getConnectionPoolStats()).append("\n\n");
        
        stats.append("Backend Details:\n");
        for (Backend backend : backendManager.getAllBackends()) {
            stats.append(String.format("  - %s: healthy=%s, connections=%d, requests=%d, errors=%d (%.2f%%)\n",
                backend.getId(),
                backend.isHealthy(),
                backend.getActiveConnections(),
                backend.getTotalRequests(),
                backend.getTotalErrors(),
                backend.getErrorRate() * 100
            ));
        }
        
        sendResponse(exchange, 200, stats.toString());
    }
    
    /**
     * Send a simple text response.
     */
    private void sendResponse(HttpExchange exchange, int statusCode, String message) 
            throws IOException {
        byte[] response = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain");
        exchange.sendResponseHeaders(statusCode, response.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response);
        }
    }
    
    /**
     * Handle health check statistics endpoint (Phase 3).
     */
    private void handleHealthStats(HttpExchange exchange) throws IOException {
        String stats = healthChecker.getHealthStats();
        sendResponse(exchange, 200, stats);
    }
    
    /**
     * Send error response.
     */
    private void sendError(HttpExchange exchange, int statusCode, String message) 
            throws IOException {
        logger.warn("Sending error response: {} - {}", statusCode, message);
        sendResponse(exchange, statusCode, message);
    }
}

