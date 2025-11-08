# Phase 3: Health Checks - Demo Guide

## 🚀 Quick Demo

### Step 1: Build and Start Everything

```bash
# Build
mvn clean package

# Start 3 backend servers (3 separate terminals)
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9090
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9091
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9092

# Start load balancer
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.LoadBalancerMain
```

### Step 2: Verify Health Checks Are Working

```bash
# Check overall health
curl http://localhost:8080/health

# Expected: OK: 3/3 backends healthy

# Check health check statistics
curl http://localhost:8080/health/stats

# Expected: Shows health check configuration and backend status
```

---

## 🧪 Demo Scenario 1: Backend Failure Detection

### Goal: See how the load balancer detects when a backend fails

**Steps:**

1. **Start all components** (as above)

2. **Verify all backends are healthy:**
```bash
curl http://localhost:8080/health/stats
```

3. **Kill one backend** (Ctrl+C in Terminal 1, the one running port 9090)

4. **Wait 30-40 seconds** (3 health check intervals × 10 seconds)

5. **Check logs** - You should see:
```
[HealthChecker] ❌ Backend localhost:9090 marked UNHEALTHY after 3 failed health checks: ConnectException
```

6. **Check health status:**
```bash
curl http://localhost:8080/health
# Expected: OK: 2/3 backends healthy

curl http://localhost:8080/health/stats
# Expected: localhost:9090: UNHEALTHY ❌
```

7. **Send requests:**
```bash
# Send 10 requests - should only go to 9091 and 9092
for i in {1..10}; do curl -s http://localhost:8080/api/test | grep "Server Port"; done
```

**Expected:** Only ports 9091 and 9092, never 9090 (it's unhealthy!)

---

## 🧪 Demo Scenario 2: Backend Recovery

### Goal: See how the load balancer recovers when a backend comes back

**Steps:**

1. **After Scenario 1** (one backend is down)

2. **Restart the killed backend:**
```bash
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9090
```

3. **Wait 20-30 seconds** (2 health check intervals × 10 seconds)

4. **Check logs** - You should see:
```
[HealthChecker] ✅ Backend localhost:9090 marked HEALTHY after 2 successful health checks (1234ms)
```

5. **Check health status:**
```bash
curl http://localhost:8080/health
# Expected: OK: 3/3 backends healthy

curl http://localhost:8080/health/stats
# Expected: All backends HEALTHY ✅
```

6. **Send requests:**
```bash
# Send 10 requests - should now include 9090 again
for i in {1..10}; do curl -s http://localhost:8080/api/test | grep "Server Port"; done
```

**Expected:** All three ports (9090, 9091, 9092) appear again!

---

## 🧪 Demo Scenario 3: Passive Health Check

### Goal: See how request failures trigger faster health check detection

**Steps:**

1. **Start all components**

2. **Send some requests** (to establish baseline):
```bash
curl http://localhost:8080/api/test
```

3. **Kill a backend** (Ctrl+C in Terminal 1)

4. **Immediately send requests:**
```bash
# Send requests right after killing backend
curl http://localhost:8080/api/test
# First few might fail with 502, then...

curl http://localhost:8080/api/test
# Should route to healthy backends only
```

5. **Check logs** - You should see:
```
[HttpForwarder] ERROR: Connection refused
[HealthChecker] ❌ Backend localhost:9090 marked UNHEALTHY after 2 request failures (passive check)
```

**Key Learning:** Passive health checks can detect failures faster than active checks if there's traffic!

---

## 🧪 Demo Scenario 4: All Backends Fail

### Goal: See graceful degradation when all backends are down

**Steps:**

1. **Start all components**

2. **Kill all 3 backend servers** (Ctrl+C in all 3 terminals)

3. **Wait 30-40 seconds**

4. **Check health:**
```bash
curl http://localhost:8080/health
# Expected: UNHEALTHY: 0/3 backends healthy (503 status)
```

5. **Send a request:**
```bash
curl http://localhost:8080/api/test
# Expected: 503 Service Unavailable: No healthy backends
```

6. **Restart one backend:**
```bash
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9090
```

7. **Wait 20-30 seconds**

8. **Send requests again:**
```bash
curl http://localhost:8080/api/test
# Expected: Should work now! (Backend 9090 recovered)
```

---

## 📊 Monitoring Health Checks

### Check Health Check Statistics

```bash
curl http://localhost:8080/health/stats
```

**Output:**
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

### Watch Health Checks in Real-Time

**In load balancer logs, you'll see:**
```
[HealthChecker] Performing health checks on 3 backends
[HealthChecker] Backend localhost:9090 healthy (1234ms)
[HealthChecker] Backend localhost:9091 healthy (987ms)
[HealthChecker] Backend localhost:9092 healthy (1100ms)
```

**When a backend fails:**
```
[HealthChecker] Backend localhost:9090 warning: 1/3 failed checks: ConnectException (2000ms)
[HealthChecker] Backend localhost:9090 warning: 2/3 failed checks: ConnectException (2000ms)
[HealthChecker] ❌ Backend localhost:9090 marked UNHEALTHY after 3 failed health checks: ConnectException (2000ms)
```

**When a backend recovers:**
```
[HealthChecker] Backend localhost:9090 recovering: 1/2 successful checks (1234ms)
[HealthChecker] ✅ Backend localhost:9090 marked HEALTHY after 2 successful health checks (987ms)
```

---

## 🎯 Key Observations

### What You Should See:

1. **Automatic Failure Detection:**
   - Backends are marked unhealthy automatically
   - No manual intervention needed
   - Happens within 30-40 seconds (3 health check intervals)

2. **Automatic Recovery:**
   - Backends are marked healthy automatically
   - Happens within 20-30 seconds (2 health check intervals)
   - Requests start flowing again

3. **Graceful Degradation:**
   - System continues working with fewer backends
   - Returns 503 only when ALL backends are unhealthy
   - Provides clear error messages

4. **No Request Loss (mostly):**
   - Active checks catch failures before clients are affected
   - Some requests may fail during failure detection window
   - Recovery is automatic and transparent

---

## 🔧 Configuration Tuning

### Try Different Health Check Intervals

Edit `src/main/resources/config.json`:
```json
{
  "healthCheck": {
    "intervalSeconds": 5,  // Faster detection (but more overhead)
    "timeoutMilliseconds": 2000,
    "path": "/health",
    "unhealthyThreshold": 3,
    "healthyThreshold": 2
  }
}
```

**Trade-offs:**
- **5 seconds:** Faster detection, more overhead
- **10 seconds:** Balanced (default)
- **30 seconds:** Slower detection, less overhead

### Try Different Thresholds

```json
{
  "healthCheck": {
    "intervalSeconds": 10,
    "timeoutMilliseconds": 2000,
    "path": "/health",
    "unhealthyThreshold": 2,  // Mark unhealthy faster
    "healthyThreshold": 3      // Require more successes to recover
  }
}
```

**Trade-offs:**
- **Lower unhealthy threshold:** Faster failure detection, more false positives
- **Higher healthy threshold:** More stable recovery, slower recovery time

---

## 🎓 Learning Exercise

### Exercise 1: Failure Detection Time
1. Start system
2. Kill a backend
3. Measure time until backend is marked unhealthy
4. Calculate: `intervalSeconds × unhealthyThreshold = detection time`

### Exercise 2: Recovery Time
1. Kill a backend, wait for it to be marked unhealthy
2. Restart backend
3. Measure time until backend is marked healthy
4. Calculate: `intervalSeconds × healthyThreshold = recovery time`

### Exercise 3: Passive vs Active
1. Kill a backend
2. Immediately send 10 requests
3. Observe which detects failure first: active or passive?
4. Hint: Passive should be faster if there's traffic!

---

## 📝 Interview Practice

After running these demos, you should be able to answer:

1. **"How does your load balancer detect backend failures?"**
   - Active health checks (periodic)
   - Passive health checks (request monitoring)
   - Threshold-based (prevent flapping)

2. **"How quickly can you detect failures?"**
   - Active: `intervalSeconds × unhealthyThreshold = 30 seconds`
   - Passive: Faster if there's traffic (2-3 requests)

3. **"What happens when a backend fails?"**
   - Marked unhealthy
   - Removed from routing pool
   - Requests routed to healthy backends
   - Health checks continue for recovery

4. **"How does recovery work?"**
   - Active health checks continue
   - After `healthyThreshold` successes → marked healthy
   - Returns to routing pool
   - Starts receiving requests again

---

## 🎉 Success Criteria

You've successfully mastered Phase 3 if you can:

- [ ] Run all demo scenarios without help
- [ ] Explain active vs passive health checks
- [ ] Understand failure detection timing
- [ ] Understand recovery timing
- [ ] Explain thresholds and why they exist
- [ ] Answer interview questions confidently

---

**Congratulations! 🎉** You now have automatic health monitoring!

**Next:** Ready for Phase 4 when you are! 🚀

