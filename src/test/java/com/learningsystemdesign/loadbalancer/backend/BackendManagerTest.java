package com.learningsystemdesign.loadbalancer.backend;

import com.learningsystemdesign.loadbalancer.config.LoadBalancerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for BackendManager class.
 */
class BackendManagerTest {
    
    private LoadBalancerConfig config;
    
    @BeforeEach
    void setUp() {
        config = new LoadBalancerConfig();
        config.setLoadBalancingAlgorithm("ROUND_ROBIN");
        config.setBackends(List.of(
            new LoadBalancerConfig.BackendConfig("localhost", 9090),
            new LoadBalancerConfig.BackendConfig("localhost", 9091),
            new LoadBalancerConfig.BackendConfig("localhost", 9092)
        ));
    }
    
    @Test
    void testBackendManagerInitialization() {
        BackendManager manager = new BackendManager(config);
        
        assertEquals(3, manager.getBackendCount());
        assertEquals(3, manager.getHealthyBackendCount());
    }
    
    @Test
    void testRoundRobinSelection() {
        BackendManager manager = new BackendManager(config);
        
        // Select 9 backends - should cycle through all 3 backends 3 times
        Backend[] selections = new Backend[9];
        for (int i = 0; i < 9; i++) {
            selections[i] = manager.selectBackend();
        }
        
        // Verify round-robin pattern
        assertEquals(selections[0].getPort(), selections[3].getPort());
        assertEquals(selections[0].getPort(), selections[6].getPort());
        
        assertEquals(selections[1].getPort(), selections[4].getPort());
        assertEquals(selections[1].getPort(), selections[7].getPort());
        
        assertEquals(selections[2].getPort(), selections[5].getPort());
        assertEquals(selections[2].getPort(), selections[8].getPort());
    }
    
    @Test
    void testRoundRobinDistribution() {
        BackendManager manager = new BackendManager(config);
        
        // Count selections
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < 300; i++) {
            Backend backend = manager.selectBackend();
            counts.merge(backend.getId(), 1, Integer::sum);
        }
        
        // Each backend should get exactly 100 requests (300 / 3)
        for (int count : counts.values()) {
            assertEquals(100, count);
        }
    }
    
    @Test
    void testRandomSelection() {
        config.setLoadBalancingAlgorithm("RANDOM");
        BackendManager manager = new BackendManager(config);
        
        // Count selections over many requests
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < 3000; i++) {
            Backend backend = manager.selectBackend();
            counts.merge(backend.getId(), 1, Integer::sum);
        }
        
        // Each backend should get roughly 1000 requests (within 20% tolerance)
        for (int count : counts.values()) {
            assertTrue(count >= 800 && count <= 1200, 
                "Count " + count + " should be between 800 and 1200");
        }
    }
    
    @Test
    void testLeastConnectionsSelection() {
        config.setLoadBalancingAlgorithm("LEAST_CONNECTIONS");
        BackendManager manager = new BackendManager(config);
        
        List<Backend> backends = manager.getAllBackends();
        
        // Simulate different connection loads
        backends.get(0).incrementConnections();
        backends.get(0).incrementConnections();
        backends.get(1).incrementConnections();
        // backends.get(2) has 0 connections
        
        // Should select backend with 0 connections
        Backend selected = manager.selectBackend();
        assertEquals(0, selected.getActiveConnections());
        assertEquals(backends.get(2), selected);
    }
    
    @Test
    void testHealthyBackendsOnly() {
        BackendManager manager = new BackendManager(config);
        
        List<Backend> backends = manager.getAllBackends();
        
        // Mark one backend as unhealthy
        backends.get(0).setHealthy(false);
        
        assertEquals(2, manager.getHealthyBackendCount());
        
        List<Backend> healthy = manager.getHealthyBackends();
        assertEquals(2, healthy.size());
        assertFalse(healthy.contains(backends.get(0)));
    }
    
    @Test
    void testNoHealthyBackends() {
        BackendManager manager = new BackendManager(config);
        
        // Mark all backends as unhealthy
        for (Backend backend : manager.getAllBackends()) {
            backend.setHealthy(false);
        }
        
        assertEquals(0, manager.getHealthyBackendCount());
        
        // Should return null when no healthy backends
        Backend selected = manager.selectBackend();
        assertNull(selected);
    }
    
    @Test
    void testAddBackend() {
        BackendManager manager = new BackendManager(config);
        
        assertEquals(3, manager.getBackendCount());
        
        Backend newBackend = new Backend("localhost", 9093);
        manager.addBackend(newBackend);
        
        assertEquals(4, manager.getBackendCount());
        assertTrue(manager.getAllBackends().contains(newBackend));
    }
    
    @Test
    void testRemoveBackend() {
        BackendManager manager = new BackendManager(config);
        
        Backend backend = manager.getAllBackends().get(0);
        
        assertEquals(3, manager.getBackendCount());
        
        manager.removeBackend(backend);
        
        assertEquals(2, manager.getBackendCount());
        assertFalse(manager.getAllBackends().contains(backend));
    }
}

