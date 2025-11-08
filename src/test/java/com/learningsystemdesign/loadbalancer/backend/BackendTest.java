package com.learningsystemdesign.loadbalancer.backend;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Backend class.
 */
class BackendTest {
    
    @Test
    void testBackendCreation() {
        Backend backend = new Backend("localhost", 8080);
        
        assertEquals("localhost", backend.getHost());
        assertEquals(8080, backend.getPort());
        assertEquals("localhost:8080", backend.getId());
        assertEquals(1, backend.getWeight());
        assertTrue(backend.isHealthy());
    }
    
    @Test
    void testBackendWithWeight() {
        Backend backend = new Backend("localhost", 8080, 5);
        
        assertEquals(5, backend.getWeight());
    }
    
    @Test
    void testGetUrl() {
        Backend backend = new Backend("localhost", 8080);
        
        assertEquals("http://localhost:8080", backend.getUrl());
        assertEquals("http://localhost:8080/api/test", backend.getUrl("/api/test"));
        assertEquals("http://localhost:8080/api/test", backend.getUrl("api/test"));
    }
    
    @Test
    void testConnectionTracking() {
        Backend backend = new Backend("localhost", 8080);
        
        assertEquals(0, backend.getActiveConnections());
        
        backend.incrementConnections();
        assertEquals(1, backend.getActiveConnections());
        
        backend.incrementConnections();
        assertEquals(2, backend.getActiveConnections());
        
        backend.decrementConnections();
        assertEquals(1, backend.getActiveConnections());
    }
    
    @Test
    void testMetricsTracking() {
        Backend backend = new Backend("localhost", 8080);
        
        assertEquals(0, backend.getTotalRequests());
        assertEquals(0, backend.getTotalErrors());
        assertEquals(0.0, backend.getErrorRate());
        
        backend.recordRequest();
        backend.recordRequest();
        backend.recordRequest();
        
        assertEquals(3, backend.getTotalRequests());
        
        backend.recordError();
        
        assertEquals(1, backend.getTotalErrors());
        assertEquals(1.0 / 3.0, backend.getErrorRate(), 0.001);
    }
    
    @Test
    void testHealthStatus() {
        Backend backend = new Backend("localhost", 8080);
        
        assertTrue(backend.isHealthy());
        
        backend.setHealthy(false);
        assertFalse(backend.isHealthy());
        
        backend.setHealthy(true);
        assertTrue(backend.isHealthy());
    }
    
    @Test
    void testEqualsAndHashCode() {
        Backend backend1 = new Backend("localhost", 8080);
        Backend backend2 = new Backend("localhost", 8080);
        Backend backend3 = new Backend("localhost", 8081);
        Backend backend4 = new Backend("example.com", 8080);
        
        assertEquals(backend1, backend2);
        assertEquals(backend1.hashCode(), backend2.hashCode());
        
        assertNotEquals(backend1, backend3);
        assertNotEquals(backend1, backend4);
    }
}

