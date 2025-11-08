# Load Balancer Demo Guide

## 🚀 Quick Start Demo

### Step 1: Build the Project
```bash
mvn clean package
```

### Step 2: Start Backend Servers

Open 3 separate terminals and run:

**Terminal 1 (Backend 1):**
```bash
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9090
```

**Terminal 2 (Backend 2):**
```bash
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9091
```

**Terminal 3 (Backend 3):**
```bash
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9092
```

### Step 3: Start Load Balancer

**Terminal 4 (Load Balancer):**
```bash
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.LoadBalancerMain
```

You should see:
```
╔════════════════════════════════════════════════════════╗
║     Load Balancer Started Successfully! 🚀            ║
╠════════════════════════════════════════════════════════╣
║  Listening on: http://localhost:8080                   ║
║  Algorithm: ROUND_ROBIN                                ║
║  Backends: 3                                           ║
╠════════════════════════════════════════════════════════╣
║  Health Check: http://localhost:8080/health            ║
║  Statistics:   http://localhost:8080/stats             ║
╚════════════════════════════════════════════════════════╝
```

### Step 4: Test It!

**Terminal 5 (Testing):**

#### Test 1: Health Check
```bash
curl http://localhost:8080/health
```

Expected output:
```
OK: 3/3 backends healthy
```

#### Test 2: Single Request
```bash
curl http://localhost:8080/api/test
```

You should see response from one of the backends.

#### Test 3: Round-Robin Distribution (Windows PowerShell)
```powershell
1..10 | ForEach-Object { 
    curl.exe -s http://localhost:8080/api/test | Select-String "Server Port" 
}
```

#### Test 3: Round-Robin Distribution (Bash/Git Bash)
```bash
for i in {1..10}; do
    curl -s http://localhost:8080/api/test | grep "Server Port"
done
```

Expected output (requests distributed across 9090, 9091, 9092):
```
Server Port: 9090
Server Port: 9091
Server Port: 9092
Server Port: 9090
Server Port: 9091
Server Port: 9092
...
```

#### Test 4: Check Statistics
```bash
curl http://localhost:8080/stats
```

Expected output:
```
=== Load Balancer Statistics ===

Total Backends: 3
Healthy Backends: 3

Backend Details:
  - localhost:9090: healthy=true, connections=0, requests=3, errors=0 (0.00%)
  - localhost:9091: healthy=true, connections=0, requests=3, errors=0 (0.00%)
  - localhost:9092: healthy=true, connections=0, requests=4, errors=0 (0.00%)
```

## 🧪 Advanced Testing Scenarios

### Scenario 1: Backend Failure Simulation

1. Kill one backend server (Ctrl+C in Terminal 1)
2. Send requests - they'll fail for that backend with 502
3. Check stats to see error rate increase

```bash
curl http://localhost:8080/api/test
curl http://localhost:8080/stats
```

**What you'll learn:** Current implementation doesn't handle failures gracefully. Phase 3 will add health checks!

### Scenario 2: High Load Testing (PowerShell)
```powershell
1..100 | ForEach-Object -Parallel {
    curl.exe -s http://localhost:8080/api/test | Out-Null
} -ThrottleLimit 10

# Check stats
curl http://localhost:8080/stats
```

**What you'll learn:** Observe request distribution and any errors under load.

### Scenario 3: Different Algorithms

Edit `src/main/resources/config.json`:
```json
{
  "loadBalancingAlgorithm": "LEAST_CONNECTIONS"
}
```

Restart load balancer and test again. Try:
- `ROUND_ROBIN` - even distribution
- `LEAST_CONNECTIONS` - favors less busy servers
- `RANDOM` - random selection

### Scenario 4: Weighted Round-Robin (Preview Phase 4)

Edit config to give different weights:
```json
{
  "backends": [
    {"host": "localhost", "port": 9090, "weight": 3},
    {"host": "localhost", "port": 9091, "weight": 2},
    {"host": "localhost", "port": 9092, "weight": 1}
  ]
}
```

Note: Full weighted implementation is in Phase 4.

## 📊 What to Observe

### In Load Balancer Logs
- Which backend was selected for each request
- Request duration (latency)
- Any errors or timeouts

### In Backend Logs
- Which requests each backend received
- Client IP (should show load balancer's IP)
- X-Forwarded-For header (should show real client IP)

### In Stats Endpoint
- Request distribution across backends
- Error rates
- Active connections

## 🐛 Troubleshooting

### Issue: "Address already in use"
**Solution:** Another process is using the port. Either:
- Kill the process: `netstat -ano | findstr :8080` (Windows)
- Change port in config.json

### Issue: "No healthy backends available"
**Solution:** Start at least one backend server on the configured port.

### Issue: "Connection refused"
**Solution:** Backend server isn't running. Check backend terminals.

### Issue: Load balancer not distributing evenly
**Solution:** 
- Check algorithm in config.json
- For round-robin with small request count, may not be perfectly even
- Send more requests (100+) to see even distribution

## 🎯 Interview Demo Tips

When demonstrating in an interview or discussion:

1. **Start with the why:** "Let me show you a production-grade load balancer I built..."

2. **Show the architecture:** Draw the flow: Client → LB → Backends

3. **Demonstrate round-robin:**
   ```bash
   for i in {1..6}; do curl -s http://localhost:8080/api/test | grep "Server Port"; done
   ```
   Point out: 9090, 9091, 9092, 9090, 9091, 9092...

4. **Show failure handling:**
   - Kill a backend
   - Show 502 error
   - Explain: "This is why we need health checks in Phase 3"

5. **Show stats:**
   ```bash
   curl http://localhost:8080/stats
   ```
   Discuss metrics, monitoring, observability

6. **Discuss improvements:**
   - "Currently blocking I/O - would use NIO in production"
   - "No health checks yet - Phase 3"
   - "Could add connection pooling - Phase 5"
   - "Could add SSL termination - Phase 9"

## 📝 Demo Script for Interview Practice

Here's a 5-minute demo script:

```
[1 min] Introduction
"I built a production-grade load balancer from scratch to understand
distributed systems. Let me show you how it works."

[1 min] Architecture
"Clients send requests to port 8080. The load balancer uses round-robin
to distribute across 3 backends on ports 9090-9092. Let me show you..."

[1 min] Demo Round-Robin
[Run 6 requests, show distribution]
"Notice how requests are evenly distributed. Each backend handles
every 3rd request. This ensures no single server is overwhelmed."

[1 min] Show Stats & Failure
[Show stats endpoint]
[Kill a backend, show 502]
"When a backend fails, we get 502. In Phase 3, I'll add health checks
to automatically detect and remove failed servers."

[1 min] Discuss Scale & Trade-offs
"This implementation uses blocking I/O and thread pools. In production,
I'd use NIO (like Netty) for better performance. I'd also add:
- Health checks
- Connection pooling
- Circuit breakers
- Metrics/monitoring
- SSL termination
I'm building these in phases to deeply understand each concept."
```

## 🎓 Learning Exercise

Try these on your own:

1. Send 1000 requests and verify distribution is roughly 333/333/334
2. Measure average response time with different algorithms
3. Simulate high load and see which algorithm performs best
4. Add a 4th backend by editing config and restarting
5. Try breaking things (kill all backends, send huge requests, etc.)

## 📖 Next Steps

Once you're comfortable with the demo:
1. Read [PHASE1_GUIDE.md](PHASE1_GUIDE.md) for deep understanding
2. Practice explaining concepts without looking at notes
3. Draw architecture diagrams from memory
4. Move to Phase 2 for advanced algorithms

---

Happy load balancing! 🚀

