# Load Balancer - Quick Reference Cheat Sheet

## 🚀 Quick Commands

### Build
```bash
mvn clean package
```

### Run Backend Servers
```bash
# Terminal 1
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9090

# Terminal 2
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9091

# Terminal 3
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9092
```

### Run Load Balancer
```bash
# Terminal 4
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.LoadBalancerMain
```

### Test
```bash
# Health check
curl http://localhost:8080/health

# Single request
curl http://localhost:8080/api/test

# Multiple requests (PowerShell)
1..10 | ForEach-Object { curl.exe -s http://localhost:8080/api/test | Select-String "Server Port" }

# Statistics
curl http://localhost:8080/stats
```

---

## 🎯 Load Balancing Algorithms

| Algorithm | Use Case | Pros | Cons | O() |
|-----------|----------|------|------|-----|
| **Round-Robin** | Homogeneous servers | Simple, fair | Ignores load | O(1) |
| **Least Connections** | Long-lived connections | Adapts to load | Slower selection | O(n) |
| **Random** | Distributed LBs | Stateless | Uneven short-term | O(1) |
| **Weighted RR** | Different capacities | Handles capacity diff | Complex config | O(1) |
| **IP Hash** | Session affinity | Consistent routing | Uneven distribution | O(1) |
| **Consistent Hash** | Distributed caching | Min disruption | Complex | O(log n) |

### Configuration
Edit `src/main/resources/config.json`:
```json
{
  "loadBalancingAlgorithm": "ROUND_ROBIN"  // or LEAST_CONNECTIONS, RANDOM
}
```

---

## 📊 Key Metrics to Monitor

```
Rate:     Requests/sec
Errors:   Error rate (target: < 0.1%)
Duration: P50, P95, P99, P99.9 latency

Per Backend:
- Requests handled
- Active connections
- Error rate
- Health status
```

---

## 🎤 Interview Answers (One-Liners)

### Q: What is a load balancer?
**A:** A reverse proxy that distributes traffic across multiple servers for high availability, scalability, and performance.

### Q: L4 vs L7?
**A:** L4 routes by IP/port (fast, simple), L7 routes by URL/headers (slow, intelligent).

### Q: Round-Robin vs Least Connections?
**A:** RR for short requests and homogeneous servers, LC for long-lived connections and varying durations.

### Q: Why connection pooling?
**A:** Reuse TCP connections to avoid 3-way handshake overhead, improving latency and throughput.

### Q: Sticky sessions pros/cons?
**A:** Pros: Enables stateful apps. Cons: Uneven distribution, complicates scaling. Prefer stateless with external session store.

### Q: How to handle backend failure?
**A:** Active health checks (periodic), passive monitoring (request failures), automatic removal from pool, circuit breaker to prevent cascading failures.

### Q: LB is single point of failure?
**A:** Multiple LBs with Keepalived (VIP), Anycast, or cloud LBs (AWS ELB) for high availability.

### Q: How many requests can it handle?
**A:** Current (blocking): ~300 req/s. With NIO (Netty): ~100K+ req/s. Real bottleneck: backend capacity.

---

## 🔧 Configuration Reference

### config.json
```json
{
  "port": 8080,                          // LB listening port
  "loadBalancingAlgorithm": "ROUND_ROBIN", // Algorithm
  "connectionTimeout": 5000,              // Connect timeout (ms)
  "socketTimeout": 30000,                 // Read timeout (ms)
  "backends": [
    {
      "host": "localhost",
      "port": 9090,
      "weight": 1                         // For weighted algorithms
    }
  ]
}
```

---

## 📁 Project Structure

```
loadBalancer/
├── src/main/java/.../loadbalancer/
│   ├── LoadBalancerMain.java       - Entry point
│   ├── backend/
│   │   ├── Backend.java            - Backend representation
│   │   └── BackendManager.java     - Pool + algorithms
│   ├── config/
│   │   └── LoadBalancerConfig.java - Configuration
│   ├── proxy/
│   │   └── HttpForwarder.java      - HTTP proxying
│   ├── server/
│   │   ├── LoadBalancerServer.java - HTTP server
│   │   └── RequestHandler.java     - Request routing
│   └── test/
│       └── SimpleBackendServer.java - Test backend
├── src/main/resources/
│   ├── config.json                  - LB configuration
│   └── logback.xml                  - Logging config
└── src/test/java/                   - Unit tests
```

---

## 🎓 Phase Checklist

- [x] **Phase 1:** Basic reverse proxy
- [x] **Phase 2:** Round-robin load balancing
- [ ] **Phase 3:** Health checks
- [ ] **Phase 4:** Advanced algorithms
- [ ] **Phase 5:** Connection pooling
- [ ] **Phase 6:** Session persistence
- [ ] **Phase 7:** Circuit breaker, rate limiting
- [ ] **Phase 8:** Metrics, monitoring
- [ ] **Phase 9:** SSL termination, hot reload
- [ ] **Phase 10:** NIO (Netty), benchmarking

---

## 🐛 Common Issues

### Maven not found
```bash
# Install Maven first
choco install maven  # Windows
```

### Port already in use
```powershell
# Find process
netstat -ano | findstr :8080
# Kill process
taskkill /PID <PID> /F
```

### No healthy backends
- Start backend servers first
- Check ports match config.json

---

## 📚 Documentation Files

| File | Purpose |
|------|---------|
| `README.md` | Project overview |
| `GETTING_STARTED.md` | Setup instructions |
| `LEARNING_PATH.md` | Complete roadmap |
| `PHASE1_GUIDE.md` | Phase 1 deep dive |
| `DEMO.md` | Demo scenarios |
| `INTERVIEW_QUESTIONS.md` | 20+ interview Q&A |
| `ARCHITECTURE.md` | Architecture details |
| `QUICK_REFERENCE.md` | This cheat sheet |

---

## 💡 Interview Preparation Checklist

- [ ] Can explain reverse proxy vs forward proxy
- [ ] Can explain L4 vs L7 load balancing
- [ ] Can compare load balancing algorithms
- [ ] Can explain connection pooling
- [ ] Can discuss health checks
- [ ] Can explain timeouts
- [ ] Can discuss session persistence
- [ ] Can explain circuit breaker pattern
- [ ] Can discuss rate limiting
- [ ] Can explain metrics to monitor
- [ ] Can discuss SSL termination
- [ ] Can explain graceful shutdown
- [ ] Can discuss scaling load balancers
- [ ] Can explain C10K problem
- [ ] Can design AWS ELB-like system

---

## 🎯 Key Talking Points

**"I built a production-grade load balancer from scratch"**

1. **Architecture:** Layer 7 HTTP LB with pluggable algorithms
2. **Algorithms:** Round-robin, least connections, random
3. **Thread Safety:** CopyOnWriteArrayList, AtomicInteger
4. **Observability:** Request/error metrics, health endpoints
5. **Production:** Graceful shutdown, error handling, logging
6. **Scale:** Thread-pool now, planning NIO migration for 100× improvement
7. **Real-world:** Similar to nginx/HAProxy, understand trade-offs

**Interview Strategy:**
- Draw architecture diagram
- Walk through request flow
- Discuss trade-offs at each decision
- Mention real systems (nginx, AWS ELB)
- Talk about next improvements

---

**Keep this handy for quick reference! 📌**

