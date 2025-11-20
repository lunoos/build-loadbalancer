package com.learningsystemdesign.loadbalancer.backend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Consistent Hashing implementation using a hash ring with virtual nodes.
 * 
 * Interview Details:
 * - Minimizes key redistribution when backends change
 * - Uses virtual nodes for better distribution
 * - O(log n) lookup using TreeMap (sorted)
 * - Essential for distributed caching systems
 * 
 * How it works:
 * 1. Create hash ring (0 to 2^32-1)
 * 2. Place each backend at multiple positions (virtual nodes)
 * 3. Hash the key (client IP)
 * 4. Find next backend clockwise on ring
 * 
 * Benefits over simple hash:
 * - Adding backend: only affects ~K/N keys (K=total keys, N=backends)
 * - Removing backend: only redistributes that backend's keys
 * - Simple hash: affects ~K keys (almost all)
 * 
 * Real-world usage:
 * - Memcached client libraries
 * - Amazon DynamoDB
 * - Apache Cassandra
 * - Distributed caches
 * 
 * @author Load Balancer Learning Project
 */
public class ConsistentHashRing {
    
    private static final Logger logger = LoggerFactory.getLogger(ConsistentHashRing.class);
    
    /**
     * Number of virtual nodes per backend.
     * More virtual nodes = better distribution but more memory.
     * Typical values: 100-500
     */
    private final int virtualNodesPerBackend;
    
    /**
     * The hash ring: maps hash values to backends.
     * TreeMap keeps keys sorted for efficient lookup.
     */
    private final TreeMap<Long, Backend> ring;
    
    /**
     * Message digest for hashing (MD5 or SHA-1).
     */
    private MessageDigest md;
    
    /**
     * Create a consistent hash ring.
     * 
     * @param virtualNodesPerBackend Number of virtual nodes per backend (recommended: 150)
     */
    public ConsistentHashRing(int virtualNodesPerBackend) {
        this.virtualNodesPerBackend = virtualNodesPerBackend;
        this.ring = new TreeMap<>();
        
        try {
            // MD5 is fast and sufficient for load balancing (not security)
            this.md = MessageDigest.getInstance("MD5");
        } catch (NoSuchAlgorithmException e) {
            // Fallback: use hashCode (less uniform distribution)
            logger.warn("MD5 not available, using hashCode (may have poor distribution)");
            this.md = null;
        }
        
        logger.debug("Consistent hash ring initialized with {} virtual nodes per backend", 
            virtualNodesPerBackend);
    }
    
    /**
     * Add a backend to the hash ring.
     * Creates multiple virtual nodes for better distribution.
     * 
     * Interview Question: Why virtual nodes?
     * Answer: With few backends, hash distribution can be uneven.
     * Virtual nodes spread each backend across multiple ring positions,
     * resulting in more uniform key distribution.
     * 
     * @param backend Backend to add
     */
    public void addBackend(Backend backend) {
        for (int i = 0; i < virtualNodesPerBackend; i++) {
            // Create virtual node identifier: "backend_id:virtual_node_index"
            String virtualNodeKey = backend.getId() + ":" + i;
            long hash = hash(virtualNodeKey);
            ring.put(hash, backend);
        }
        
        logger.debug("Added backend {} with {} virtual nodes (ring size: {})", 
            backend.getId(), virtualNodesPerBackend, ring.size());
    }
    
    /**
     * Remove a backend from the hash ring.
     * 
     * @param backend Backend to remove
     */
    public void removeBackend(Backend backend) {
        int removed = 0;
        for (int i = 0; i < virtualNodesPerBackend; i++) {
            String virtualNodeKey = backend.getId() + ":" + i;
            long hash = hash(virtualNodeKey);
            if (ring.remove(hash) != null) {
                removed++;
            }
        }
        
        logger.debug("Removed backend {} ({} virtual nodes removed, ring size: {})", 
            backend.getId(), removed, ring.size());
    }
    
    /**
     * Get the backend for a given key (e.g., client IP).
     * 
     * Interview Details:
     * - O(log n) time complexity using TreeMap.ceilingEntry()
     * - Finds next backend clockwise on ring
     * - Wraps around if key > all backends (use first backend)
     * 
     * @param key Key to hash (e.g., client IP)
     * @return Backend responsible for this key, or null if ring is empty
     */
    public Backend getBackend(String key) {
        if (ring.isEmpty()) {
            return null;
        }
        
        long hash = hash(key);
        
        // Find next backend clockwise (ceiling = smallest key >= hash)
        SortedMap<Long, Backend> tailMap = ring.tailMap(hash);
        
        Long backendHash;
        if (tailMap.isEmpty()) {
            // Wrap around: use first backend on ring
            backendHash = ring.firstKey();
        } else {
            // Use next backend clockwise
            backendHash = tailMap.firstKey();
        }
        
        Backend backend = ring.get(backendHash);
        logger.debug("Consistent hash: key '{}' (hash: {}) → backend {} (at: {})", 
            key, hash, backend.getId(), backendHash);
        
        return backend;
    }
    
    /**
     * Clear the ring (remove all backends).
     */
    public void clear() {
        ring.clear();
        logger.debug("Hash ring cleared");
    }
    
    /**
     * Get the number of entries on the ring (backends × virtual nodes).
     */
    public int getRingSize() {
        return ring.size();
    }
    
    /**
     * Hash a string to a long value using MD5.
     * 
     * Interview Details:
     * - MD5 produces 128-bit hash
     * - We use first 8 bytes as long (64 bits)
     * - Good distribution for load balancing
     * - Not cryptographically secure (don't need it here)
     * 
     * Alternative hash functions:
     * - MurmurHash: faster, good distribution
     * - SHA-1: slower, overkill for this use case
     * - FNV-1a: simple, decent distribution
     * 
     * @param key String to hash
     * @return Hash value as long
     */
    private long hash(String key) {
        if (md == null) {
            // Fallback: use Java's hashCode
            return (long) key.hashCode();
        }
        
        md.reset();
        md.update(key.getBytes());
        byte[] digest = md.digest();
        
        // Convert first 8 bytes to long
        long hash = 0;
        for (int i = 0; i < 8; i++) {
            hash = (hash << 8) | (digest[i] & 0xFF);
        }
        
        return hash;
    }
    
    /**
     * Get statistics about the hash ring.
     * Useful for debugging and monitoring.
     */
    public String getStats() {
        int uniqueBackends = (int) ring.values().stream().distinct().count();
        return String.format("Ring: %d entries, %d virtual nodes/backend, %d unique backends",
            ring.size(), virtualNodesPerBackend, uniqueBackends);
    }
}
