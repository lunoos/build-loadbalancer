package com.learningsystemdesign.loadbalancer.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for LoadBalancerConfig class.
 */
class LoadBalancerConfigTest {
    
    @Test
    void testDefaultConfig() {
        LoadBalancerConfig config = LoadBalancerConfig.createDefaultConfig();
        
        assertEquals(8080, config.getPort());
        assertEquals("ROUND_ROBIN", config.getLoadBalancingAlgorithm());
        assertEquals(5000, config.getConnectionTimeout());
        assertEquals(30000, config.getSocketTimeout());
        assertNotNull(config.getBackends());
        assertEquals(1, config.getBackends().size());
    }
    
    @Test
    void testLoadNonExistentFile() throws IOException {
        LoadBalancerConfig config = LoadBalancerConfig.loadFromFile("nonexistent.json");
        
        // Should return default config when file doesn't exist
        assertNotNull(config);
        assertEquals(8080, config.getPort());
    }
    
    @Test
    void testBackendConfig() {
        LoadBalancerConfig.BackendConfig backend = 
            new LoadBalancerConfig.BackendConfig("localhost", 9090);
        
        assertEquals("localhost", backend.getHost());
        assertEquals(9090, backend.getPort());
        assertEquals(1, backend.getWeight());
    }
    
    @Test
    void testBackendConfigWithWeight() {
        LoadBalancerConfig.BackendConfig backend = 
            new LoadBalancerConfig.BackendConfig("localhost", 9090);
        backend.setWeight(5);
        
        assertEquals(5, backend.getWeight());
    }
    
    @Test
    void testBackendConfigToString() {
        LoadBalancerConfig.BackendConfig backend = 
            new LoadBalancerConfig.BackendConfig("localhost", 9090);
        
        assertEquals("localhost:9090", backend.toString());
        
        backend.setWeight(3);
        assertEquals("localhost:9090 (weight=3)", backend.toString());
    }
}

