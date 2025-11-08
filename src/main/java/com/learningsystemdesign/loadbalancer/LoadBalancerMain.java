package com.learningsystemdesign.loadbalancer;

import com.learningsystemdesign.loadbalancer.config.LoadBalancerConfig;
import com.learningsystemdesign.loadbalancer.server.LoadBalancerServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entry point for the Load Balancer application.
 * 
 * Key Learning:
 * - Application lifecycle management
 * - Signal handling for graceful shutdown
 * - Configuration loading
 */
public class LoadBalancerMain {
    private static final Logger logger = LoggerFactory.getLogger(LoadBalancerMain.class);
    
    public static void main(String[] args) {
        logger.info("Starting Load Balancer...");
        
        try {
            // Load configuration
            String configFile = args.length > 0 ? args[0] : "src/main/resources/config.json";
            LoadBalancerConfig config = LoadBalancerConfig.loadFromFile(configFile);
            
            logger.info("Configuration loaded: {}", config);
            
            // Create and start server
            LoadBalancerServer server = new LoadBalancerServer(config);
            
            // Add shutdown hook for graceful shutdown
            // Interview: Discuss signal handling and graceful shutdown
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                logger.info("Shutdown signal received");
                server.stop();
            }));
            
            // Start the server
            server.start();
            
        } catch (Exception e) {
            logger.error("Failed to start load balancer: {}", e.getMessage(), e);
            System.exit(1);
        }
    }
}

