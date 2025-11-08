package com.learningsystemdesign.loadbalancer.backend;

import com.learningsystemdesign.loadbalancer.config.LoadBalancerConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Manages backend servers and implements load balancing algorithms.
 * 
 * Key Learning: 
 * - Thread-safe backend management using CopyOnWriteArrayList
 * - Different load balancing strategies
 * - Separation of backend selection logic
 * 
 * Interview Topics:
 * - Why CopyOnWriteArrayList? (Read-heavy, infrequent updates)
 * - Trade-offs of different algorithms
 * - How to handle backend failures?
 */
public class BackendManager {
    private static final Logger logger = LoggerFactory.getLogger(BackendManager.class);
    
    // Thread-safe list for concurrent access
    // Interview Tip: Discuss why CopyOnWriteArrayList vs synchronized List
    private final CopyOnWriteArrayList<Backend> backends;
    
    // For round-robin algorithm
    private final AtomicInteger roundRobinIndex = new AtomicInteger(0);
    
    private final String algorithm;
    
    public BackendManager(LoadBalancerConfig config) {
        this.algorithm = config.getLoadBalancingAlgorithm();
        this.backends = new CopyOnWriteArrayList<>();
        
        // Initialize backends from config
        for (LoadBalancerConfig.BackendConfig backendConfig : config.getBackends()) {
            Backend backend = new Backend(
                backendConfig.getHost(),
                backendConfig.getPort(),
                backendConfig.getWeight()
            );
            backends.add(backend);
            logger.info("Added backend: {}", backend);
        }
        
        if (backends.isEmpty()) {
            logger.error("No backends configured! Load balancer will not work.");
        }
    }
    
    /**
     * Select the next backend based on the configured algorithm.
     * 
     * Interview Question: How would you implement different algorithms?
     * Answer: Strategy pattern - same interface, different implementations
     */
    public Backend selectBackend() {
        List<Backend> healthyBackends = getHealthyBackends();
        
        if (healthyBackends.isEmpty()) {
            logger.error("No healthy backends available!");
            return null;
        }
        
        return switch (algorithm) {
            case "ROUND_ROBIN" -> selectRoundRobin(healthyBackends);
            case "LEAST_CONNECTIONS" -> selectLeastConnections(healthyBackends);
            case "RANDOM" -> selectRandom(healthyBackends);
            // Phase 4: Will add more algorithms
            default -> {
                logger.warn("Unknown algorithm: {}. Falling back to ROUND_ROBIN", algorithm);
                yield selectRoundRobin(healthyBackends);
            }
        };
    }
    
    /**
     * Round-Robin: Distribute requests evenly across backends.
     * 
     * Interview Details:
     * - Simple and fair distribution
     * - O(1) time complexity
     * - Doesn't consider server load or capacity
     * - Thread-safe using AtomicInteger
     */
    private Backend selectRoundRobin(List<Backend> healthyBackends) {
        int index = Math.abs(roundRobinIndex.getAndIncrement() % healthyBackends.size());
        Backend selected = healthyBackends.get(index);
        logger.debug("Round-robin selected: {}", selected.getId());
        return selected;
    }
    
    /**
     * Least Connections: Send to server with fewest active connections.
     * 
     * Interview Details:
     * - Better for long-lived connections
     * - Adapts to actual server load
     * - O(n) time complexity - iterate through all backends
     * - Good for HTTP/2, WebSockets, long-polling
     */
    private Backend selectLeastConnections(List<Backend> healthyBackends) {
        Backend selected = healthyBackends.stream()
            .min((b1, b2) -> Integer.compare(
                b1.getActiveConnections(), 
                b2.getActiveConnections()
            ))
            .orElse(healthyBackends.get(0));
        
        logger.debug("Least connections selected: {} (connections: {})", 
            selected.getId(), selected.getActiveConnections());
        return selected;
    }
    
    /**
     * Random: Randomly select a backend.
     * 
     * Interview Details:
     * - Stateless - good for distributed load balancers
     * - Over time, evenly distributed (law of large numbers)
     * - No coordination needed between LB instances
     */
    private Backend selectRandom(List<Backend> healthyBackends) {
        int index = (int) (Math.random() * healthyBackends.size());
        Backend selected = healthyBackends.get(index);
        logger.debug("Random selected: {}", selected.getId());
        return selected;
    }
    
    /**
     * Get list of healthy backends.
     * Phase 3 will implement real health checks.
     */
    public List<Backend> getHealthyBackends() {
        List<Backend> healthy = new ArrayList<>();
        for (Backend backend : backends) {
            if (backend.isHealthy()) {
                healthy.add(backend);
            }
        }
        return healthy;
    }
    
    /**
     * Get all backends (healthy + unhealthy).
     */
    public List<Backend> getAllBackends() {
        return new ArrayList<>(backends);
    }
    
    /**
     * Add a backend dynamically.
     * Interview Tip: Discuss hot configuration reload.
     */
    public void addBackend(Backend backend) {
        backends.add(backend);
        logger.info("Added backend: {}", backend);
    }
    
    /**
     * Remove a backend dynamically.
     */
    public void removeBackend(Backend backend) {
        backends.remove(backend);
        logger.info("Removed backend: {}", backend);
    }
    
    /**
     * Get total number of backends.
     */
    public int getBackendCount() {
        return backends.size();
    }
    
    /**
     * Get number of healthy backends.
     */
    public int getHealthyBackendCount() {
        return (int) backends.stream().filter(Backend::isHealthy).count();
    }
}

