package com.learningsystemdesign.loadbalancer.server;

import com.learningsystemdesign.loadbalancer.backend.BackendManager;
import com.learningsystemdesign.loadbalancer.config.LoadBalancerConfig;
import com.learningsystemdesign.loadbalancer.health.HealthChecker;
import com.learningsystemdesign.loadbalancer.proxy.HttpForwarder;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * Main HTTP server for the load balancer.
 * 
 * Key Learning:
 * - HTTP server setup
 * - Thread pool configuration
 * - Graceful shutdown
 * - Health check integration (Phase 3)
 * 
 * Interview Topics:
 * - Why use thread pools?
 * - How many threads should we use?
 * - Blocking vs non-blocking I/O (Phase 10 will use Netty for NIO)
 * - Health check lifecycle management
 */
public class LoadBalancerServer {
    private static final Logger logger = LoggerFactory.getLogger(LoadBalancerServer.class);
    
    private final LoadBalancerConfig config;
    private final BackendManager backendManager;
    private final HttpForwarder httpForwarder;
    private final HealthChecker healthChecker; // Phase 3: Health checking
    private final HttpServer httpServer;
    
    public LoadBalancerServer(LoadBalancerConfig config) throws IOException {
        this.config = config;
        this.backendManager = new BackendManager(config);
        this.httpForwarder = new HttpForwarder(
            config.getConnectionTimeout(),
            config.getSocketTimeout()
        );
        
        // Phase 3: Initialize health checker
        this.healthChecker = new HealthChecker(
            backendManager.getAllBackends(),
            config.getHealthCheck()
        );
        
        // Create HTTP server
        // Interview: Discuss backlog parameter (max queued connections)
        this.httpServer = HttpServer.create(
            new InetSocketAddress(config.getPort()), 
            100 // backlog - max queued incoming connections
        );
        
        // Set request handler with health checker for passive checks
        RequestHandler requestHandler = new RequestHandler(backendManager, httpForwarder, healthChecker);
        httpServer.createContext("/", requestHandler);
        
        // Configure thread pool
        // Interview Question: How many threads?
        // Answer: Depends on workload. Rule of thumb: 2 * CPU cores for I/O bound
        // Phase 10 will use NIO which doesn't need many threads
        int threadPoolSize = Runtime.getRuntime().availableProcessors() * 2;
        httpServer.setExecutor(Executors.newFixedThreadPool(threadPoolSize));
        
        logger.info("LoadBalancerServer configured on port {} with {} threads", 
            config.getPort(), threadPoolSize);
    }
    
    /**
     * Start the load balancer server.
     */
    public void start() {
        // Phase 3: Start health checker before starting server
        healthChecker.start();
        
        httpServer.start();
        logger.info("╔════════════════════════════════════════════════════════╗");
        logger.info("║     Load Balancer Started Successfully! 🚀            ║");
        logger.info("╠════════════════════════════════════════════════════════╣");
        logger.info("║  Listening on: http://localhost:{}                   ║", config.getPort());
        logger.info("║  Algorithm: {}                            ║", 
            String.format("%-27s", config.getLoadBalancingAlgorithm()));
        logger.info("║  Backends: {}                                          ║", 
            String.format("%-36d", backendManager.getBackendCount()));
        logger.info("║  Health Checks: {}                                    ║", 
            String.format("%-28s", config.getHealthCheck() != null ? "ENABLED ✅" : "DISABLED"));
        logger.info("╠════════════════════════════════════════════════════════╣");
        logger.info("║  Health Check: http://localhost:{}/health            ║", config.getPort());
        logger.info("║  Statistics:   http://localhost:{}/stats             ║", config.getPort());
        logger.info("╚════════════════════════════════════════════════════════╝");
        
        // Print backend details
        logger.info("");
        logger.info("Configured backends:");
        backendManager.getAllBackends().forEach(backend -> 
            logger.info("  → {}", backend.getId())
        );
        logger.info("");
    }
    
    /**
     * Stop the load balancer server gracefully.
     * 
     * Interview: Discuss graceful shutdown
     * - Stop accepting new connections
     * - Wait for existing requests to complete (with timeout)
     * - Stop health checker
     * - Close resources
     */
    public void stop() {
        logger.info("Stopping load balancer...");
        
        // Phase 3: Stop health checker first
        healthChecker.stop();
        
        // Stop accepting new connections and wait up to 10 seconds for existing to complete
        httpServer.stop(10);
        
        // Close HTTP forwarder
        httpForwarder.close();
        
        logger.info("Load balancer stopped gracefully");
    }
    
    /**
     * Get the backend manager (for testing and monitoring).
     */
    public BackendManager getBackendManager() {
        return backendManager;
    }
    
    /**
     * Get the health checker (for monitoring).
     */
    public HealthChecker getHealthChecker() {
        return healthChecker;
    }
}

