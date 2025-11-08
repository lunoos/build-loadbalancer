# Phase 1: Basic Reverse Proxy - Complete Guide

## 🎯 What We Built
A basic reverse proxy that can forward HTTP requests from clients to backend servers. This is the foundation upon which we'll build a production-grade load balancer.

## 📚 Key Concepts Learned

### 1. Reverse Proxy vs Forward Proxy

**Forward Proxy (Client-side proxy):**
- Sits between clients and the internet
- Hides client identity
- Examples: Corporate proxies, VPNs
- Use cases: Access control, caching, anonymity

```
Client → Forward Proxy → Internet → Server
```

**Reverse Proxy (Server-side proxy):**
- Sits between internet and servers
- Hides server identity
- Examples: nginx, HAProxy, our load balancer
- Use cases: Load balancing, SSL termination, caching, security

```
Client → Internet → Reverse Proxy → Backend Servers
```

**Interview Question:** "What's the difference?"
**Answer:** "A forward proxy sits on the client side and forwards requests to the internet, hiding the client. A reverse proxy sits on the server side and forwards requests to backend servers, hiding the servers. Load balancers are reverse proxies with additional routing logic."

### 2. Layer 4 vs Layer 7 Load Balancing

**Layer 4 (Transport Layer - TCP/UDP):**
- Operates at TCP/IP level
- Routes based on: IP address, port number
- Pros: Very fast, low latency, protocol agnostic
- Cons: No application-level intelligence
- Examples: AWS NLB, HAProxy (TCP mode)

**Layer 7 (Application Layer - HTTP/HTTPS):**
- Operates at HTTP level
- Routes based on: URL path, headers, cookies, content
- Pros: Smart routing, content-based decisions, SSL termination
- Cons: Slower than L4, must understand protocol
- Examples: AWS ALB, nginx, HAProxy (HTTP mode), **our load balancer**

```
Layer 7: Can route /api to one server, /images to another
Layer 4: Can only route based on port (all HTTP to one pool)
```

**Interview Question:** "When would you use L4 vs L7?"
**Answer:**
- L4: When you need maximum performance, simple routing, or non-HTTP protocols (databases, game servers)
- L7: When you need content-based routing, SSL termination, caching, or HTTP-specific features

### 3. HTTP Request/Response Flow

Our load balancer implements the complete HTTP proxy flow:

```
1. Client sends HTTP request to LB
   ↓
2. LB receives request (RequestHandler.handle())
   ↓
3. LB selects backend (BackendManager.selectBackend())
   ↓
4. LB forwards request to backend (HttpForwarder.forward())
   - Copy HTTP method (GET, POST, etc.)
   - Copy headers (except hop-by-hop headers)
   - Copy request body (for POST/PUT)
   - Add X-Forwarded-* headers for tracing
   ↓
5. Backend processes request
   ↓
6. Backend sends response to LB
   ↓
7. LB forwards response to client
   - Copy status code
   - Copy headers (except hop-by-hop headers)
   - Copy response body
   ↓
8. Client receives response
```

### 4. Hop-by-Hop Headers

Some HTTP headers are meant for a single connection hop and should NOT be forwarded:

**Hop-by-hop headers (don't forward):**
- Connection
- Keep-Alive
- Proxy-Authenticate
- Proxy-Authorization
- TE
- Trailers
- Transfer-Encoding
- Upgrade

**End-to-end headers (forward):**
- Content-Type
- Content-Length
- Authorization
- Cookie
- User-Agent
- etc.

**Interview Question:** "Why not forward Connection header?"
**Answer:** "Connection header controls the specific connection between two systems. If we forward it, we might accidentally close the wrong connection. Each hop (client→LB, LB→backend) should manage its own connection headers."

### 5. X-Forwarded Headers

We add these headers for traceability:

- `X-Forwarded-For`: Original client IP address
- `X-Forwarded-Proto`: Original protocol (http/https)
- `X-Forwarded-Host`: Original host header

**Why?** Backend servers need to know the original client info, not just the load balancer's IP.

**Interview Question:** "Why does backend need to know client IP?"
**Answer:** "For logging, security (IP-based rate limiting), geolocation, analytics, and compliance. Without X-Forwarded-For, backend only sees the load balancer's IP for all requests."

## 🏗️ Architecture Components

### 1. LoadBalancerConfig
- **Purpose:** External configuration management
- **Interview Tip:** Always discuss configuration as code vs external config
- **Learning:** JSON deserialization, default values, validation

### 2. Backend
- **Purpose:** Represents a backend server with metadata
- **State Tracking:** Health, active connections, request counts
- **Thread Safety:** AtomicInteger/AtomicLong for concurrent updates
- **Interview Tip:** Discuss thread-safe counters vs synchronized blocks

### 3. BackendManager
- **Purpose:** Manages backend pool and selection algorithm
- **Thread Safety:** CopyOnWriteArrayList for concurrent reads
- **Algorithms:** Round-robin, least connections, random
- **Interview Question:** "Why CopyOnWriteArrayList?"
- **Answer:** "Our workload is read-heavy (selecting backends) and write-rarely (adding/removing backends). CopyOnWriteArrayList optimizes for this by allowing lock-free reads at the cost of copying on writes."

### 4. HttpForwarder
- **Purpose:** Proxies HTTP requests/responses
- **Key Features:**
  - Header copying/filtering
  - Request body forwarding
  - Timeout configuration
  - Connection pooling (via Apache HttpClient)

### 5. RequestHandler
- **Purpose:** Handles incoming requests
- **Flow:** Receive → Select Backend → Forward → Return

### 6. LoadBalancerServer
- **Purpose:** HTTP server with thread pool
- **Thread Pool Size:** `2 * CPU cores` (rule of thumb for I/O-bound)
- **Interview Question:** "How many threads?"
- **Answer:** "Depends on workload. For I/O-bound (network calls), typically 2x CPU cores. For CPU-bound, 1x cores. We'll improve this in Phase 10 with NIO."

## 🎤 Interview Questions & Answers

### Q1: How does a load balancer work?
**Answer:**
"A load balancer sits between clients and backend servers, distributing incoming requests across multiple servers. It:
1. Receives client requests
2. Selects a backend using an algorithm (round-robin, least connections, etc.)
3. Forwards the request to the selected backend
4. Returns the backend's response to the client

This provides high availability, better resource utilization, and fault tolerance."

### Q2: What happens if a backend server goes down?
**Answer:**
"In our current Phase 1 implementation, the request fails with 502 Bad Gateway. In Phase 3, we'll add health checks to automatically detect failed servers and remove them from the pool. We'll also add retry logic in Phase 7 to try another backend if one fails."

### Q3: Can you explain the request flow in detail?
**Answer:**
(Walk through the flow diagram in section 3 above)

### Q4: Why use a thread pool instead of creating a thread per request?
**Answer:**
"Thread creation is expensive (memory allocation, OS overhead). Thread pools:
- Reuse threads, avoiding creation/destruction overhead
- Limit max concurrent threads, preventing resource exhaustion
- Provide better performance through thread reuse
- Allow backpressure (queue requests when all threads busy)

However, in Phase 10 we'll switch to NIO which uses fewer threads and handles more connections."

### Q5: How would you handle very large request/response bodies?
**Answer:**
"Our current implementation buffers the entire body in memory, which doesn't scale. In production:
- Stream data chunk-by-chunk instead of buffering
- Set max body size limits
- Use chunked transfer encoding
- Consider HTTP/2 for better handling of multiple streams

We'll improve this in Phase 10."

### Q6: What are the main bottlenecks in your implementation?
**Answer:**
"1. Blocking I/O - each request ties up a thread
2. Buffering bodies - high memory usage for large bodies
3. No connection pooling optimization yet (Phase 5)
4. Single LB instance - no horizontal scaling
5. No caching

We'll address these in later phases."

## 🧪 Testing

### Test Scenario 1: Single Backend
```bash
# Terminal 1: Start backend
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9090

# Terminal 2: Start LB
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.LoadBalancerMain

# Terminal 3: Test
curl http://localhost:8080/api/test
```

### Test Scenario 2: Multiple Backends (Round-Robin)
```bash
# Start 3 backends in separate terminals
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9090
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9091
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9092

# Start LB
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.LoadBalancerMain

# Send 10 requests - should round-robin across backends
for i in {1..10}; do curl http://localhost:8080/api/test | grep "Server Port"; done
```

### Test Scenario 3: Health & Stats
```bash
# Check LB health
curl http://localhost:8080/health

# Check statistics
curl http://localhost:8080/stats
```

## 📊 Metrics to Observe

Look at the stats endpoint output:
- **Total Requests:** How many requests each backend handled
- **Error Rate:** Percentage of failed requests
- **Active Connections:** Current concurrent connections
- **Distribution:** With round-robin, should be roughly equal

## 🎓 What You Should Understand

After Phase 1, you should be able to explain:

1. ✅ **Reverse proxy concept** - what it is, how it differs from forward proxy
2. ✅ **L4 vs L7** - trade-offs and when to use each
3. ✅ **HTTP proxying** - how to forward requests and responses correctly
4. ✅ **Header handling** - which to forward, which to add, which to skip
5. ✅ **Thread pools** - why we use them, sizing considerations
6. ✅ **Basic routing** - how to select a backend server
7. ✅ **Error handling** - what happens when backend fails

## 🔜 What's Next (Phase 2)?

We've already implemented multiple backends and round-robin! In Phase 2, we'll:
- Deep dive into load balancing algorithms
- Add weighted round-robin
- Improve algorithm selection
- Add more comprehensive testing
- Understand trade-offs of each algorithm

## 💡 Pro Tips

1. **Always discuss trade-offs** in interviews - nothing is perfect
2. **Draw diagrams** - visual explanations are powerful
3. **Mention real systems** - "This is similar to how nginx/HAProxy works..."
4. **Start simple, then evolve** - "We could start with round-robin, then add health checks..."
5. **Consider scale** - "This works for N requests, but at scale we'd need..."

## 📖 Additional Reading

- [MDN: HTTP Headers](https://developer.mozilla.org/en-US/docs/Web/HTTP/Headers)
- [nginx reverse proxy guide](https://docs.nginx.com/nginx/admin-guide/web-server/reverse-proxy/)
- [HAProxy documentation](http://www.haproxy.org/#docs)
- [System Design Primer - Load Balancing](https://github.com/donnemartin/system-design-primer#load-balancer)

---

**Congratulations! 🎉** You've completed Phase 1 and built a working reverse proxy!

You now understand the fundamentals and can confidently discuss load balancer basics in interviews.

**Next:** Move to Phase 2 when ready, or practice explaining Phase 1 concepts first!

