# Phase 4: Consistent Hashing - Complete Guide

## 🎯 What We Built

Implemented **Consistent Hashing** with virtual nodes - the most sophisticated load balancing algorithm. Minimizes session redistribution when backends are added or removed, essential for distributed caching systems.

## 📚 Key Concepts

### The Problem with Simple Hashing

**Simple Hash (IP Hash):**
```
backend_index = hash(client_ip) % backend_count
```

**Problem:** When backend count changes, almost ALL keys redistribute!

**Example:**
- 3 backends, 1000 clients
- Add 1 backend (now 4 total)
- hash(ip) % 3 != hash(ip) % 4 for most IPs
- Result: ~75% of clients get different backend
- All sessions LOST! 😱

### Consistent Hashing Solution

**Key Idea:** Place both backends AND keys on a hash ring (0 to 2^32-1)

**How it works:**
1. Hash each backend to position on ring
2. Hash each key (client IP) to position on ring
3. Walk clockwise from key's position
4. First backend found = selected backend

**Benefit:** Adding/removing backend only affects K/N keys!
- K = total keys
- N = number of backends

**Example:**
- 3 backends, 1000 clients
- Add 1 backend (now 4 total)
- Only ~25% of clients redistribute (250 clients)
- 75% keep same backend - sessions PRESERVED! 🎉

---

## 🎨 Visual Explanation

### Hash Ring Concept

```
         Ring (0 to 2^32-1)
              
              Backend A (hash=100)
                  ↓
      ┌───────────●────────────┐
      │                        │
      │    Client X (h=50)     │
  Backend C                 Backend B
  (hash=300)                (hash=200)
      │                        │
      └────────────────────────┘

Client X (hash=50) walks clockwise → finds Backend A (hash=100)
```

### With Virtual Nodes

**Problem:** With few backends, distribution is uneven

**Solution:** Each backend appears at MULTIPLE positions (virtual nodes)

```
         Ring with Virtual Nodes
              
    A1  A2  B1  A3  B2  C1  A4  B3  C2
     ●   ●   ●   ●   ●   ●   ●   ●   ●

Each backend has 3 virtual nodes (in reality, we use 150!)
Much more even distribution of keys
```

---

## 🏗️ Implementation Details

### Core Components

#### 1. ConsistentHashRing Class

**Data Structure:**
```java
TreeMap<Long, Backend> ring;
```
- Key: Hash value (position on ring)
- Value: Backend at that position
- TreeMap keeps keys sorted for efficient lookups

**Why TreeMap?**
- Sorted: Can find "next backend clockwise" efficiently
- O(log n) lookup using `ceilingEntry()`
- Red-black tree implementation

#### 2. Virtual Nodes

**Configuration:**
```java
private static final int VIRTUAL_NODES = 150;
```

**For each backend:**
- Create 150 virtual nodes
- Virtual node key: "backend_id:0", "backend_id:1", ..., "backend_id:149"
- Hash each virtual key
- Place on ring

**Why 150?**
- Balance between distribution quality and memory
- Typical range: 100-500
- More = better distribution, more memory
- Less = faster, uneven distribution

### Algorithm Complexity

| Operation | Time Complexity | Explanation |
|-----------|----------------|-------------|
| **Add Backend** | O(V × log(B×V)) | V=virtual nodes, B=backends. Add V nodes to TreeMap. |
| **Remove Backend** | O(V × log(B×V)) | Remove V nodes from TreeMap. |
| **Lookup** | O(log(B×V)) | Binary search in TreeMap. |
| **Space** | O(B × V) | Store B backends × V virtual nodes. |

### Hash Function

**Using MD5:**
```java
MessageDigest md = MessageDigest.getInstance("MD5");
md.update(key.getBytes());
byte[] digest = md.digest();
// Convert first 8 bytes to long
```

**Why MD5?**
- Fast enough for load balancing
- Good distribution
- Not security-critical (no need for SHA-256)
- Widely available

**Alternatives:**
- MurmurHash: Faster, similar distribution
- SHA-1: Slower, overkill
- FNV-1a: Simple, decent distribution

---

## 🚀 How to Use

### Configuration

Edit `src/main/resources/config.json`:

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

Or use pre-configured file:
```bash
java -cp target/loadbalancer-1.0-SNAPSHOT.jar \
  com.learningsystemdesign.loadbalancer.LoadBalancerMain \
  src/main/resources/config-consistenthash.json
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

2. **Start load balancer:**
```bash
# Terminal 4
java -cp target/loadbalancer-1.0-SNAPSHOT.jar \
  com.learningsystemdesign.loadbalancer.LoadBalancerMain \
  src/main/resources/config-consistenthash.json
```

3. **Test session persistence (same as IP Hash):**
```bash
# All requests from localhost should go to same backend
for i in {1..20}; do 
  curl -s http://localhost:8080/api/test | grep "Server Port"
done | uniq -c
```

**Expected:** All 20 requests to SAME backend (like IP Hash)

---

## 🧪 Testing Scenarios

### Test 1: Session Persistence

**Same as IP Hash behavior:**
```bash
# 20 requests from same IP → same backend
for i in {1..20}; do
  curl -s http://localhost:8080/api/test | grep "Server Port"
done | sort | uniq -c

# Expected: 20 (all to one backend)
```

---

### Test 2: Minimal Redistribution (Manual Test)

**This test shows the key benefit of consistent hashing!**

**Steps:**

1. **Start with 3 backends, send 30 requests, note distribution:**
```bash
# Send 30 requests with different "simulated" IPs
# (In reality, all from localhost, but imagine different IPs)
for i in {1..30}; do curl -s http://localhost:8080/api/test; done
curl http://localhost:8080/stats
# Note: Backend A gets 10, B gets 10, C gets 10 (example)
```

2. **Add 4th backend:**
```bash
# Terminal 5
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9093
```

3. **Update config to include 4th backend, restart LB**

4. **Send same requests again, check redistribution:**
```bash
# With IP Hash: ~75% would change backends
# With Consistent Hash: only ~25% change backends
```

**Expected:**
- IP Hash: Most clients get different backend
- Consistent Hash: Only ~1/4 of clients get different backend

---

### Test 3: Backend Failure

**Steps:**
1. All requests from IP X go to Backend A
2. Kill Backend A
3. Wait for health check
4. Requests from IP X now go to Backend B or C

**Learning:**
- Session still lost (no replication)
- But consistent hashing picks next backend on ring
- Deterministic failover

---

## 🎤 Interview Questions & Answers

### Q1: How does consistent hashing work?

**Answer:**
"Consistent hashing uses a hash ring (0 to 2^32-1). Both backends and keys (client IPs) are hashed to positions on this ring. To find a backend for a key:

1. Hash the key to a position on the ring
2. Walk clockwise from that position
3. First backend encountered is selected

The key benefit: when you add or remove a backend, only the keys between that backend and the previous backend need to be redistributed. With N backends, only ~K/N keys move (where K is total keys), compared to simple hashing where almost all keys move."

---

### Q2: Why do we need virtual nodes?

**Answer:**
"Without virtual nodes, with only 3-4 backends, the hash distribution is very uneven. One backend might handle 50% of keys while another handles only 10%.

Virtual nodes solve this by placing each backend at multiple positions on the ring (we use 150 positions per backend). This provides:

1. **More even distribution:** Keys are spread more uniformly
2. **Better load balancing:** Each backend gets roughly equal share
3. **Smoother transitions:** When removing a backend, its load is distributed among ALL other backends, not just one

The tradeoff: more memory (B × V entries in TreeMap) and slightly slower add/remove operations. But lookup is still O(log n) and the distribution quality is worth it."

---

### Q3: Consistent hashing vs simple hashing (IP Hash)?

**Answer:**
"**Simple Hashing (IP Hash):**
```
index = hash(ip) % backend_count
```
- Pro: O(1) lookup, very simple
- Con: Adding/removing backend redistributes ~75-100% of keys
- Example: 3→4 backends = 75% of sessions lost

**Consistent Hashing:**
```
Place backends on ring, find next backend clockwise
```
- Pro: Only ~K/N keys redistributed (25% for 3→4)
- Con: O(log n) lookup, more complex, more memory
- Example: 3→4 backends = only 25% of sessions lost

**When to use:**
- **Simple Hash:** Fixed backend count, never changes
- **Consistent Hash:** Dynamic backends, auto-scaling, distributed caches

**Real-world:**
- Simple hash: nginx ip_hash (stable web apps)
- Consistent hash: Memcached, DynamoDB, Cassandra (dynamic systems)"

---

### Q4: What are the limitations of consistent hashing?

**Answer:**
"**1. Complexity:**
- Harder to understand and implement
- Requires TreeMap or similar sorted structure
- Debugging is more difficult

**2. Not Load-Aware:**
- Ignores actual backend load
- Doesn't consider CPU/memory usage
- Fixed routing regardless of conditions

**3. Memory Overhead:**
- Stores B × V entries (e.g., 3 backends × 150 = 450 entries)
- More memory than simple algorithms
- Not significant for most use cases

**4. Still Loses Sessions on Failure:**
- If backend fails, those sessions are lost
- No session replication/migration
- Need distributed session store for true HA

**5. O(log n) vs O(1):**
- Slower than simple hash modulo
- Negligible for typical backend counts (< 100)
- Matters at very large scale (1000s of backends)

**Better Solutions for HA:**
- Distributed session store (Redis)
- Session replication
- Stateless applications with JWTs"

---

### Q5: How is this used in real systems?

**Answer:**
"**1. Memcached Client Libraries:**
- Client-side consistent hashing
- Each client independently determines which Memcached server to use
- Adding Memcached server doesn't invalidate all cache

**2. Amazon DynamoDB:**
- Partition key hashed to consistent hash ring
- Each node responsible for range on ring
- Adding nodes only requires moving adjacent ranges

**3. Apache Cassandra:**
- Token ring using consistent hashing
- Each node owns token range
- Virtual nodes for better distribution
- Adding node: takes tokens from multiple nodes

**4. Content Delivery Networks (CDN):**
- Route requests to edge servers
- Consistent hashing on content URL
- Better cache hit rate (same content → same edge)

**5. Distributed Caching:**
- Redis Cluster
- Hazelcast
- Apache Ignite
- All use consistent hashing for partitioning"

---

### Q6: How would you improve this implementation?

**Answer:**
"**1. Weighted Consistent Hashing:**
```java
// More powerful servers get more virtual nodes
backend1: 200 virtual nodes (high capacity)
backend2: 100 virtual nodes (medium capacity)
backend3: 50 virtual nodes (low capacity)
```

**2. Bounded Loads:**
- Limit max load per backend
- If backend overloaded, skip to next on ring
- Prevents hot spots

**3. Replication:**
- Walk K steps clockwise
- Store on K backends (primary + replicas)
- Fault tolerance

**4. Health Check Integration:**
- Automatically remove unhealthy backends from ring
- Add back when healthy
- Seamless failover

**5. Monitoring:**
- Track distribution uniformity
- Alert on imbalanced distribution
- Metrics: min/max/avg keys per backend

**6. Different Hash Functions:**
- MurmurHash for better performance
- Configurable hash function
- Support custom hash strategies"

---

## ⚖️ Trade-offs

### Pros ✅

1. **Minimal Redistribution**
   - Only ~K/N keys move when adding backend
   - Most sessions preserved
   - Graceful scaling

2. **Better Than IP Hash**
   - 75% fewer session losses
   - Works with auto-scaling
   - Dynamic backend management

3. **Deterministic**
   - Same input → same output
   - Predictable behavior
   - Easy to debug (mostly)

4. **Industry Standard**
   - Proven in production systems
   - Well-understood algorithm
   - Lots of references/examples

### Cons ❌

1. **Complexity**
   - Harder to implement
   - Harder to explain
   - More code to maintain

2. **Memory Overhead**
   - B × V entries in TreeMap
   - More memory than simple hash
   - Not significant for small B

3. **O(log n) Lookup**
   - Slower than O(1) simple hash
   - TreeMap binary search
   - Negligible for typical loads

4. **Still Not Load-Aware**
   - Ignores backend CPU/memory
   - Can't rebalance on overload
   - Fixed routing

---

## 💡 Best Practices

### Virtual Nodes Configuration

**Recommended values:**
- **Small cluster (3-10 backends):** 150-200 virtual nodes
- **Medium cluster (10-50 backends):** 100-150 virtual nodes
- **Large cluster (50+ backends):** 50-100 virtual nodes

**Why fewer for larger clusters?**
- More backends = already good distribution
- Less need for virtual nodes
- Save memory and computation

### When to Use

**Good Use Cases:**
- Auto-scaling environments
- Distributed caching
- Dynamic backend pools
- Cloud deployments

**Not Suitable For:**
- Fixed backend count (use IP Hash)
- Stateless apps (use Round-Robin)
- High availability needs (use distributed sessions)

### Integration Tips

1. **Pre-compute ring:** Build ring at startup, not per request
2. **Cache lookups:** Cache IP → Backend mappings if needed
3. **Monitor distribution:** Ensure even key distribution
4. **Test failover:** Simulate backend additions/removals

---

## 📊 Comparison: All Hashing Algorithms

| Feature | IP Hash | Consistent Hash |
|---------|---------|-----------------|
| **Lookup** | O(1) | O(log n) |
| **Memory** | O(1) | O(B × V) |
| **Redistribution** | ~75-100% | ~K/N (25%) |
| **Complexity** | Simple | Medium |
| **Virtual Nodes** | No | Yes |
| **Distribution** | Poor (with few backends) | Good |
| **Best For** | Fixed backends | Dynamic backends |

---

## 🎓 What You Should Understand

After implementing Consistent Hashing:

1. ✅ **Hash ring concept** - how it minimizes redistribution
2. ✅ **Virtual nodes** - why they improve distribution
3. ✅ **TreeMap usage** - sorted map for efficient lookup
4. ✅ **Trade-offs** - when to use vs simpler algorithms
5. ✅ **Real-world usage** - Memcached, DynamoDB, Cassandra
6. ✅ **Comparison** - consistent hash vs simple hash

---

## 🔗 References

- [Original Consistent Hashing Paper (1997)](https://www.akamai.com/us/en/multimedia/documents/technical-publication/consistent-hashing-and-random-trees-distributed-caching-protocols-for-relieving-hot-spots-on-the-world-wide-web-technical-publication.pdf)
- [Memcached Consistent Hashing](https://github.com/memcached/memcached/wiki/ProgrammingTricks#consistent-hashing)
- [DynamoDB Partitioning](https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/HowItWorks.Partitions.html)
- [Cassandra Token Ring](https://cassandra.apache.org/doc/latest/architecture/dynamo.html#consistent-hashing)

---

**Congratulations! 🎉** You've completed Phase 4!

You now understand ALL major load balancing algorithms:
- ✅ Round-Robin
- ✅ Weighted Round-Robin
- ✅ Least Connections
- ✅ Random
- ✅ IP Hash
- ✅ Consistent Hashing

**Next:** Ready for Phase 5 - Connection Management! 🚀
