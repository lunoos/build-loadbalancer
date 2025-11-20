# Phase 4: Algorithms Comparison Guide

## 🎯 All Implemented Algorithms

This document compares all load balancing algorithms implemented in Phases 1-4.

---

## 📊 Quick Comparison Table

| Algorithm | Session Affinity | Load Aware | Complexity | Best For |
|-----------|------------------|------------|------------|----------|
| **Round-Robin** | ❌ | ❌ | O(1) | Identical servers |
| **Weighted Round-Robin** | ❌ | ⚠️ Capacity | O(n) | Different capacity servers |
| **Least Connections** | ❌ | ✅ | O(n) | Long-lived connections |
| **Random** | ❌ | ❌ | O(1) | Stateless LBs |
| **IP Hash** | ✅ | ❌ | O(1) | Session persistence |
| **Consistent Hashing** | ✅ | ❌ | O(log n) | Dynamic backends, caching |

---

## 🔍 Detailed Comparison

### 1. Round-Robin
**Configuration:** `"loadBalancingAlgorithm": "ROUND_ROBIN"`

**How it works:**
```
Request 1 → Backend 0
Request 2 → Backend 1
Request 3 → Backend 2
Request 4 → Backend 0 (cycle repeats)
```

**Pros:**
- ✅ Simple and predictable
- ✅ Fair distribution
- ✅ O(1) time complexity
- ✅ Works great for identical servers

**Cons:**
- ❌ Ignores server load
- ❌ Ignores server capacity
- ❌ No session affinity

**Use Cases:**
- Stateless applications
- Identical backend servers
- Simple deployments
- Development environments

**Real-World Examples:**
- Static file servers
- API gateways with stateless services
- Microservices with identical containers

---

### 2. Weighted Round-Robin
**Configuration:** `"loadBalancingAlgorithm": "WEIGHTED_ROUND_ROBIN"`

**How it works:**
```
Backends with weights 3:2:1
Request 1 → Backend 0 (weight 3)
Request 2 → Backend 0 (weight 3)
Request 3 → Backend 0 (weight 3)
Request 4 → Backend 1 (weight 2)
Request 5 → Backend 1 (weight 2)
Request 6 → Backend 2 (weight 1)
```

**Pros:**
- ✅ Considers server capacity
- ✅ Flexible distribution ratios
- ✅ Good for heterogeneous servers
- ✅ Fair capacity utilization

**Cons:**
- ❌ O(n) time complexity
- ❌ Doesn't consider real-time load
- ❌ No session affinity

**Use Cases:**
- Mixed server specs (8-core vs 4-core)
- Gradual traffic migration
- A/B testing with controlled splits
- Cost optimization

**Configuration Example:**
```json
{
  "loadBalancingAlgorithm": "WEIGHTED_ROUND_ROBIN",
  "backends": [
    {"host": "localhost", "port": 9090, "weight": 3},
    {"host": "localhost", "port": 9091, "weight": 2},
    {"host": "localhost", "port": 9092, "weight": 1}
  ]
}
```

**Real-World Examples:**
- AWS EC2 with different instance types
- Kubernetes pods with different resource limits
- Multi-cloud deployments

---

### 3. Least Connections
**Configuration:** `"loadBalancingAlgorithm": "LEAST_CONNECTIONS"`

**How it works:**
```
Backend 0: 5 active connections
Backend 1: 3 active connections ← Selected!
Backend 2: 7 active connections

Next request goes to Backend 1 (fewest connections)
```

**Pros:**
- ✅ Load-aware routing
- ✅ Adapts to real server load
- ✅ Great for long-lived connections
- ✅ Handles varying request times

**Cons:**
- ❌ O(n) time complexity (iterate all backends)
- ❌ More CPU overhead
- ❌ No session affinity

**Use Cases:**
- WebSocket connections
- Long-polling requests
- HTTP/2 streams
- Database connections
- Streaming services

**Real-World Examples:**
- WebSocket chat servers
- Video streaming
- Real-time dashboards
- GraphQL subscriptions

---

### 4. Random
**Configuration:** `"loadBalancingAlgorithm": "RANDOM"`

**How it works:**
```
Request 1 → Random backend (e.g., Backend 1)
Request 2 → Random backend (e.g., Backend 0)
Request 3 → Random backend (e.g., Backend 1)
... eventually evenly distributed (law of large numbers)
```

**Pros:**
- ✅ Stateless (no counter needed)
- ✅ Works with distributed LBs
- ✅ O(1) time complexity
- ✅ Simple implementation

**Cons:**
- ❌ Less predictable short-term
- ❌ Requires many requests for even distribution
- ❌ No session affinity

**Use Cases:**
- Distributed load balancers (no coordination)
- DNS-based load balancing
- Anycast routing
- Stateless microservices

**Real-World Examples:**
- Multiple LB instances without state sync
- CDN edge selection
- Multi-datacenter routing

---

### 5. IP Hash
**Configuration:** `"loadBalancingAlgorithm": "IP_HASH"`

**How it works:**
```
Client IP: 192.168.1.100
Hash: hash(192.168.1.100) = 12345
Index: 12345 % 3 = 0
→ Backend 0 (always for this IP)

Same client always goes to Backend 0
```

**Pros:**
- ✅ Session affinity/sticky sessions
- ✅ No distributed session store needed
- ✅ O(1) time complexity
- ✅ Deterministic routing

**Cons:**
- ❌ Poor handling of backend changes
- ❌ Uneven distribution with NAT
- ❌ Ignores server load
- ❌ Session loss on backend failure

**Use Cases:**
- Simple session persistence
- In-memory sessions
- Shopping carts
- WebSocket with session state

**Real-World Examples:**
- nginx `ip_hash`
- HAProxy `balance source`
- Simple web applications with sessions

---

### 6. Consistent Hashing
**Configuration:** `"loadBalancingAlgorithm": "CONSISTENT_HASH"`

**How it works:**
```
Hash ring with virtual nodes:
1. Place backends at 150 positions each on ring (virtual nodes)
2. Hash client IP to position on ring
3. Walk clockwise to find next backend
4. Same IP always finds same backend

Client IP: 192.168.1.100
Hash: 12345678
Ring position: 12345678
Walk clockwise → Backend A (at position 12350000)
→ Always Backend A for this IP
```

**Pros:**
- ✅ Session affinity (like IP Hash)
- ✅ Minimal redistribution on backend changes (~25% vs ~75%)
- ✅ Better for dynamic backends
- ✅ Industry standard for distributed systems

**Cons:**
- ❌ O(log n) time complexity (slower than IP Hash)
- ❌ More memory: O(B × V) where V = virtual nodes
- ❌ More complex to implement
- ❌ Still ignores server load

**Use Cases:**
- Auto-scaling environments
- Distributed caching (Memcached)
- Dynamic backend pools
- Cloud deployments

**Configuration Example:**
```json
{
  "loadBalancingAlgorithm": "CONSISTENT_HASH",
  "backends": [
    {"host": "localhost", "port": 9090},
    {"host": "localhost", "port": 9091},
    {"host": "localhost", "port": 9092}
  ]
}
```

**Real-World Examples:**
- Memcached client libraries
- Amazon DynamoDB partitioning
- Apache Cassandra token ring
- CDN edge server selection

**Key Benefit vs IP Hash:**
```
Scenario: 3 backends → 4 backends (add 1)

IP Hash:
- hash(ip) % 3 != hash(ip) % 4 for most IPs
- ~750/1000 clients (75%) get different backend
- 75% of sessions LOST

Consistent Hash:
- Only keys between new backend and previous backend move
- ~250/1000 clients (25%) get different backend  
- 75% of sessions PRESERVED
```

---

## 🎯 Decision Tree

### Choose Your Algorithm:

```
Do you need session persistence?
├─ YES → IP Hash (or Consistent Hashing for better HA)
└─ NO  → Do servers have different capacities?
    ├─ YES → Weighted Round-Robin
    └─ NO  → Do you have long-lived connections?
        ├─ YES → Least Connections
        └─ NO  → Round-Robin (simplest)
```

---

## 📈 Performance Characteristics

### Throughput (requests/second)
```
Round-Robin:           ████████████████ (baseline)
Weighted Round-Robin:  ███████████████  (slight overhead)
Least Connections:     ██████████████   (iteration overhead)
Random:                ████████████████ (same as RR)
IP Hash:               ████████████████ (same as RR)
Consistent Hash:       ██████████████   (TreeMap lookup)
```

### Latency (per request)
```
Round-Robin:           ████ (O(1))
Weighted Round-Robin:  ██████ (O(n))
Least Connections:     ████████ (O(n))
Random:                ████ (O(1))
IP Hash:               ████ (O(1))
Consistent Hash:       █████ (O(log n))
```

---

## 🔄 Hybrid Approaches

### Strategy 1: Weighted + Least Connections
```java
// For each backend:
score = activeConnections / weight

// Select backend with lowest score
```
**Benefits:** Considers both capacity and load

---

### Strategy 2: IP Hash with Fallback
```java
if (clientIp != null && !isNATed(clientIp)) {
    return selectIpHash(backends, clientIp);
} else {
    return selectLeastConnections(backends);
}
```
**Benefits:** Session affinity when possible, load-aware when not

---

### Strategy 3: Geographic + Round-Robin
```java
// First select datacenter based on client location
datacenter = selectByGeo(clientIp);
// Then round-robin within that datacenter
return selectRoundRobin(datacenter.backends);
```
**Benefits:** Lower latency + even distribution

---

## 🎤 Interview Questions

### Q: How do you choose a load balancing algorithm?

**Answer:**
"I consider several factors:

1. **Application State:**
   - Stateless → Round-Robin
   - Stateful → IP Hash or distributed sessions

2. **Server Heterogeneity:**
   - Identical → Round-Robin
   - Different specs → Weighted Round-Robin

3. **Connection Type:**
   - Short-lived (HTTP) → Round-Robin
   - Long-lived (WebSocket) → Least Connections

4. **Scale:**
   - Small, stable → IP Hash
   - Large, dynamic → Consistent Hashing

5. **HA Requirements:**
   - High → Distributed sessions + Round-Robin
   - Medium → IP Hash acceptable

The best approach is often hybrid - use different algorithms for different traffic patterns."

---

### Q: What's the most commonly used algorithm in production?

**Answer:**
"**Least Connections** and **Round-Robin** are most common:

**Round-Robin:**
- nginx default
- Simple and effective
- Works for 80% of use cases

**Least Connections:**
- Better for varying request times
- More sophisticated
- Used in cloud load balancers (AWS ALB)

**Weighted Round-Robin:**
- Growing in popularity with cloud/containers
- Essential for mixed instance types
- Kubernetes uses this with pod resources

**IP Hash:**
- Less common (session stores preferred)
- Still used for simple stateful apps
- nginx has `ip_hash` directive

**Consistent Hashing:**
- Specialized (caching, databases)
- Memcached, DynamoDB, Cassandra
- Not in typical web LBs"

---

## 📚 Real-World Load Balancer Configs

### nginx
```nginx
upstream backend {
    # Round-Robin (default)
    server backend1.example.com;
    server backend2.example.com;
    
    # Weighted
    server backend1.example.com weight=3;
    server backend2.example.com weight=1;
    
    # Least Connections
    least_conn;
    
    # IP Hash
    ip_hash;
}
```

### HAProxy
```
backend web_backend
    # Round-Robin (default)
    balance roundrobin
    
    # Least Connections
    balance leastconn
    
    # IP Hash
    balance source
    
    server web1 192.168.1.10:80 weight 2
    server web2 192.168.1.11:80 weight 1
```

### AWS ALB
```yaml
# Target Group with Least Outstanding Requests
TargetGroup:
  LoadBalancingAlgorithmType: least_outstanding_requests
  
  # Or Round-Robin
  LoadBalancingAlgorithmType: round_robin
  
  # Sticky Sessions (IP-based)
  Stickiness:
    Enabled: true
    Type: source_ip
```

---

## 🧪 Testing Each Algorithm

### Round-Robin Test
```bash
# Expect: Even distribution
for i in {1..30}; do curl -s http://localhost:8080/api/test | grep "Server Port"; done | sort | uniq -c
# Expected: 10, 10, 10
```

### Weighted Round-Robin Test
```bash
# With weights 3:2:1
# Expect: 50%, 33%, 17% distribution
for i in {1..60}; do curl -s http://localhost:8080/api/test; done
curl http://localhost:8080/stats
# Expected: ~30, ~20, ~10
```

### Least Connections Test
```bash
# Send long-running requests to one backend
# Expect: New requests go to other backends
# (Harder to test without simulating long requests)
```

### IP Hash Test
```bash
# Expect: All from same IP go to same backend
for i in {1..20}; do curl -s http://localhost:8080/api/test | grep "Server Port"; done | uniq -c
# Expected: 20 (all to one backend)
```

### Consistent Hashing Test
```bash
# Expect: Same as IP Hash - all from same IP go to same backend
# But better handling of backend changes
for i in {1..20}; do curl -s http://localhost:8080/api/test | grep "Server Port"; done | uniq -c
# Expected: 20 (all to one backend)

# Check logs for:
# "Consistent hash ring initialized with 150 virtual nodes per backend"
# "Ring: 450 entries, 150 virtual nodes/backend, 3 unique backends"
```

---

**Phase 4: COMPLETE!** 🎉

All algorithms implemented:
- ✅ Weighted Round-Robin
- ✅ IP Hash
- ✅ Consistent Hashing

**Total: 6 Load Balancing Algorithms**

Ready for Phase 5 - Connection Management! 🚀
