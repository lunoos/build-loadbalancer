package com.learningsystemdesign.loadbalancer.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Configuration for the Load Balancer.
 * 
 * Key Learning: Separation of concerns - configuration vs implementation.
 * In production systems, configuration should be external and reloadable.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoadBalancerConfig {
    private static final Logger logger = LoggerFactory.getLogger(LoadBalancerConfig.class);
    
    private int port = 8080;
    private List<BackendConfig> backends;
    private int connectionTimeout = 5000; // milliseconds
    private int socketTimeout = 30000; // milliseconds
    private String loadBalancingAlgorithm = "ROUND_ROBIN"; // For future phases
    private HealthCheckConfig healthCheck; // Phase 3: Health check configuration
    
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BackendConfig {
        private String host;
        private int port;
        private int weight = 1; // For weighted round-robin (Phase 4)
        
        public BackendConfig() {}
        
        public BackendConfig(String host, int port) {
            this.host = host;
            this.port = port;
        }
        
        public String getHost() { return host; }
        public void setHost(String host) { this.host = host; }
        
        public int getPort() { return port; }
        public void setPort(int port) { this.port = port; }
        
        public int getWeight() { return weight; }
        public void setWeight(int weight) { this.weight = weight; }
        
        @Override
        public String toString() {
            return host + ":" + port + (weight != 1 ? " (weight=" + weight + ")" : "");
        }
    }
    
    /**
     * Health check configuration (Phase 3).
     * 
     * Interview Topics:
     * - Health check intervals: too frequent (waste resources) vs too slow (slow failure detection)
     * - Timeout values: too short (false positives) vs too long (slow detection)
     * - Thresholds: how many failures before unhealthy? How many successes before healthy?
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class HealthCheckConfig {
        private int intervalSeconds = 10; // How often to check (seconds)
        private int timeoutMilliseconds = 2000; // Health check timeout (ms)
        private String path = "/health"; // Health check endpoint path
        private int unhealthyThreshold = 3; // Consecutive failures to mark unhealthy
        private int healthyThreshold = 2; // Consecutive successes to mark healthy
        
        // Getters and Setters
        public int getIntervalSeconds() { return intervalSeconds; }
        public void setIntervalSeconds(int intervalSeconds) { 
            this.intervalSeconds = intervalSeconds; 
        }
        
        public int getTimeoutMilliseconds() { return timeoutMilliseconds; }
        public void setTimeoutMilliseconds(int timeoutMilliseconds) { 
            this.timeoutMilliseconds = timeoutMilliseconds; 
        }
        
        public String getPath() { return path; }
        public void setPath(String path) { this.path = path; }
        
        public int getUnhealthyThreshold() { return unhealthyThreshold; }
        public void setUnhealthyThreshold(int unhealthyThreshold) { 
            this.unhealthyThreshold = unhealthyThreshold; 
        }
        
        public int getHealthyThreshold() { return healthyThreshold; }
        public void setHealthyThreshold(int healthyThreshold) { 
            this.healthyThreshold = healthyThreshold; 
        }
    }
    
    /**
     * Load configuration from JSON file.
     * Interview Tip: Always discuss configuration management in system design.
     */
    public static LoadBalancerConfig loadFromFile(String filePath) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        File configFile = new File(filePath);
        
        if (!configFile.exists()) {
            logger.warn("Config file not found: {}. Using defaults.", filePath);
            return createDefaultConfig();
        }
        
        LoadBalancerConfig config = mapper.readValue(configFile, LoadBalancerConfig.class);
        logger.info("Loaded configuration from: {}", filePath);
        return config;
    }
    
    /**
     * Create default configuration.
     * Interview Tip: Always have sensible defaults.
     */
    public static LoadBalancerConfig createDefaultConfig() {
        LoadBalancerConfig config = new LoadBalancerConfig();
        config.setBackends(List.of(
            new BackendConfig("localhost", 9090)
        ));
        logger.info("Using default configuration");
        return config;
    }
    
    // Getters and Setters
    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }
    
    public List<BackendConfig> getBackends() { return backends; }
    public void setBackends(List<BackendConfig> backends) { this.backends = backends; }
    
    public int getConnectionTimeout() { return connectionTimeout; }
    public void setConnectionTimeout(int connectionTimeout) { 
        this.connectionTimeout = connectionTimeout; 
    }
    
    public int getSocketTimeout() { return socketTimeout; }
    public void setSocketTimeout(int socketTimeout) { 
        this.socketTimeout = socketTimeout; 
    }
    
    public String getLoadBalancingAlgorithm() { return loadBalancingAlgorithm; }
    public void setLoadBalancingAlgorithm(String algorithm) { 
        this.loadBalancingAlgorithm = algorithm; 
    }
    
    public HealthCheckConfig getHealthCheck() { return healthCheck; }
    public void setHealthCheck(HealthCheckConfig healthCheck) { 
        this.healthCheck = healthCheck; 
    }
    
    @Override
    public String toString() {
        return "LoadBalancerConfig{" +
                "port=" + port +
                ", backends=" + backends +
                ", algorithm=" + loadBalancingAlgorithm +
                ", healthCheck=" + (healthCheck != null ? "enabled" : "disabled") +
                '}';
    }
}
