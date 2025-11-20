# Phase 4: Advanced Algorithms - Weighted Round-Robin

## 🎯 What We Built

Added **Weighted Round-Robin** algorithm to distribute requests based on server capacity. Servers with higher weights receive proportionally more requests.

## 📚 Key Concepts

### Weighted Round-Robin Algorithm

**Purpose:** Distribute load based on server capacity/performance

**How it works:**
- Each backend has a weight (default: 1)
- Higher weight = more requests
- Distribution ratio matches weight ratio
- Example: weights 3:2:1 means 50%:33%:17% distribution

**Real-world use cases:**
- Servers with different hardware specs (8-core vs 4-core)
- Cloud instances of different sizes (m5.xlarge vs m5.large)
- Gradual traffic migration (new server gets weight 1, old gets weight 10)
- A/B testing (variant A gets weight 9, variant B gets weight 1)

## 🏗️ Implementation Details

### Algorithm Logic

```
Total weight = sum of all backend weights
Current position = request_count % total_weight

For each backend:
    Subtract backend.weight from current position
    If position < 0:
        Select this backend
```

**Example with weights [3, 2, 1]:**
```
Total weight = 6
Requests distribute as:
0 → 0-3 = -3 → Backend 1 (weight 3) ✓
1 → 1-3 = -2 → Backend 1 (weight 3) ✓
2 → 2-3 = -1 → Backend 1 (weight 3) ✓
3 → 3-3 = 0, 0-2 = -2 → Backend 2 (weight 2) ✓
4 → 4-3 = 1, 1-2 = -1 → Backend 2 (weight 2) ✓
5 → 5-3 = 2, 2-2 = 0, 0-1 = -1 → Backend 3 (weight 1) ✓
6 → Back to request 0...
```

### Time Complexity
- **O(n)** where n = number of backends
- Needs to iterate through backends to find the right one
- Still very fast for typical backend counts (3-10 servers)

### Thread Safety
- Uses `AtomicInteger` for the round-robin counter
- Thread-safe without locks
- Multiple threads can select backends concurrently

## 🚀 How to Use

### Configuration

Edit `src/main/resources/config.json`:

```json
{
  "loadBalancingAlgorithm": "WEIGHTED_ROUND_ROBIN",
  "backends": [
    {
      "host": "localhost",
      "port": 9090,
      "weight": 3
    },
    {
      "host": "localhost",
      "port": 9091,
      "weight": 2
    },
    {
      "host": "localhost",
      "port": 9092,
      "weight": 1
    }
  ]
}
```

Or use the pre-configured file:
```bash
java -cp target/loadbalancer-1.0-SNAPSHOT.jar \
  com.learningsystemdesign.loadbalancer.LoadBalancerMain \
  src/main/resources/config-weighted.json
```

### Quick Test

1. **Start 3 backend servers:**
```bash
# Terminal 1
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9090

# Terminal 2
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9091

# Terminal 3
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9092
```

2. **Start load balancer with weighted config:**
```bash
# Terminal 4
java -cp target/loadbalancer-1.0-SNAPSHOT.jar \
  com.learningsystemdesign.loadbalancer.LoadBalancerMain \
  src/main/resources/config-weighted.json
```

3. **Send requests and observe distribution:**
```bash
# Send 60 requests
for i in {1..60}; do 
  curl -s http://localhost:8080/api/test | grep "Server Port"
done | sort | uniq -c
```

**Expected output (with weights 3:2:1):**
```
30 Server Port: 9090    (50% - weight 3)
20 Server Port: 9091    (33% - weight 2)
10 Server Port: 9092    (17% - weight 1)
```

## 🧪 Testing Scenarios

### Test 1: Basic Weighted Distribution

**Setup:** Weights 3:2:1

**Test:**
```bash
# Send 60 requests
for i in {1..60}; do curl -s http://localhost:8080/api/test; done

# Check stats
curl http://localhost:8080/stats
```

**Expected:** Backend 9090 gets ~30 requests, 9091 gets ~20, 9092 gets ~10

---

### Test 2: Equal Weights (Should Behave Like Round-Robin)

**Config:**
```json
{
  "loadBalancingAlgorithm": "WEIGHTED_ROUND_ROBIN",
  "backends": [
    {"host": "localhost", "port": 9090, "weight": 1},
    {"host": "localhost", "port": 9091, "weight": 1},
    {"host": "localhost", "port": 9092, "weight": 1}
  ]
}
```

**Expected:** Equal distribution (like regular round-robin)

---

### Test 3: Extreme Weights

**Config:** Weights 10:1:1

**Expected:** Backend 9090 gets 83% of requests, others get ~8% each

**Use case:** Gradual traffic migration to new server

---

### Test 4: With Health Checks

**Scenario:** One backend fails

**Steps:**
1. Start with weights 3:2:1
2. Kill backend 9091 (weight 2)
3. Wait for health check to mark it unhealthy
4. Send requests

**Expected:** Distribution changes to 3:1 (75%:25%) between remaining backends

---

## 🎤 Interview Questions & Answers

### Q1: When would you use weighted round-robin?

**Answer:**
"Weighted round-robin is ideal when:

1. **Different Server Capacities:**
   - Mixed hardware (8-core vs 4-core servers)
   - Cloud instances of different sizes
   - Give higher weights to more powerful servers

2. **Gradual Traffic Migration:**
   - Deploying new version: new gets weight 1, old gets weight 10
   - Slowly increase new server's weight
   - Eventually flip: new gets weight 10, old gets weight 1

3. **A/B Testing:**
   - Control group: weight 9 (90% of traffic)
   - Test variant: weight 1 (10% of traffic)

4. **Cost Optimization:**
   - Expensive servers get lower weight
   - Cheaper servers get higher weight
   - Balance cost vs performance"

---

### Q2: Weighted round-robin vs regular round-robin?

**Answer:**
"**Regular Round-Robin:**
- Treats all servers equally
- Simple, predictable
- Good when all servers have same capacity
- O(1) time complexity

**Weighted Round-Robin:**
- Considers server capacity
- More flexible
- Better resource utilization
- O(n) time complexity (still fast)

**When to use each:**
- Use regular if all servers are identical
- Use weighted if servers have different specs"

---

### Q3: How does weighted round-robin handle server failures?

**Answer:**
"When a backend fails:

1. Health check marks it unhealthy
2. Removed from healthy backend pool
3. Algorithm recalculates based on remaining backends
4. Weight ratios adjust automatically

Example:
- Started with weights 3:2:1 (50%:33%:17%)
- Backend 2 (weight 2) fails
- Now weights 3:1 (75%:25%)
- Distribution adjusts automatically"

---

### Q4: What's the time complexity and why?

**Answer:**
"**Time Complexity: O(n)**

Why?
- Need to iterate through backends
- Subtract weights until we find the right backend
- In worst case, check all n backends

However:
- n is usually small (3-10 backends)
- Still very fast in practice
- Tradeoff: O(n) selection for better distribution

Could optimize to O(1) with preprocessing, but complexity not worth it for typical loads."

---

### Q5: How would you implement weighted least-connections?

**Answer:**
"Combine both algorithms:

```
For each backend:
    score = active_connections / weight
    
Select backend with lowest score
```

Example:
- Backend A: 10 connections, weight 2 → score = 5
- Backend B: 6 connections, weight 1 → score = 6
- Select Backend A (lower score)

This gives more requests to high-weight servers while considering load."

---

## 💡 Best Practices

### Weight Selection

**Good:**
- Use small integers (1-10)
- Keep ratios simple (3:2:1, not 17:13:11)
- Document why specific weights chosen

**Avoid:**
- Very large weights (100, 1000)
- Too many different weight values
- Weight 0 (just remove the backend)

### Weight Tuning

1. **Start with equal weights**
2. **Monitor metrics** (response time, CPU, memory)
3. **Adjust gradually** (1 → 2 → 3, not 1 → 10)
4. **Test under load**
5. **Document changes**

### Production Considerations

- Store weights in config (hot-reloadable)
- Monitor distribution in real-time
- Alert on imbalanced distribution
- Log weight changes for audit

---

## 🔜 What's Next?

Continue Phase 4 with:
- **IP Hash:** Route based on client IP (session affinity)
- **Consistent Hashing:** Minimal redistribution when backends change

---

## 📊 Comparison: All Algorithms So Far

| Algorithm | Use Case | Pros | Cons |
|-----------|----------|------|------|
| **Round-Robin** | Identical servers | Simple, fair | Ignores load |
| **Weighted RR** | Different capacities | Flexible, fair | More complex |
| **Least Connections** | Long-lived connections | Load-aware | O(n) every request |
| **Random** | Stateless LB | No coordination | Less predictable |

---

## 🎓 What You Should Understand

After implementing Weighted Round-Robin:

1. ✅ **Weight-based distribution** - how requests are distributed by weight
2. ✅ **Smooth weighted algorithm** - why it provides better distribution
3. ✅ **Use cases** - when to use weighted vs regular round-robin
4. ✅ **Configuration** - how to set and tune weights
5. ✅ **Trade-offs** - O(n) vs O(1), flexibility vs simplicity
6. ✅ **Integration** - works with health checks automatically

---

**Congratulations! 🎉** You've implemented Weighted Round-Robin!

**Next:** Ready for IP Hash algorithm? 🚀
