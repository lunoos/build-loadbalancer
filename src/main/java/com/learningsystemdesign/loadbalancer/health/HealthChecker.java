package com.learningsystemdesign.loadbalancer.health;

import com.learningsystemdesign.loadbalancer.backend.Backend;
import com.learningsystemdesign.loadbalancer.config.LoadBalancerConfig;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.util.Timeout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Performs health checks on backend servers.
 * 
 * Key Learning:
 * - Active Health Checks: Periodic checks to proactively detect failures
 * - Passive Health Checks: Monitor actual request/response behavior
 * - Automatic failure detection and recovery
 * 
 * Interview Topics:
 * - Active vs Passive health checks - trade-offs
 * - Health check intervals - too frequent vs too slow
 * - Unhealthy threshold - how many failures before marking unhealthy?
 * - Recovery threshold - how many successes before marking healthy?
 * - Thread safety for concurrent health checks
 */
public class HealthChecker {
    private static final Logger logger = LoggerFactory.getLogger(HealthChecker.class);
    
    private final List<Backend> backends;
    private final ScheduledExecutorService scheduler;
    private final CloseableHttpClient httpClient;
    
    // Health check configuration
    private final int checkIntervalSeconds;
    private final int timeoutMilliseconds;
    private final String healthCheckPath;
    private final int unhealthyThreshold;  // Consecutive failures to mark unhealthy
    private final int healthyThreshold;    // Consecutive successes to mark healthy
    
    // Track consecutive failures/successes per backend
    // Thread-safe counters for each backend
    private final java.util.Map<Backend, AtomicInteger> failureCounts = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<Backend, AtomicInteger> successCounts = new java.util.concurrent.ConcurrentHashMap<>();
    
    private volatile boolean running = false;
    
    public HealthChecker(List<Backend> backends, LoadBalancerConfig.HealthCheckConfig healthConfig) {
        this.backends = backends;
        
        // Initialize health check configuration with defaults
        this.checkIntervalSeconds = healthConfig != null ? healthConfig.getIntervalSeconds() : 10;
        this.timeoutMilliseconds = healthConfig != null ? healthConfig.getTimeoutMilliseconds() : 2000;
        this.healthCheckPath = healthConfig != null && healthConfig.getPath() != null 
            ? healthConfig.getPath() : "/health";
        this.unhealthyThreshold = healthConfig != null ? healthConfig.getUnhealthyThreshold() : 3;
        this.healthyThreshold = healthConfig != null ? healthConfig.getHealthyThreshold() : 2;
        
        // Create scheduler for periodic health checks
        this.scheduler = Executors.newScheduledThreadPool(1, r -> {
            Thread t = new Thread(r, "HealthChecker");
            t.setDaemon(true);
            return t;
        });
        
        // Create HTTP client for health checks with short timeout
        // Note: Connection timeout is set via connection manager in HttpClient 5
        // For now, we only set response timeout to avoid deprecation warnings
        Timeout responseTimeout = Timeout.of(timeoutMilliseconds, TimeUnit.MILLISECONDS);
        
        RequestConfig requestConfig = RequestConfig.custom()
            .setResponseTimeout(responseTimeout)
            .build();
        
        this.httpClient = HttpClients.custom()
            .setDefaultRequestConfig(requestConfig)
            .build();
        
        // Initialize failure/success counters for each backend
        for (Backend backend : backends) {
            failureCounts.put(backend, new AtomicInteger(0));
            successCounts.put(backend, new AtomicInteger(0));
        }
        
        logger.info("HealthChecker initialized: interval={}s, timeout={}ms, path={}, " +
            "unhealthy_threshold={}, healthy_threshold={}",
            checkIntervalSeconds, timeoutMilliseconds, healthCheckPath,
            unhealthyThreshold, healthyThreshold);
    }
    
    /**
     * Start health checking.
     * Interview: Discuss why we use ScheduledExecutorService
     */
    public void start() {
        if (running) {
            logger.warn("HealthChecker already running");
            return;
        }
        
        running = true;
        logger.info("Starting health checker...");
        
        // Schedule periodic health checks
        scheduler.scheduleAtFixedRate(
            this::performHealthChecks,
            0, // Initial delay
            checkIntervalSeconds,
            TimeUnit.SECONDS
        );
    }
    
    /**
     * Stop health checking.
     */
    public void stop() {
        if (!running) {
            return;
        }
        
        running = false;
        logger.info("Stopping health checker...");
        
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        
        try {
            httpClient.close();
        } catch (IOException e) {
            logger.error("Error closing HTTP client: {}", e.getMessage());
        }
        
        logger.info("Health checker stopped");
    }
    
    /**
     * Perform active health checks on all backends.
     * 
     * This is the "active" health check - we proactively check backends
     * even if no requests are coming in.
     * 
     * Interview Question: Why active health checks?
     * Answer: Detect failures before clients send requests. Proactive monitoring.
     */
    private void performHealthChecks() {
        if (!running) {
            return;
        }
        
        logger.debug("Performing health checks on {} backends", backends.size());
        
        for (Backend backend : backends) {
            try {
                checkBackendHealth(backend);
            } catch (Exception e) {
                logger.error("Error checking health of {}: {}", backend.getId(), e.getMessage());
            }
        }
    }
    
    /**
     * Check health of a single backend.
     * 
     * Flow:
     * 1. Send HTTP GET to /health endpoint
     * 2. If successful (200 OK) → increment success count, reset failure count
     * 3. If failed → increment failure count, reset success count
     * 4. Update backend health status based on thresholds
     */
    private void checkBackendHealth(Backend backend) {
        String healthCheckUrl = backend.getUrl(healthCheckPath);
        long startTime = System.currentTimeMillis();
        
        HttpGet request = new HttpGet(healthCheckUrl);
        
        HttpClientResponseHandler<Void> responseHandler = response -> {
            int statusCode = response.getCode();
            long duration = System.currentTimeMillis() - startTime;
            
            if (statusCode >= 200 && statusCode < 300) {
                // Health check successful
                handleHealthCheckSuccess(backend, duration);
            } else {
                // Health check failed (non-2xx response)
                handleHealthCheckFailure(backend, "HTTP " + statusCode, duration);
            }
            
            // Consume response to release connection
            EntityUtils.consume(response.getEntity());
            return null;
        };
        
        try {
            httpClient.execute(request, responseHandler);
        } catch (Exception e) {
            // Health check failed (connection error, timeout, etc.)
            long duration = System.currentTimeMillis() - startTime;
            handleHealthCheckFailure(backend, e.getClass().getSimpleName() + ": " + e.getMessage(), duration);
        }
    }
    
    /**
     * Handle successful health check.
     * 
     * Interview: Discuss recovery strategy
     * - Don't mark healthy immediately after 1 success
     * - Require multiple consecutive successes (healthy threshold)
     * - Prevents flapping (rapid healthy/unhealthy transitions)
     */
    private void handleHealthCheckSuccess(Backend backend, long duration) {
        AtomicInteger failures = failureCounts.get(backend);
        AtomicInteger successes = successCounts.get(backend);
        
        // Reset failure count on success
        failures.set(0);
        
        // Increment success count
        int successCount = successes.incrementAndGet();
        
        // If backend is currently unhealthy and we have enough successes, mark it healthy
        if (!backend.isHealthy() && successCount >= healthyThreshold) {
            backend.setHealthy(true);
            successes.set(0); // Reset for next cycle
            logger.info("✅ Backend {} marked HEALTHY after {} successful health checks ({}ms)", 
                backend.getId(), successCount, duration);
        } else if (!backend.isHealthy()) {
            logger.debug("Backend {} recovering: {}/{} successful checks ({}ms)", 
                backend.getId(), successCount, healthyThreshold, duration);
        } else {
            logger.debug("Backend {} healthy ({}ms)", backend.getId(), duration);
        }
    }
    
    /**
     * Handle failed health check.
     * 
     * Interview: Discuss failure detection strategy
     * - Don't mark unhealthy immediately after 1 failure
     * - Require multiple consecutive failures (unhealthy threshold)
     * - Prevents false positives (temporary network hiccup)
     */
    private void handleHealthCheckFailure(Backend backend, String reason, long duration) {
        AtomicInteger failures = failureCounts.get(backend);
        AtomicInteger successes = successCounts.get(backend);
        
        // Reset success count on failure
        successes.set(0);
        
        // Increment failure count
        int failureCount = failures.incrementAndGet();
        
        // If backend is currently healthy and we have too many failures, mark it unhealthy
        if (backend.isHealthy() && failureCount >= unhealthyThreshold) {
            backend.setHealthy(false);
            failures.set(0); // Reset for next cycle
            logger.warn("❌ Backend {} marked UNHEALTHY after {} failed health checks: {} ({}ms)", 
                backend.getId(), failureCount, reason, duration);
        } else if (backend.isHealthy()) {
            logger.warn("Backend {} warning: {}/{} failed checks: {} ({}ms)", 
                backend.getId(), failureCount, unhealthyThreshold, reason, duration);
        } else {
            logger.debug("Backend {} still unhealthy: {} ({}ms)", backend.getId(), reason, duration);
        }
    }
    
    /**
     * Record a failed request (passive health check).
     * 
     * This is called when a real request to a backend fails.
     * It's "passive" because we're reacting to actual traffic, not proactively checking.
     * 
     * Interview Question: Active vs Passive health checks?
     * 
     * Active:
     * - Proactive - checks even with no traffic
     * - Predictable - checks at regular intervals
     * - Can detect failures before clients are affected
     * - Consumes resources even when idle
     * 
     * Passive:
     * - Reactive - only checks when there's traffic
     * - Real-world - tests actual request path
     * - No overhead when idle
     * - Slower detection if no traffic
     * 
     * Best Practice: Use both!
     */
    public void recordRequestFailure(Backend backend) {
        if (!running) {
            return;
        }
        
        // Treat request failure like a failed health check
        AtomicInteger failures = failureCounts.get(backend);
        AtomicInteger successes = successCounts.get(backend);
        
        successes.set(0);
        int failureCount = failures.incrementAndGet();
        
        // More aggressive for passive checks - mark unhealthy faster
        // Real request failures are more significant than health check failures
        int passiveThreshold = Math.max(1, unhealthyThreshold - 1);
        
        if (backend.isHealthy() && failureCount >= passiveThreshold) {
            backend.setHealthy(false);
            failures.set(0);
            logger.warn("❌ Backend {} marked UNHEALTHY after {} request failures (passive check)", 
                backend.getId(), failureCount);
        }
    }
    
    /**
     * Record a successful request (passive health check).
     * Helps in recovery - if backend starts responding to real requests,
     * we can mark it healthy faster.
     */
    public void recordRequestSuccess(Backend backend) {
        if (!running) {
            return;
        }
        
        // Successful requests help with recovery
        AtomicInteger failures = failureCounts.get(backend);
        AtomicInteger successes = successCounts.get(backend);
        
        if (!backend.isHealthy()) {
            failures.set(0);
            int successCount = successes.incrementAndGet();
            
            // Can recover faster from real requests (more confidence)
            if (successCount >= Math.max(1, healthyThreshold - 1)) {
                backend.setHealthy(true);
                successes.set(0);
                logger.info("✅ Backend {} recovered to HEALTHY after {} successful requests (passive check)", 
                    backend.getId(), successCount);
            }
        }
    }
    
    /**
     * Get health check statistics.
     */
    public String getHealthStats() {
        StringBuilder stats = new StringBuilder();
        stats.append("=== Health Check Statistics ===\n\n");
        stats.append(String.format("Check Interval: %d seconds\n", checkIntervalSeconds));
        stats.append(String.format("Timeout: %d ms\n", timeoutMilliseconds));
        stats.append(String.format("Path: %s\n", healthCheckPath));
        stats.append(String.format("Unhealthy Threshold: %d consecutive failures\n", unhealthyThreshold));
        stats.append(String.format("Healthy Threshold: %d consecutive successes\n\n", healthyThreshold));
        
        stats.append("Backend Health Status:\n");
        for (Backend backend : backends) {
            AtomicInteger failures = failureCounts.get(backend);
            AtomicInteger successes = successCounts.get(backend);
            
            stats.append(String.format("  %s: %s (failures: %d, successes: %d)\n",
                backend.getId(),
                backend.isHealthy() ? "HEALTHY ✅" : "UNHEALTHY ❌",
                failures.get(),
                successes.get()
            ));
        }
        
        return stats.toString();
    }
}

