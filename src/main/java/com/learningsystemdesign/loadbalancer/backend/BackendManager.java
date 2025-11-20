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
    
    // For consistent hashing algorithm
    private final ConsistentHashRing consistentHashRing;
    
    // Number of virtual nodes per backend for consistent hashing
    private static final int VIRTUAL_NODES = 150;
    
    private final String algorithm;
    
    public BackendManager(LoadBalancerConfig config) {
        this.algorithm = config.getLoadBalancingAlgorithm();
        this.backends = new CopyOnWriteArrayList<>();
        
        // Initialize consistent hash ring if using CONSISTENT_HASH algorithm
        if ("CONSISTENT_HASH".equals(this.algorithm)) {
            this.consistentHashRing = new ConsistentHashRing(VIRTUAL_NODES);
            logger.info("Initialized consistent hash ring with {} virtual nodes per backend", VIRTUAL_NODES);
        } else {
            this.consistentHashRing = null;
        }
        
        // Initialize backends from config
        for (LoadBalancerConfig.BackendConfig backendConfig : config.getBackends()) {
            Backend backend = new Backend(
                backendConfig.getHost(),
                backendConfig.getPort(),
                backendConfig.getWeight()
            );
            backends.add(backend);
            
            // Add to consistent hash ring if applicable
            if (consistentHashRing != null) {
                consistentHashRing.addBackend(backend);
            }
            
            logger.info("Added backend: {}", backend);
        }
        
        if (backends.isEmpty()) {
            logger.error("No backends configured! Load balancer will not work.");
        }
        
        // Log hash ring stats if using consistent hashing
        if (consistentHashRing != null) {
            logger.info("Consistent hash ring: {}", consistentHashRing.getStats());
        }
    }
    
    /**
     * Select the next backend based on the configured algorithm.
     * 
     * Interview Question: How would you implement different algorithms?
     * Answer: Strategy pattern - same interface, different implementations
     */
    public Backend selectBackend() {
        return selectBackend(null);
    }
    
    /**
     * Select the next backend based on the configured algorithm.
     * Overloaded method that accepts client IP for IP-based algorithms.
     * 
     * @param clientIp Client IP address (required for IP_HASH algorithm)
     */
    public Backend selectBackend(String clientIp) {
        List<Backend> healthyBackends = getHealthyBackends();
        
        if (healthyBackends.isEmpty()) {
            logger.error("No healthy backends available!");
            return null;
        }
        
        return switch (algorithm) {
            case "ROUND_ROBIN" -> selectRoundRobin(healthyBackends);
            case "WEIGHTED_ROUND_ROBIN" -> selectWeightedRoundRobin(healthyBackends);
            case "LEAST_CONNECTIONS" -> selectLeastConnections(healthyBackends);
            case "RANDOM" -> selectRandom(healthyBackends);
            case "IP_HASH" -> selectIpHash(healthyBackends, clientIp);
            case "CONSISTENT_HASH" -> selectConsistentHash(healthyBackends, clientIp);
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
     * Weighted Round-Robin: Distribute requests based on backend weights.
     * 
     * Interview Details:
     * - Servers with higher weight get more requests
     * - Useful for servers with different capacities
     * - O(n) time complexity for weight calculation
     * - Uses smooth weighted algorithm for better distribution
     */
    private Backend selectWeightedRoundRobin(List<Backend> healthyBackends) {
        if (healthyBackends.isEmpty()) {
            return null;
        }
        
        // If all weights are equal, fall back to regular round-robin
        boolean allEqualWeights = healthyBackends.stream()
            .allMatch(b -> b.getWeight() == healthyBackends.get(0).getWeight());
        
        if (allEqualWeights) {
            return selectRoundRobin(healthyBackends);
        }
        
        // Smooth Weighted Round-Robin algorithm
        // This provides better distribution than simple weight multiplication
        int totalWeight = healthyBackends.stream()
            .mapToInt(Backend::getWeight)
            .sum();
        
        int currentWeight = Math.abs(roundRobinIndex.getAndIncrement() % totalWeight);
        
        for (Backend backend : healthyBackends) {
            currentWeight -= backend.getWeight();
            if (currentWeight < 0) {
                logger.debug("Weighted round-robin selected: {} (weight: {})", 
                    backend.getId(), backend.getWeight());
                return backend;
            }
        }
        
        // Fallback (shouldn't happen)
        return healthyBackends.get(0);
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
     * IP Hash: Route based on client IP address.
     * 
     * Interview Details:
     * - Provides session affinity/sticky sessions
     * - Same client IP always goes to same backend
     * - Simple but effective for session persistence
     * - O(1) time complexity
     * - Useful for stateful applications
     * 
     * How it works:
     * - Hash the client IP address
     * - Modulo by number of backends
     * - Select backend at that index
     * 
     * Limitations:
     * - Doesn't handle backend changes well (sessions redistributed)
     * - Can be uneven if clients are behind NAT
     * - Better approach: Consistent Hashing (next in Phase 4)
     * 
     * @param healthyBackends List of healthy backends
     * @param clientIp Client IP address
     */
    private Backend selectIpHash(List<Backend> healthyBackends, String clientIp) {
        if (clientIp == null || clientIp.isEmpty()) {
            logger.warn("IP_HASH algorithm requires client IP. Falling back to ROUND_ROBIN");
            return selectRoundRobin(healthyBackends);
        }
        
        // Hash the client IP using Java's built-in hashCode
        int hash = clientIp.hashCode();
        
        // Ensure positive hash value
        hash = Math.abs(hash);
        
        // Modulo to get index within backend list
        int index = hash % healthyBackends.size();
        
        Backend selected = healthyBackends.get(index);
        logger.debug("IP hash selected: {} for client IP: {} (hash: {}, index: {})", 
            selected.getId(), clientIp, hash, index);
        
        return selected;
    }
    
    /**
     * Consistent Hashing: Route based on hash ring with minimal redistribution.
     * 
     * Interview Details:
     * - Uses hash ring with virtual nodes
     * - Minimizes key redistribution when backends change
     * - O(log n) time complexity (TreeMap lookup)
     * - Essential for distributed caching systems
     * 
     * How it works:
     * - Backends placed at multiple positions on hash ring (virtual nodes)
     * - Client IP hashed to position on ring
     * - Next backend clockwise is selected
     * - Same IP always maps to same backend (like IP Hash)
     * 
     * Benefits over IP Hash:
     * - Adding backend: only ~K/N keys redistributed (K=keys, N=backends)
     * - Removing backend: only that backend's keys redistributed
     * - IP Hash: almost ALL keys redistributed on any change
     * 
     * Example:
     * - 3 backends, 1000 clients
     * - IP Hash: Add 1 backend → ~750 clients redistributed (75%)
     * - Consistent Hash: Add 1 backend → ~250 clients redistributed (25%)
     * 
     * Real-world usage:
     * - Memcached client libraries
     * - Amazon DynamoDB partitioning
     * - Apache Cassandra token ring
     * - Content delivery networks (CDN)
     * 
     * @param healthyBackends List of healthy backends (not used, ring already updated)
     * @param clientIp Client IP address to hash
     */
    private Backend selectConsistentHash(List<Backend> healthyBackends, String clientIp) {
        if (consistentHashRing == null) {
            logger.warn("CONSISTENT_HASH algorithm requires hash ring. Falling back to ROUND_ROBIN");
            return selectRoundRobin(healthyBackends);
        }
        
        if (clientIp == null || clientIp.isEmpty()) {
            logger.warn("CONSISTENT_HASH algorithm requires client IP. Falling back to ROUND_ROBIN");
            return selectRoundRobin(healthyBackends);
        }
        
        // Get backend from consistent hash ring
        Backend selected = consistentHashRing.getBackend(clientIp);
        
        if (selected == null || !selected.isHealthy()) {
            // Backend not found or unhealthy, fall back to round-robin
            logger.warn("Consistent hash returned null or unhealthy backend for {}. Falling back to ROUND_ROBIN", clientIp);
            return selectRoundRobin(healthyBackends);
        }
        
        // Note: The ring already contains only the backends we added during initialization
        // Health check integration: we should update the ring when backends become unhealthy
        // For Phase 4, we'll keep it simple and let unhealthy backends be in the ring
        // Future improvement: sync ring with health status
        
        logger.debug("Consistent hash selected: {} for client IP: {}", 
            selected.getId(), clientIp);
        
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

