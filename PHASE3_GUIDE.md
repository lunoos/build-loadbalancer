# Phase 3: Health Checks - Complete Guide

## 🎯 What We Built
Automatic health monitoring for backend servers with both **active** and **passive** health checks. This enables automatic failure detection and recovery - a critical production feature!

## 📚 Key Concepts Learned

### 1. Active Health Checks

**Definition:** Proactive, periodic checks performed on a schedule, even when there's no traffic.

**How it works:**
- Scheduled task runs every N seconds (configurable, default: 10s)
- Sends HTTP GET to `/health` endpoint on each backend
- Checks if response is 2xx (success) or not
- Tracks consecutive failures/successes
- Updates backend health status

**Implementation:**
```java
ScheduledExecutorService scheduler;
scheduler.scheduleAtFixedRate(
    this::performHealthChecks,
    0,                      // Start immediately
    intervalSeconds,        // Repeat every N seconds
    TimeUnit.SECONDS
);
```

**Pros:**
- ✅ Proactive detection - catch failures before clients are affected
- ✅ Predictable - checks at regular intervals
- ✅ Works even with no traffic
- ✅ Fast failure detection

**Cons:**
- ❌ Consumes resources even when idle
- ❌ Adds load to backends
- ❌ Network overhead

**Interview Question:** "When would you use active health checks?"
**Answer:** "Always! Active health checks are essential for production systems. They catch failures proactively, allowing you to remove unhealthy backends before clients send requests to them."

---

### 2. Passive Health Checks

**Definition:** Reactive monitoring based on actual request/response behavior.

**How it works:**
- Monitor real client requests to backends
- Track success/failure of actual requests
- If request fails (connection error, timeout, 5xx) → record failure
- If request succeeds (2xx, 3xx, 4xx) → record success
- Use thresholds to mark backend unhealthy/healthy

**Implementation:**
```java
// In HttpForwarder.forward()
if (requestSucceeded) {
    healthChecker.recordRequestSuccess(backend);
} else {
    healthChecker.recordRequestFailure(backend);
}
```

**Pros:**
- ✅ No overhead when idle
- ✅ Tests actual request path (more realistic)
- ✅ Faster detection if traffic is heavy
- ✅ No additional load on backends

**Cons:**
- ❌ Only works if there's traffic
- ❌ Slower detection if traffic is light
- ❌ Depends on actual client requests

**Interview Question:** "Active vs Passive health checks?"
**Answer:** "Use both! Active checks provide proactive monitoring, passive checks provide reactive monitoring based on real traffic. Active checks catch failures early, passive checks validate with actual requests."

---

### 3. Health Check Thresholds

**Unhealthy Threshold:**
- How many consecutive failures before marking backend unhealthy?
- Default: 3 failures
- Prevents false positives (temporary network hiccup)
- Example: Backend fails 3 health checks in a row → marked unhealthy

**Healthy Threshold:**
- How many consecutive successes before marking backend healthy?
- Default: 2 successes
- Prevents flapping (rapid healthy/unhealthy transitions)
- Example: Unhealthy backend passes 2 health checks → marked healthy

**Why thresholds?**
```
Without thresholds:
Failure → Unhealthy → Success → Healthy → Failure → Unhealthy
(Too sensitive, causes flapping)

With thresholds:
Failure → Failure → Failure → Unhealthy → Success → Success → Healthy
(Stable, prevents false positives)
```

**Interview Question:** "How do you prevent health check flapping?"
**Answer:** "Use thresholds! Require multiple consecutive failures before marking unhealthy, and multiple consecutive successes before marking healthy. This prevents rapid state changes due to temporary issues."

---

### 4. Thread Safety in Health Checks

**Concurrent Access:**
- Multiple threads may access health check data
- Health checker thread (active checks)
- Request handler threads (passive checks)
- Stats endpoint (reading health status)

**Solution:**
```java
// Thread-safe counters
private final Map<Backend, AtomicInteger> failureCounts = new ConcurrentHashMap<>();
private final Map<Backend, AtomicInteger> successCounts = new ConcurrentHashMap<>();

// Volatile for visibility
private volatile boolean healthy = true;
```

**Interview Question:** "How do you make health checks thread-safe?"
**Answer:** "Use AtomicInteger for counters (lock-free), ConcurrentHashMap for thread-safe maps, and volatile for boolean flags to ensure visibility across threads."

---

## 🏗️ Architecture Components

### 1. HealthChecker Class

**Purpose:** Manages both active and passive health checks

**Key Methods:**
- `start()` - Start active health checking
- `stop()` - Stop health checking
- `performHealthChecks()` - Active check on all backends
- `checkBackendHealth(Backend)` - Check single backend
- `recordRequestSuccess(Backend)` - Passive check (success)
- `recordRequestFailure(Backend)` - Passive check (failure)

**State Management:**
- Tracks consecutive failures per backend
- Tracks consecutive successes per backend
- Updates backend health status
- Thread-safe counters

---

### 2. Configuration (HealthCheckConfig)

**Settings:**
```json
{
  "intervalSeconds": 10,        // How often to check
  "timeoutMilliseconds": 2000,  // Health check timeout
  "path": "/health",            // Health check endpoint
  "unhealthyThreshold": 3,      // Failures to mark unhealthy
  "healthyThreshold": 2         // Successes to mark healthy
}
```

**Trade-offs:**

**Interval:**
- Too frequent (1s): Wastes resources, adds load
- Too slow (60s): Slow failure detection
- Sweet spot: 10-30 seconds

**Timeout:**
- Too short (500ms): False positives (slow network)
- Too long (10s): Slow failure detection
- Sweet spot: 2-5 seconds

**Thresholds:**
- Too low (1): False positives, flapping
- Too high (10): Slow detection
- Sweet spot: 2-3 for unhealthy, 1-2 for healthy

---

### 3. Integration Points

**LoadBalancerServer:**
```java
// Initialize health checker
healthChecker = new HealthChecker(backends, config.getHealthCheck());

// Start health checker
healthChecker.start();

// Stop health checker
healthChecker.stop();
```

**RequestHandler:**
```java
// Pass health checker to request handler
RequestHandler handler = new RequestHandler(backendManager, httpForwarder, healthChecker);
```

**HttpForwarder:**
```java
// Report success/failure for passive checks
if (success) {
    healthChecker.recordRequestSuccess(backend);
} else {
    healthChecker.recordRequestFailure(backend);
}
```

---

## 🔄 Health Check Flow

### Active Health Check Flow:
```
1. Scheduler triggers (every 10 seconds)
   ↓
2. For each backend:
   ↓
3. Send HTTP GET /health
   ↓
4. Wait for response (timeout: 2s)
   ↓
5. If 2xx:
   - Increment success count
   - Reset failure count
   - If unhealthy && successes >= threshold → Mark healthy
   ↓
6. If failure (timeout, error, non-2xx):
   - Increment failure count
   - Reset success count
   - If healthy && failures >= threshold → Mark unhealthy
```

### Passive Health Check Flow:
```
1. Client sends request
   ↓
2. Request forwarded to backend
   ↓
3. If request succeeds (2xx, 3xx, 4xx):
   - recordRequestSuccess()
   - Increment success count
   - If unhealthy && successes >= threshold → Mark healthy
   ↓
4. If request fails (5xx, timeout, error):
   - recordRequestFailure()
   - Increment failure count
   - If healthy && failures >= threshold → Mark unhealthy
```

---

## 🎤 Interview Questions & Answers

### Q1: How do you detect when a backend server has failed?

**Answer:**
"We use two complementary approaches:

**1. Active Health Checks:**
- Periodic HTTP GET requests to `/health` endpoint
- Run every 10 seconds (configurable)
- Check all backends proactively
- Mark unhealthy after 3 consecutive failures

**2. Passive Health Checks:**
- Monitor actual request/response behavior
- Track failures from real client requests
- Faster detection if traffic is heavy
- Mark unhealthy after fewer failures (more aggressive)

Both approaches work together - active checks catch failures early, passive checks validate with real traffic."

---

### Q2: What happens when a backend is marked unhealthy?

**Answer:**
"When a backend is marked unhealthy:

1. **Immediate Effect:**
   - Removed from healthy backend pool
   - `BackendManager.selectBackend()` skips it
   - No new requests sent to it

2. **Ongoing Monitoring:**
   - Active health checks continue
   - Passive checks continue (if any requests somehow reach it)
   - Tracks recovery attempts

3. **Recovery:**
   - After 2 consecutive successful health checks
   - Backend marked healthy again
   - Returns to load balancing pool
   - Starts receiving requests again

4. **Client Impact:**
   - Existing requests may fail (502 Bad Gateway)
   - New requests routed to healthy backends
   - If all backends unhealthy → 503 Service Unavailable"

---

### Q3: Active vs Passive health checks - which is better?

**Answer:**
"Neither is better - they complement each other! Use both:

**Active Health Checks:**
- Better for: Proactive monitoring, catching failures early
- Works: Even with no traffic
- Overhead: Constant (every N seconds)

**Passive Health Checks:**
- Better for: Validating with real traffic, no overhead when idle
- Works: Only when there's traffic
- Overhead: Zero when idle

**Best Practice:**
- Use active checks as primary (always running)
- Use passive checks as secondary (validates with real traffic)
- Combine for best of both worlds"

---

### Q4: How do you prevent health check flapping?

**Answer:**
"Health check flapping (rapid healthy/unhealthy transitions) is prevented by:

**1. Thresholds:**
- Require multiple consecutive failures before unhealthy
- Require multiple consecutive successes before healthy
- Prevents single failure/success from changing state

**2. Example:**
```
Without thresholds:
Success → Failure → Unhealthy → Success → Healthy → Failure → Unhealthy
(Flapping!)

With thresholds (3 failures, 2 successes):
Success → Failure → Failure → Failure → Unhealthy → Success → Success → Healthy
(Stable!)
```

**3. Hysteresis:**
- Different thresholds for healthy→unhealthy vs unhealthy→healthy
- Example: 3 failures to mark unhealthy, but only 2 successes to mark healthy
- Prevents rapid state changes

**4. Time-based:**
- Some systems use time windows
- Example: Must be unhealthy for 30 seconds before marking unhealthy
- Additional stability layer"

---

### Q5: What are the trade-offs of health check intervals?

**Answer:**
"Health check interval trade-offs:

**Too Frequent (1-5 seconds):**
- Pros: Very fast failure detection
- Cons: 
  - Wastes resources (CPU, network)
  - Adds load to backends
  - Can cause false positives (network hiccup)

**Too Slow (60+ seconds):**
- Pros: Low resource usage
- Cons:
  - Slow failure detection
  - Clients may hit failed backend before detection
  - Poor user experience

**Sweet Spot (10-30 seconds):**
- Fast enough for good UX
- Not too frequent to waste resources
- Balance between detection speed and overhead

**Production Recommendation:**
- Critical services: 5-10 seconds
- Normal services: 10-30 seconds
- Background services: 30-60 seconds"

---

### Q6: How would you handle health checks for different backend types?

**Answer:**
"Different backend types need different health checks:

**1. HTTP/HTTPS Backends:**
- HTTP GET to `/health` endpoint
- Check for 200 OK response
- Current implementation

**2. Database Backends:**
- Execute `SELECT 1` query
- Check response time
- Verify connection pool

**3. Cache Backends (Redis):**
- `PING` command
- Check latency
- Verify memory usage

**4. Message Queue:**
- Check queue connectivity
- Verify consumer health
- Monitor queue depth

**5. Custom Application Logic:**
- Application-specific health endpoint
- Check dependencies (DB, cache, external APIs)
- Return detailed health status

**Our Implementation:**
Currently supports HTTP health checks. Could be extended to support:
- TCP health checks (connect to port)
- Custom health check plugins
- Health check scripts
- Dependency health checks"

---

## 🧪 Testing Scenarios

### Test 1: Backend Failure Detection

**Steps:**
1. Start 3 backend servers
2. Start load balancer with health checks
3. Kill one backend server
4. Wait 30-40 seconds (3 health check intervals)
5. Check logs - should see backend marked unhealthy
6. Check `/stats` - should show 2/3 healthy
7. Send requests - should only go to 2 healthy backends

**Expected:**
```
[HealthChecker] ❌ Backend localhost:9090 marked UNHEALTHY after 3 failed health checks
[RequestHandler] No healthy backends available (if all fail)
```

---

### Test 2: Backend Recovery

**Steps:**
1. Kill one backend
2. Wait for it to be marked unhealthy
3. Restart the backend
4. Wait 20-30 seconds (2 health check intervals)
5. Check logs - should see backend marked healthy
6. Check `/stats` - should show 3/3 healthy
7. Send requests - should go to all 3 backends

**Expected:**
```
[HealthChecker] ✅ Backend localhost:9090 marked HEALTHY after 2 successful health checks
```

---

### Test 3: Passive Health Check

**Steps:**
1. Start backends and load balancer
2. Send requests to load balancer
3. Kill a backend mid-request
4. Send more requests
5. Check logs - should see request failures triggering passive health check
6. Backend should be marked unhealthy faster than active check

**Expected:**
```
[HttpForwarder] ERROR: Connection refused
[HealthChecker] ❌ Backend localhost:9090 marked UNHEALTHY after 2 request failures (passive check)
```

---

### Test 4: Health Check Statistics

**Steps:**
1. Start system
2. Send requests
3. Check `/health/stats` endpoint
4. Verify health check statistics

**Expected Output:**
```
=== Health Check Statistics ===

Check Interval: 10 seconds
Timeout: 2000 ms
Path: /health
Unhealthy Threshold: 3 consecutive failures
Healthy Threshold: 2 consecutive successes

Backend Health Status:
  localhost:9090: HEALTHY ✅ (failures: 0, successes: 0)
  localhost:9091: HEALTHY ✅ (failures: 0, successes: 0)
  localhost:9092: HEALTHY ✅ (failures: 0, successes: 0)
```

---

## 📊 Monitoring & Observability

### Key Metrics to Track:

**Health Check Metrics:**
- Health check success rate
- Health check latency
- Number of unhealthy backends
- Health check failures per backend
- Recovery time (unhealthy → healthy)

**Backend Health Metrics:**
- Healthy backend count
- Unhealthy backend count
- Health status transitions
- Time spent unhealthy

**Integration Points:**
- `/health` - Overall health status
- `/stats` - Backend statistics
- `/health/stats` - Health check statistics
- Logs - Detailed health check events

---

## 🎓 What You Should Understand

After Phase 3, you should be able to explain:

1. ✅ **Active vs Passive health checks** - differences, trade-offs, when to use each
2. ✅ **Health check thresholds** - why they exist, how they prevent flapping
3. ✅ **Failure detection** - how backends are marked unhealthy
4. ✅ **Recovery mechanism** - how backends are marked healthy again
5. ✅ **Thread safety** - how concurrent health checks are handled
6. ✅ **Configuration** - intervals, timeouts, thresholds
7. ✅ **Integration** - how health checks integrate with load balancing

---

## 🔜 What's Next (Phase 4)?

We'll build:
- Advanced load balancing algorithms (Weighted Round-Robin, IP Hash)
- Consistent hashing
- More sophisticated routing strategies
- Algorithm comparison and benchmarks

---

## 💡 Pro Tips

1. **Use both active and passive checks** - they complement each other
2. **Tune thresholds** - balance between detection speed and stability
3. **Monitor health check metrics** - track success rates and latencies
4. **Test failure scenarios** - kill backends, simulate failures
5. **Document health check endpoints** - backends must implement `/health`

---

## 📖 Additional Reading

- [AWS ELB Health Checks](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/target-group-health-checks.html)
- [Kubernetes Liveness Probes](https://kubernetes.io/docs/tasks/configure-pod-container/configure-liveness-readiness-startup-probes/)
- [nginx Health Checks](https://nginx.org/en/docs/http/ngx_http_upstream_module.html#health_check)
- [HAProxy Health Checks](http://www.haproxy.org/download/2.4/doc/configuration.txt#5.2)

---

**Congratulations! 🎉** You've completed Phase 3 and built automatic health monitoring!

Your load balancer can now:
- ✅ Detect backend failures automatically
- ✅ Remove unhealthy backends from routing
- ✅ Recover backends when they become healthy
- ✅ Monitor health with both active and passive checks

**Next:** Ready for Phase 4 when you are! 🚀

