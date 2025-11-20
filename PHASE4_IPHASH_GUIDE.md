# Phase 4: IP Hash Algorithm - Complete Guide

## 🎯 What We Built

Implemented **IP Hash** algorithm that routes requests from the same client IP to the same backend server, providing simple session affinity/sticky sessions.

## 📚 Key Concepts

### IP Hash Algorithm

**Purpose:** Session persistence - same client always routes to same backend

**How it works:**
1. Extract client IP address from request
2. Hash the IP address (using Java's `hashCode()`)
3. Modulo by number of healthy backends
4. Select backend at that index
5. Same IP always produces same hash → same backend

**Formula:**
```
backend_index = abs(hash(client_ip)) % backend_count
```

**Example:**
```
Client IP: 192.168.1.100
Hash: 1234567890
Backends: 3
Index: 1234567890 % 3 = 0 → Backend at index 0
```

## 🎯 Use Cases

### 1. **Session Affinity (Sticky Sessions)**
- Application stores session data in memory
- User logs in, backend stores session
- Subsequent requests must go to same backend
- Without IP hash: user gets different backend → session lost

### 2. **Stateful Applications**
- Shopping carts stored in server memory
- In-progress file uploads
- WebSocket connections
- Server-side caching

### 3. **Consistent User Experience**
- A/B testing: same user sees same variant
- Feature flags: consistent feature availability
- Debugging: easier to trace user requests

### 4. **Avoiding Distributed State**
- Simpler than distributed session stores
- No Redis/Memcached needed for sessions
- Lower latency (no network hop for session)

## 🏗️ Implementation Details

### Algorithm Characteristics

**Time Complexity:** O(1)
- Hash computation: O(1)
- Modulo operation: O(1)
- Array access: O(1)

**Space Complexity:** O(1)
- No additional data structures
- Stateless algorithm

**Thread Safety:** ✅
- Read-only operations
- No shared mutable state
- Safe for concurrent requests

### Code Flow

```java
// 1. Extract client IP in RequestHandler
String clientIp = exchange.getRemoteAddress().getAddress().getHostAddress();

// 2. Pass to BackendManager
Backend backend = backendManager.selectBackend(clientIp);

// 3. IP Hash algorithm
int hash = clientIp.hashCode();
hash = Math.abs(hash);
int index = hash % healthyBackends.size();
return healthyBackends.get(index);
```

### Hash Function

Using Java's built-in `String.hashCode()`:
- Fast (O(n) where n = string length)
- Good distribution for IP addresses
- Deterministic (same input → same output)
- No cryptographic security needed

## 🚀 How to Use

### Configuration

Edit `src/main/resources/config.json`:

```json
{
  "loadBalancingAlgorithm": "IP_HASH",
  "backends": [
    {"host": "localhost", "port": 9090},
    {"host": "localhost", "port": 9091},
    {"host": "localhost", "port": 9092}
  ]
}
```

Or use the pre-configured file:
```bash
java -cp target/loadbalancer-1.0-SNAPSHOT.jar \
  com.learningsystemdesign.loadbalancer.LoadBalancerMain \
  src/main/resources/config-iphash.json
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

2. **Start load balancer with IP hash config:**
```bash
# Terminal 4
java -cp target/loadbalancer-1.0-SNAPSHOT.jar \
  com.learningsystemdesign.loadbalancer.LoadBalancerMain \
  src/main/resources/config-iphash.json
```

3. **Test from single client (same IP):**
```bash
# Send 10 requests from localhost
for i in {1..10}; do 
  curl -s http://localhost:8080/api/test | grep "Server Port"
done
```

**Expected:** All 10 requests go to the SAME backend (consistent hashing)

4. **Test from different clients:**
```bash
# Simulate different IPs using X-Forwarded-For (if supported)
# Or test from different machines/VMs

# From localhost: Always goes to same backend
# From 192.168.1.100: Always goes to (possibly different) backend
# From 192.168.1.101: Always goes to (possibly different) backend
```

## 🧪 Testing Scenarios

### Test 1: Session Persistence

**Goal:** Verify same client always goes to same backend

**Steps:**
```bash
# Send 20 requests from same IP
for i in {1..20}; do
  curl -s http://localhost:8080/api/test | grep "Server Port"
done | sort | uniq -c
```

**Expected Output:**
```
20 Server Port: 9090    (or 9091, or 9092 - but always the SAME one)
```

---

### Test 2: Different Clients, Different Backends

**Goal:** Verify different IPs can go to different backends

**Setup:** Need to test from multiple IPs (different machines, Docker containers, or VMs)

**Expected:** Different clients can map to different backends

---

### Test 3: Backend Failure and Recovery

**Scenario:** Backend fails, sessions on it are lost

**Steps:**
1. Send request from Client A → Goes to Backend 9090
2. Kill Backend 9090
3. Wait for health check to mark it unhealthy
4. Send request from Client A again

**Expected:**
- Client A now goes to different backend (9091 or 9092)
- Hash recalculates with 2 backends instead of 3
- **Session is lost** (limitation of IP hash)

**Learning:** IP Hash doesn't preserve sessions during backend failures

---

### Test 4: Backend Addition

**Scenario:** New backend added

**Steps:**
1. Client A → Backend 9090
2. Add Backend 9093
3. Client A sends request again

**Expected:**
- Might route to different backend
- Hash recalculates with 4 backends
- **Session might be lost**

**Learning:** IP Hash doesn't handle dynamic backend changes well

---

## 🎤 Interview Questions & Answers

### Q1: How does IP Hash provide session affinity?

**Answer:**
"IP Hash hashes the client IP address and uses modulo to select a backend. Since the hash function is deterministic, the same IP always produces the same hash, which maps to the same backend index.

For example:
- Client 192.168.1.100 → hash(192.168.1.100) = 1234567 → 1234567 % 3 = 0 → Backend 0
- Every request from 192.168.1.100 goes to Backend 0
- Session data stored on Backend 0 is available for all requests from that client

This provides simple session affinity without distributed session stores."

---

### Q2: What are the limitations of IP Hash?

**Answer:**
"**1. Backend Changes:**
- Adding/removing backends changes the modulo base
- Same IP might hash to different backend
- Sessions are redistributed and lost
- Example: 3 backends → client goes to index 2
  - Remove one backend (now 2 backends) → client goes to index 0
  - Session lost!

**2. Uneven Distribution:**
- Clients behind NAT appear as single IP
- Corporate networks: 1000 users → 1 IP → 1 backend
- Can overload single backend

**3. No Load Balancing:**
- Ignores backend load/capacity
- Can't rebalance if one backend is overloaded
- Fixed routing regardless of conditions

**4. Health Check Issues:**
- If backend fails, all sessions on it are lost
- No session migration/replication
- Users must re-login

**Better Solution:** Consistent Hashing (minimizes redistribution)"

---

### Q3: IP Hash vs Consistent Hashing?

**Answer:**
"**IP Hash (Simple Hashing):**
```
index = hash(ip) % backend_count
```
- Simple, fast
- Problem: Adding/removing backends redistributes ALL keys
- Example: 3 → 4 backends, 75% of sessions redistributed

**Consistent Hashing:**
```
Uses hash ring with virtual nodes
Backends distributed on ring
Keys hash to ring, use next backend clockwise
```
- More complex
- Problem: Only K/N keys redistributed (K=keys, N=new backend count)
- Example: 3 → 4 backends, only 25% redistributed

**When to use:**
- IP Hash: Fixed backend count, simple session affinity
- Consistent Hashing: Dynamic backend count, distributed caching"

---

### Q4: How do you handle clients behind NAT?

**Answer:**
"**Problem:**
- Corporate network: 1000 users behind single IP
- All route to same backend
- Uneven distribution, overload

**Solutions:**

**1. Use X-Forwarded-For header:**
```java
// Get real client IP from proxy chain
String clientIp = request.getHeader("X-Forwarded-For");
if (clientIp == null) {
    clientIp = request.getRemoteAddr();
}
```

**2. Hash multiple attributes:**
```java
// Hash IP + User-Agent + Cookie
String hashInput = clientIp + userAgent + sessionCookie;
int hash = hashInput.hashCode();
```

**3. Use Cookie-Based Sticky Sessions:**
- Generate random session ID
- Store in cookie
- Hash session ID instead of IP
- Better distribution

**4. Switch Algorithm:**
- Use Least Connections for NAT clients
- Use IP Hash for regular clients
- Hybrid approach"

---

### Q5: Real-world examples of IP Hash usage?

**Answer:**
"**1. nginx upstream with ip_hash:**
```nginx
upstream backend {
    ip_hash;
    server backend1.example.com;
    server backend2.example.com;
}
```
- Simple session affinity
- No distributed session store needed

**2. HAProxy source IP persistence:**
```
balance source
```
- Same concept
- Used for WebSocket connections

**3. Kubernetes Service with SessionAffinity:**
```yaml
sessionAffinity: ClientIP
```
- Routes same client to same pod
- Simple stateful apps

**4. CDN Origin Selection:**
- Route same content to same origin
- Improve origin cache hit rate
- Reduce origin load"

---

## ⚖️ Trade-offs

### Pros ✅

1. **Simple Implementation**
   - Easy to understand
   - O(1) time complexity
   - No extra data structures

2. **No Distributed State**
   - No Redis/Memcached needed
   - Lower latency
   - Simpler architecture

3. **Deterministic**
   - Same input → same output
   - Predictable behavior
   - Easy to debug

4. **Stateless Load Balancer**
   - No state stored in LB
   - Multiple LB instances work independently
   - Easy to scale LB itself

### Cons ❌

1. **Session Loss on Backend Changes**
   - Add/remove backend → sessions redistributed
   - Can't do rolling deployments easily
   - Downtime affects users

2. **Uneven Distribution**
   - NAT problem
   - Corporate networks
   - Can overload backends

3. **No Load Awareness**
   - Ignores backend CPU/memory
   - Can't rebalance
   - Fixed routing

4. **Doesn't Scale Well**
   - Adding backends causes disruption
   - Not good for auto-scaling
   - Better solutions exist (consistent hashing)

---

## 💡 Best Practices

### When to Use IP Hash

**Good Use Cases:**
- Small, stable backend pool (3-5 servers)
- Low churn (backends rarely change)
- Simple stateful apps
- Development/testing

**Bad Use Cases:**
- Auto-scaling environments
- Frequent deployments
- Large backend pools
- High availability requirements

### Alternative Solutions

**Instead of IP Hash, consider:**

1. **Cookie-Based Sticky Sessions:**
   - Better distribution
   - Works with NAT
   - More control

2. **Consistent Hashing:**
   - Handles backend changes better
   - Only K/N keys redistributed
   - Better for dynamic environments

3. **Distributed Session Store:**
   - Redis/Memcached
   - No session loss
   - True high availability
   - Any backend can serve any request

4. **Stateless Applications:**
   - Best solution!
   - JWT tokens
   - No session state
   - True horizontal scaling

---

## 🔜 What's Next?

Continue Phase 4 with:
- **Consistent Hashing:** Better handling of backend changes
  - Virtual nodes
  - Hash ring
  - Minimal key redistribution

---

## 📊 Algorithm Comparison

| Feature | IP Hash | Consistent Hash | Cookie-Based |
|---------|---------|-----------------|--------------|
| **Complexity** | Simple | Medium | Medium |
| **Redistribution** | High | Low | None |
| **NAT Handling** | Poor | Poor | Good |
| **Load Aware** | No | No | Yes (with LB) |
| **HA** | Poor | Medium | Good |
| **Best For** | Simple apps | Caches | Web apps |

---

## 🎓 What You Should Understand

After implementing IP Hash:

1. ✅ **Session affinity concept** - why applications need it
2. ✅ **Hash-based routing** - how hashing provides consistency
3. ✅ **Modulo problem** - why backend changes cause issues
4. ✅ **NAT problem** - uneven distribution challenge
5. ✅ **Trade-offs** - when to use vs when to avoid
6. ✅ **Alternatives** - consistent hashing, cookies, distributed sessions

---

**Congratulations! 🎉** You've implemented IP Hash algorithm!

**Next:** Ready for Consistent Hashing? 🚀

---

## 🔗 References

- [nginx ip_hash](http://nginx.org/en/docs/http/ngx_http_upstream_module.html#ip_hash)
- [HAProxy balance source](http://cbonte.github.io/haproxy-dconv/2.4/configuration.html#4-balance)
- [Consistent Hashing Paper](https://www.akamai.com/us/en/multimedia/documents/technical-publication/consistent-hashing-and-random-trees-distributed-caching-protocols-for-relieving-hot-spots-on-the-world-wide-web-technical-publication.pdf)
