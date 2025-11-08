package com.learningsystemdesign.loadbalancer.test;

import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * A simple backend server for testing the load balancer.
 * 
 * This server responds to all requests with its port number,
 * making it easy to verify which backend handled the request.
 * 
 * Usage:
 *   java com.learningsystemdesign.loadbalancer.test.SimpleBackendServer <port>
 */
public class SimpleBackendServer {
    private static final Logger logger = LoggerFactory.getLogger(SimpleBackendServer.class);
    
    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 9090;
        
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        
        // Phase 3: Health check endpoint
        server.createContext("/health", exchange -> {
            logger.debug("Health check2 request from {}", exchange.getRemoteAddress().getAddress().getHostAddress());
            String response = "OK";
           
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, bytes.length);
           try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        
        // Default endpoint for all other requests
        server.createContext("/", exchange -> {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().toString();
            String clientIp = exchange.getRemoteAddress().getAddress().getHostAddress();
            
            // Log request
            logger.info("{} {} from {}", method, path, clientIp);
            
            // Build response
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            String response = String.format(
                "Backend Server Response\n" +
                "=======================\n" +
                "Server Port: %d\n" +
                "Request: %s %s\n" +
                "Client IP: %s\n" +
                "Timestamp: %s\n" +
                "Headers: %s\n",
                port, method, path, clientIp, timestamp,
                exchange.getRequestHeaders()
            );
            
            // Send response
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain");
            exchange.getResponseHeaders().set("X-Backend-Port", String.valueOf(port));
            exchange.sendResponseHeaders(200, bytes.length);
            
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        
        server.setExecutor(null); // Use default executor
        server.start();
        
        logger.info("╔════════════════════════════════════════════╗");
        logger.info("║   Backend Server Started on Port {}    ║", port);
        logger.info("║   Ready to receive requests! 🎯           ║");
        logger.info("╚════════════════════════════════════════════╝");
    }
}

