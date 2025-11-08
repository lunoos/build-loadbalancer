package com.learningsystemdesign.loadbalancer.backend;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a backend server.
 * 
 * Key Learning: This class encapsulates all backend server state and metadata.
 * In later phases, we'll add health status, connection counts, and metrics.
 */
public class Backend {
    private final String host;
    private final int port;
    private final int weight;
    private final String id;
    
    // Phase 3: Health check status (will be used later)
    private volatile boolean healthy = true;
    
    // Phase 4: For least connections algorithm (will be used later)
    private final AtomicInteger activeConnections = new AtomicInteger(0);
    
    // Phase 8: Metrics (will be used later)
    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong totalErrors = new AtomicLong(0);
    
    public Backend(String host, int port, int weight) {
        this.host = host;
        this.port = port;
        this.weight = weight;
        this.id = host + ":" + port;
    }
    
    public Backend(String host, int port) {
        this(host, port, 1);
    }
    
    /**
     * Get the backend URL.
     * Interview Tip: Discuss URL construction and protocol handling.
     */
    public String getUrl() {
        return "http://" + host + ":" + port;
    }
    
    /**
     * Get the backend URL with a specific path.
     */
    public String getUrl(String path) {
        // Ensure path starts with /
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        return getUrl() + path;
    }
    
    // Connection tracking (for least connections algorithm in Phase 4)
    public void incrementConnections() {
        activeConnections.incrementAndGet();
    }
    
    public void decrementConnections() {
        activeConnections.decrementAndGet();
    }
    
    public int getActiveConnections() {
        return activeConnections.get();
    }
    
    // Metrics tracking
    public void recordRequest() {
        totalRequests.incrementAndGet();
    }
    
    public void recordError() {
        totalErrors.incrementAndGet();
    }
    
    public long getTotalRequests() {
        return totalRequests.get();
    }
    
    public long getTotalErrors() {
        return totalErrors.get();
    }
    
    public double getErrorRate() {
        long requests = totalRequests.get();
        if (requests == 0) return 0.0;
        return (double) totalErrors.get() / requests;
    }
    
    // Getters
    public String getHost() { return host; }
    public int getPort() { return port; }
    public int getWeight() { return weight; }
    public String getId() { return id; }
    public boolean isHealthy() { return healthy; }
    
    public void setHealthy(boolean healthy) { 
        this.healthy = healthy; 
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Backend backend = (Backend) o;
        return port == backend.port && Objects.equals(host, backend.host);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(host, port);
    }
    
    @Override
    public String toString() {
        return "Backend{" + id + 
               ", healthy=" + healthy +
               ", connections=" + activeConnections.get() +
               ", weight=" + weight +
               '}';
    }
}

