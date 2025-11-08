# Load Balancer - Interview Questions & Answers

## 📚 Complete Interview Preparation Guide

This document contains all the important questions you might face in system design interviews related to load balancers, along with comprehensive answers.

---

## 🎯 Phase 1: Basic Concepts

### Q1: What is a load balancer?

**Answer:**
"A load balancer is a reverse proxy that distributes incoming network traffic across multiple backend servers. Its main purposes are:
1. **High Availability** - If one server fails, others can handle the load
2. **Scalability** - Add more servers to handle more traffic
3. **Performance** - Distribute load evenly, prevent any single server from becoming a bottleneck
4. **Flexibility** - Perform maintenance without downtime

Load balancers can operate at Layer 4 (TCP/UDP) or Layer 7 (HTTP/HTTPS) of the OSI model."

**Follow-up Topics:**
- Different types of load balancers
- Hardware vs software load balancers
- Cloud load balancers (AWS ALB/NLB, GCP Load Balancer)

---

### Q2: What's the difference between a reverse proxy and a forward proxy?

**Answer:**
"The key difference is which side they protect:

**Forward Proxy (Client-side):**
- Sits between clients and the internet
- Clients know they're using it
- Hides client identity from servers
- Use cases: Content filtering, caching, bypassing restrictions
- Example: Corporate proxy, VPN

**Reverse Proxy (Server-side):**
- Sits between internet and servers
- Clients don't know it exists
- Hides server identity from clients
- Use cases: Load balancing, SSL termination, caching, security
- Examples: nginx, HAProxy, our load balancer

Visual:
```
Forward:  Client → Proxy → Internet → Server
Reverse:  Client → Internet → Proxy → Servers
```

A load balancer is a type of reverse proxy with routing logic."

---

### Q3: Layer 4 vs Layer 7 load balancing - explain and compare.

**Answer:**
"Load balancers can operate at different layers of the OSI model:

**Layer 4 (Transport Layer - TCP/UDP):**
- Routes based on: IP address and port
- Doesn't understand application protocols
- Pros:
  - Very fast and low latency
  - Protocol agnostic (works with any TCP/UDP traffic)
  - Lower resource consumption
  - Can handle more connections
- Cons:
  - No application-level intelligence
  - Can't route based on URL, headers, cookies
  - No SSL termination (must pass through)
- Use cases: Database connections, game servers, maximum performance needed
- Examples: AWS NLB, HAProxy in TCP mode

**Layer 7 (Application Layer - HTTP/HTTPS):**
- Routes based on: URL path, headers, cookies, content
- Understands HTTP/HTTPS
- Pros:
  - Smart routing (e.g., /api → API servers, /images → image servers)
  - SSL termination
  - Content caching
  - Header manipulation
  - Better for microservices
- Cons:
  - Slower than L4 (must parse HTTP)
  - Higher resource consumption
  - Protocol-specific
- Use cases: Web applications, microservices, content-based routing
- Examples: AWS ALB, nginx, HAProxy in HTTP mode, our load balancer

**When to use which:**
- L4: When you need maximum performance, simple routing, or non-HTTP protocols
- L7: When you need intelligent routing, SSL termination, or HTTP-specific features"

---

### Q4: What are hop-by-hop headers and why shouldn't we forward them?

**Answer:**
"HTTP headers are classified into two categories:

**Hop-by-hop headers:**
- Apply only to a single connection hop
- Should NOT be forwarded between connections
- Examples: Connection, Keep-Alive, Transfer-Encoding, Upgrade
- Why not forward: They control the specific connection between two systems. If forwarded, could cause issues like:
  - Closing the wrong connection
  - Incorrect connection pooling
  - Protocol violations

**End-to-end headers:**
- Apply to the entire request/response chain
- Should be forwarded
- Examples: Content-Type, Authorization, Cookie, User-Agent

In our load balancer, we filter out hop-by-hop headers and add X-Forwarded-* headers for traceability."

---

### Q5: What are X-Forwarded-* headers and why do we need them?

**Answer:**
"When a load balancer forwards requests, backend servers only see the LB's IP address, not the original client's. X-Forwarded headers preserve the original request information:

**X-Forwarded-For:**
- Contains original client IP address
- Can be a chain if multiple proxies: `client, proxy1, proxy2`
- Used for: Logging, geolocation, security, rate limiting

**X-Forwarded-Proto:**
- Original protocol (http or https)
- Important because LB might terminate SSL, so backend receives HTTP but needs to know client used HTTPS
- Used for: Generating correct redirect URLs, security policies

**X-Forwarded-Host:**
- Original Host header from client
- Used for: Virtual hosting, generating correct URLs

**Example:**
```
Client (1.2.3.4) → [HTTPS] → LB (10.0.0.1) → [HTTP] → Backend (10.0.0.2)

Backend receives:
X-Forwarded-For: 1.2.3.4
X-Forwarded-Proto: https
X-Forwarded-Host: example.com
```

Without these headers, backend would think all requests came from 10.0.0.1 via HTTP!"

---

## ⚖️ Phase 2: Load Balancing Algorithms

### Q6: Explain different load balancing algorithms and their trade-offs.

**Answer:**
"**1. Round-Robin:**
- How: Cycle through backends in order (1, 2, 3, 1, 2, 3...)
- Pros: Simple, fair distribution, stateless
- Cons: Doesn't consider server load, capacity, or response time
- Best for: Homogeneous servers with similar capacity
- Time complexity: O(1)

**2. Weighted Round-Robin:**
- How: Assign weights, servers with higher weight get more requests
- Example: weight 3:2:1 → distribute as 3:2:1 ratio
- Pros: Can handle different server capacities
- Cons: Still doesn't adapt to actual load
- Best for: Servers with different capacities
- Time complexity: O(1)

**3. Least Connections:**
- How: Send to server with fewest active connections
- Pros: Adapts to actual server load, good for long-lived connections
- Cons: Requires tracking connections, O(n) selection time
- Best for: HTTP/2, WebSockets, long-polling, variable request durations
- Time complexity: O(n)

**4. Weighted Least Connections:**
- Combines least connections with weights
- Calculation: connections / weight
- Best for: Different capacity servers with long-lived connections

**5. IP Hash (Source IP):**
- How: Hash client IP to select server
- Pros: Same client always goes to same server (session affinity)
- Cons: Uneven distribution if clients clustered, adding/removing servers disrupts sessions
- Best for: Stateful applications, caching
- Time complexity: O(1)

**6. Random:**
- How: Randomly select a server
- Pros: Stateless, simple, surprisingly good distribution over time
- Cons: Can be uneven in short term
- Best for: Distributed load balancers (no coordination needed)
- Time complexity: O(1)

**7. Least Response Time:**
- How: Send to server with lowest average response time
- Pros: Adapts to actual server performance
- Cons: Requires latency tracking, can cascade if server slow
- Best for: Servers with varying performance

**Selection Guide:**
- Homogeneous servers, simple: **Round-Robin**
- Different capacities: **Weighted Round-Robin**
- Long connections: **Least Connections**
- Stateful apps: **IP Hash** or **Consistent Hash**
- Unknown workload: **Least Connections** (safest)"

---

### Q7: How does consistent hashing work and why use it?

**Answer:**
"**Consistent Hashing** is an algorithm for distributing requests that minimizes remapping when servers are added or removed.

**How it works:**
1. Hash servers onto a ring (0 to 2^32-1)
2. Hash each request key (e.g., user ID) onto same ring
3. Assign request to next server clockwise

**Example:**
```
Ring:  0 ─── S1 ─── S2 ─── S3 ─── 0
       
Hash(user123) = 1000  → goes to S1
Hash(user456) = 5000  → goes to S2
```

**Virtual Nodes:**
- Each physical server has multiple virtual nodes on ring
- Improves distribution, reduces impact of server changes
- Example: 150 virtual nodes per physical server

**Benefits:**
- Adding/removing servers only affects adjacent keys (1/N)
- Traditional hash: adding server remaps ~N/(N+1) keys
- Consistent hash: adding server remaps ~1/N keys

**Drawbacks:**
- More complex than simple algorithms
- Requires good hash function
- Can have hotspots with small number of servers

**Use cases:**
- Distributed caches (Memcached, Redis)
- Session persistence across server changes
- Distributed databases
- CDN routing

**Interview Tip:** Draw the ring diagram to visualize!"

---

## 🏥 Phase 3: Health Checks

### Q8: How do you detect when a backend server has failed?

**Answer:**
"There are two main approaches to detect failed servers:

**1. Active Health Checks:**
- Periodically send health check requests to backends
- Example: HTTP GET /health every 10 seconds
- Mark unhealthy if check fails N times consecutively
- Types:
  - HTTP: Check specific endpoint returns 200
  - TCP: Try to establish connection
  - Custom: Application-specific logic

**Configuration example:**
```
Interval: 10 seconds
Timeout: 2 seconds
Unhealthy threshold: 3 consecutive failures
Healthy threshold: 2 consecutive successes
```

**2. Passive Health Checks:**
- Monitor actual request/response behavior
- Mark unhealthy if error rate exceeds threshold
- Example: If 3 consecutive requests fail, mark unhealthy
- Faster detection (no waiting for health check interval)

**Best Practice: Use Both**
- Active: Scheduled monitoring
- Passive: Quick failure detection

**Our implementation (Phase 3):**
- Active health checks every 10 seconds
- Passive monitoring of request failures
- Automatic recovery when server healthy again

**Advanced:**
- Circuit breaker pattern (Phase 7)
- Gradual health score (not binary healthy/unhealthy)
- Different health levels (serving, draining, down)"

---

### Q9: What happens when all backend servers fail?

**Answer:**
"This is a critical scenario. Proper handling:

**1. Immediate Response:**
- Return 503 Service Unavailable to clients
- Don't retry indefinitely (wastes resources)
- Log critical alerts

**2. Recovery Strategy:**
- Continue health checks to detect recovery
- Implement exponential backoff for health checks
- Automatically bring servers back when healthy

**3. Fallback Options:**
- Serve static error page
- Return cached content (if applicable)
- Fail over to backup data center
- Queue requests for later processing (if async acceptable)

**4. Monitoring & Alerts:**
- Trigger immediate alerts (PagerDuty, etc.)
- Log to monitoring systems
- Update status page

**5. Prevention:**
- Multi-region deployment
- Avoid cascading failures with circuit breakers
- Have enough capacity (N+2 redundancy)

**Circuit Breaker (Phase 7):**
- Stops sending requests to failed backends
- Prevents resource exhaustion
- Periodically retries to detect recovery

**Interview Tip:** Discuss that load balancer itself can be a single point of failure, leading to discussion of multiple LBs with DNS/anycast."

---

## 🔌 Phase 5: Connection Management

### Q10: What is connection pooling and why is it important?

**Answer:**
"**Connection Pooling** is reusing established TCP connections instead of creating new ones for each request.

**Without pooling (naive approach):**
```
Request 1: Connect → Request → Response → Close
Request 2: Connect → Request → Response → Close
Request 3: Connect → Request → Response → Close
```

**With pooling:**
```
Request 1: Connect → Request → Response → Keep-Alive
Request 2: [Reuse] → Request → Response → Keep-Alive
Request 3: [Reuse] → Request → Response → Keep-Alive
```

**Why it matters:**
1. **TCP Handshake Overhead:**
   - 3-way handshake (SYN, SYN-ACK, ACK) adds latency
   - ~1-2ms for local, ~100ms+ for long distance
   - Pooling avoids this for subsequent requests

2. **Operating System Resources:**
   - Creating connections uses file descriptors
   - TIME_WAIT state ties up ports
   - Pooling reduces resource consumption

3. **Performance:**
   - Can improve throughput by 2-10x
   - Lower latency for subsequent requests

**Configuration:**
```java
Max connections per backend: 100
Max total connections: 500
Connection timeout: 5 seconds
Idle timeout: 60 seconds
```

**Trade-offs:**
- More memory (keeping connections open)
- Idle connections waste resources
- Complexity in handling connection lifecycle

**HTTP/1.1 vs HTTP/2:**
- HTTP/1.1: One request at a time per connection (needs pooling)
- HTTP/2: Multiplexing - multiple requests on one connection (less need for many connections)

**Our implementation (Phase 5):**
- Apache HttpClient handles pooling automatically
- We'll configure pool sizes for optimization"

---

### Q11: Explain timeouts in a load balancer.

**Answer:**
"Timeouts are critical to prevent hanging requests and resource exhaustion. Key timeout types:

**1. Connection Timeout:**
- How long to wait to establish connection to backend
- Example: 5 seconds
- Prevents: Hanging on unreachable backends
- Too short: Fail on slow networks
- Too long: Slow failure detection

**2. Socket/Read Timeout:**
- How long to wait for response after connection established
- Example: 30 seconds
- Prevents: Hanging on slow/stuck backends
- Depends on: Expected request processing time

**3. Idle Timeout (Keep-Alive):**
- How long to keep idle connection in pool
- Example: 60 seconds
- Prevents: Wasting resources on unused connections
- Too short: Lose pooling benefits
- Too long: Resource waste

**4. Request Timeout (Total):**
- Maximum time for entire request/response cycle
- Example: 60 seconds
- Prevents: Runaway requests

**Cascading Timeouts:**
```
Client timeout: 60s
Load Balancer timeout: 55s
Backend timeout: 50s
Backend's dependencies timeout: 45s
```
Each layer should timeout before the previous layer.

**Our configuration:**
```java
connectionTimeout: 5000ms   // Connect to backend
socketTimeout: 30000ms      // Read response
idleTimeout: 60000ms        // Keep-alive
```

**Interview Tip:** Discuss how timeouts prevent cascading failures and resource exhaustion."

---

## 🍪 Phase 6: Session Persistence

### Q12: What is session persistence (sticky sessions) and when do you need it?

**Answer:**
"**Session Persistence** (aka sticky sessions) ensures requests from the same client always go to the same backend server.

**Why needed:**
Some applications store session state in memory:
```
User logs in → Session stored in Server 1's memory
Next request → Goes to Server 2 → Session not found → User logged out!
```

**Implementation Methods:**

**1. Cookie-Based:**
- LB sets a cookie identifying the backend
- Example: `SERVERID=backend-1`
- Pros: Simple, works across LB instances
- Cons: Requires client to support cookies

**2. IP Hash:**
- Hash client IP to select server
- Same IP always goes to same server
- Pros: No state in LB, works without cookies
- Cons: Uneven distribution, NAT issues (many users same IP)

**3. Session ID Hash:**
- Hash session ID from application cookie
- Pros: Good distribution, survives IP changes
- Cons: Requires inspecting application cookies

**Trade-offs:**

**Pros:**
- Enables stateful applications
- Can improve cache hit rate (server caches user data)

**Cons:**
- Uneven load distribution
- Server failure loses all its sessions
- Harder to scale (can't easily add/remove servers)
- Complicates deployment (can't drain server easily)

**Better Alternative: Stateless Design**
```
Option 1: External session store (Redis, Memcached)
Option 2: Client-side sessions (JWT tokens)
Option 3: Database-backed sessions
```

**When to use:**
- Legacy applications that can't be refactored
- Cache locality is important
- Temporarily during migration

**Interview Tip:** Always mention that stateless is preferred, sticky sessions are a last resort."

---

## 🛡️ Phase 7: Resilience Patterns

### Q13: Explain the Circuit Breaker pattern.

**Answer:**
"**Circuit Breaker** prevents cascading failures by stopping requests to a failing service, similar to an electrical circuit breaker.

**States:**

**1. Closed (Normal Operation):**
- Requests flow through normally
- Failures are counted
- If failure rate exceeds threshold → Open

**2. Open (Tripped):**
- Immediately reject requests (fail fast)
- Don't waste time/resources on failing backend
- After timeout → Half-Open

**3. Half-Open (Testing):**
- Allow limited requests through
- If successful → Closed
- If still failing → Open

**Visual:**
```
Closed ─[failures > threshold]→ Open ─[timeout]→ Half-Open
   ↑                                                  │
   └─────────[success]────────────────────────────────┘
   
Half-Open ─[failure]→ Open
```

**Example Configuration:**
```java
Failure threshold: 50% error rate over 10 requests
Open timeout: 30 seconds
Half-open requests: 3
```

**Benefits:**
- Prevents wasting resources on failing backends
- Faster failure response (fail immediately vs waiting for timeout)
- Gives failing service time to recover
- Prevents cascading failures

**Example Scenario:**
```
Database overloaded → slow responses → timeouts → more retries
→ more load on DB → complete failure

With circuit breaker:
DB slow → circuit opens → stop sending requests → DB recovers
```

**Related Patterns:**
- **Retry with exponential backoff:** Try again with increasing delays
- **Timeout:** Don't wait forever
- **Bulkhead:** Isolate failures (separate thread pools)

**Interview Tip:** Use the electrical circuit breaker analogy - it trips to prevent damage."

---

### Q14: How would you implement rate limiting in a load balancer?

**Answer:**
"**Rate Limiting** controls the rate of requests to prevent abuse and ensure fair resource usage.

**Algorithms:**

**1. Token Bucket:**
- Bucket holds tokens, added at fixed rate
- Each request consumes a token
- If no tokens, request rejected
- Allows bursts up to bucket size

```java
capacity: 100 tokens
refill rate: 10 tokens/second
```

**2. Leaky Bucket:**
- Requests enter bucket, processed at fixed rate
- If bucket full, requests dropped
- Smooths traffic, no bursts

**3. Fixed Window:**
- Count requests per time window
- Example: 1000 requests per minute
- Simple but allows bursts at window boundaries

**4. Sliding Window:**
- Weighted count from current + previous window
- Smooths the fixed window problem

**Implementation Levels:**

**1. Per-Client (IP address):**
```
Limit: 100 requests/minute per IP
Use case: Prevent abuse
```

**2. Per-User (API key):**
```
Limit: 1000 requests/hour per API key
Use case: Fair usage, billing tiers
```

**3. Global:**
```
Limit: 10,000 requests/second total
Use case: Protect backend capacity
```

**Where to store state:**
- **In-memory:** Fast but doesn't work with multiple LBs
- **Redis:** Shared state, supports distributed LBs
- **Database:** Slower but persistent

**Response:**
- Status code: 429 Too Many Requests
- Headers:
  ```
  X-RateLimit-Limit: 1000
  X-RateLimit-Remaining: 50
  X-RateLimit-Reset: 1634567890
  Retry-After: 60
  ```

**Our implementation (Phase 7):**
- Token bucket algorithm
- Per-IP and global limits
- Redis for distributed state
- Proper 429 responses

**Interview Tip:** Discuss that rate limiting can be at multiple layers: CDN, LB, API gateway, application."

---

## 📊 Phase 8: Observability

### Q15: What metrics should a load balancer track?

**Answer:**
"**Key Metrics (RED Method):**

**1. Rate (Requests/second):**
- Total requests/sec
- Per backend requests/sec
- Per endpoint requests/sec
- Trends: Sudden spikes? Drops?

**2. Errors (Error rate):**
- HTTP 5xx errors (backend issues)
- HTTP 4xx errors (client issues)
- Connection failures
- Timeouts
- Error rate percentage
- Target: < 0.1% error rate

**3. Duration (Latency):**
- P50 (median): 50% of requests faster than this
- P95: 95% of requests faster than this
- P99: 99% of requests faster than this
- P99.9: Critical for SLA
- Max latency
- Per backend latency

**Example:**
```
P50: 50ms   - typical request
P95: 200ms  - most requests
P99: 500ms  - slow requests
P99.9: 2s   - outliers
```

**Additional Metrics:**

**Backend Health:**
- Healthy backend count
- Unhealthy backend count
- Health check success rate

**Connections:**
- Active connections per backend
- Connection pool usage
- Connection errors

**Load Distribution:**
- Requests per backend (should be balanced)
- Connection count per backend

**Resource Usage:**
- CPU usage
- Memory usage
- Network bandwidth
- Thread pool utilization

**Dashboards to Create:**

**1. Overview:**
- Requests/sec (line graph)
- Error rate (line graph)
- P95 latency (line graph)
- Healthy backends (gauge)

**2. Backend Health:**
- Requests per backend (bar chart)
- Error rate per backend
- Latency per backend

**3. Errors:**
- Error breakdown by type (pie chart)
- Error rate over time
- Failed backends

**Tools:**
- Metrics: Prometheus, CloudWatch, Datadog
- Visualization: Grafana
- Logging: ELK stack, Splunk
- Tracing: Jaeger, Zipkin

**Interview Tip:** Mention SLIs (Service Level Indicators), SLOs (Objectives), and SLAs (Agreements)."

---

## 🚀 Phase 9: Production Features

### Q16: How would you implement zero-downtime deployment of the load balancer?

**Answer:**
"**Zero-downtime deployment** ensures continuous service during updates.

**Strategies:**

**1. Multiple Load Balancers + DNS:**
```
DNS round-robin across 2+ load balancers
Update one at a time:
1. Remove LB1 from DNS
2. Wait for TTL to expire (connections drain)
3. Update LB1
4. Add LB1 back to DNS
5. Repeat for LB2
```

**2. Blue-Green Deployment:**
```
Blue (old version) - handling traffic
Green (new version) - deployed but idle
Switch traffic: Blue → Green
If issues: Switch back
```

**3. Rolling Update:**
```
Have 3+ LBs
Update them one at a time
Always maintain 2+ healthy LBs
```

**4. Configuration Hot Reload:**
```
Load new configuration without restart
Signal: kill -HUP <pid>
Process:
1. Load new config
2. Start new worker processes
3. Stop accepting new connections on old workers
4. Wait for old connections to finish
5. Shutdown old workers
```

**Graceful Shutdown Process:**
```java
1. Stop accepting new connections
2. Mark as unhealthy (fail health checks)
3. Wait for existing requests to complete (with timeout)
4. Close idle connections
5. Force close remaining after timeout
6. Exit
```

**Our implementation (Phase 9):**
```java
Runtime.getRuntime().addShutdownHook(() -> {
    // Stop accepting connections
    httpServer.stop(10); // 10 second grace period
    
    // Close resources
    httpForwarder.close();
    
    // Log shutdown
    logger.info("Graceful shutdown complete");
});
```

**Health Check Integration:**
```
/health endpoint returns:
- 200 OK: Accepting traffic
- 503 Service Unavailable: Draining, don't send new requests
```

**Interview Tip:** Discuss that the LB itself can be a single point of failure, leading to discussion of multiple LBs, anycast, DNS failover."

---

### Q17: Why and how would you implement SSL/TLS termination at the load balancer?

**Answer:**
"**SSL/TLS Termination** means the load balancer handles HTTPS encryption/decryption, forwarding plain HTTP to backends.

**Why Terminate at Load Balancer:**

**1. Performance:**
- Encryption/decryption is CPU-intensive
- Offload from backend servers
- Specialized hardware (SSL accelerators)
- Connection reuse (client SSL → LB, LB HTTP → backend)

**2. Simplification:**
- Single place to manage certificates
- No need to install certs on every backend
- Easier certificate rotation

**3. Inspection:**
- Can inspect/route based on decrypted content
- WAF (Web Application Firewall)
- Content-based routing

**4. Centralization:**
- One place for security policies
- Consistent TLS versions/ciphers
- Easier compliance auditing

**Architecture:**
```
Client ─[HTTPS]→ Load Balancer ─[HTTP]→ Backend Servers
       (encrypted)               (plain)
```

**Configuration Example:**
```java
SSL certificate: /path/to/cert.pem
SSL private key: /path/to/key.pem
SSL protocols: TLSv1.2, TLSv1.3
Ciphers: Strong ciphers only
HSTS: Enabled (Strict-Transport-Security)
```

**Security Considerations:**

**1. Secure internal network:**
- Backend traffic is unencrypted
- Need secure network (VPC, private subnet)
- Or use mTLS (LB ←→ Backend encrypted)

**2. Compliance:**
- Some regulations require end-to-end encryption
- Solution: Re-encrypt to backends or use passthrough

**3. Certificate Management:**
- Automatic renewal (Let's Encrypt, ACM)
- Monitor expiration
- Rotation process

**Alternatives:**

**SSL Passthrough:**
- LB doesn't decrypt, just forwards TCP
- L4 load balancing only
- Can't inspect/route on content
- Better security (end-to-end encryption)

**End-to-End Encryption:**
- Client → [HTTPS] → LB → [HTTPS] → Backend
- Best security
- More complex certificate management

**Our implementation (Phase 9):**
- Use Java's SSLContext
- Terminate HTTPS, forward HTTP
- Add X-Forwarded-Proto: https header

**Interview Tip:** Discuss trade-offs between performance and security."

---

## ⚡ Phase 10: Performance & Scale

### Q18: What is the C10K problem and how do you solve it?

**Answer:**
"**C10K Problem:** How to handle 10,000+ concurrent connections on a single server.

**Traditional approach (Thread-per-connection):**
```
10,000 connections = 10,000 threads
Each thread: ~1MB stack = 10GB memory
Context switching overhead kills performance
```

**Problem:**
- Limited scalability
- High memory usage
- Context switching overhead
- Works for ~1,000 connections, not 10,000+

**Solutions:**

**1. Non-blocking I/O (NIO):**
- One thread handles many connections
- Event-driven architecture
- Use: epoll (Linux), kqueue (BSD), IOCP (Windows)

```java
// Traditional (blocking)
while (request = socket.read()) {  // Blocks!
    process(request);
}

// NIO (non-blocking)
selector.select();  // Wait for any socket to be ready
for (socket in readySockets) {
    request = socket.read();  // Doesn't block
    process(request);
}
```

**2. Event Loop (Reactor Pattern):**
```
Single thread:
while (true) {
    events = poll();  // epoll_wait()
    for (event in events) {
        if (event.readable) handleRead();
        if (event.writable) handleWrite();
    }
}
```

**3. Async I/O:**
- Initiate operation, get callback when done
- Don't wait/block

**Frameworks that solve C10K:**
- **Java:** Netty, Vert.x
- **Node.js:** Built-in event loop
- **Go:** Goroutines (lightweight threads)
- **Nginx:** Event-driven architecture

**Our evolution:**
- **Phase 1-9:** Thread-per-request (doesn't scale)
- **Phase 10:** Netty with NIO (scales to millions)

**Benchmarks:**
```
Thread-per-connection:   ~10,000 connections
NIO (Netty):            ~1,000,000 connections
```

**Interview Tip:** Modern problem is C10M (10 million connections)!"

---

### Q19: How many requests can a load balancer handle?

**Answer:**
"This is a complex question with many factors:

**Software Load Balancer (Our Implementation):**

**Phase 1-9 (Blocking I/O):**
- Thread pool: 16 threads (2 × 8 cores)
- Each request: ~50ms average
- Throughput: 16 × (1000ms / 50ms) = ~300 requests/sec
- Limited by thread pool size

**Phase 10 (NIO with Netty):**
- Event-driven, minimal threads
- Limited by: CPU, network bandwidth, backend capacity
- Throughput: ~100,000+ requests/sec

**Real-World Examples:**

**nginx:**
- 100,000 - 1,000,000 requests/sec
- Depends on: request size, SSL, compression

**HAProxy:**
- Similar to nginx
- Can saturate 10 Gbps network

**AWS ALB:**
- Automatically scales
- No published limit (scales to millions)

**Bottlenecks:**

**1. CPU:**
- SSL/TLS encryption
- L7 parsing (HTTP headers)
- Routing logic

**2. Network:**
- 1 Gbps NIC = ~125 MB/s
- If avg request+response = 10KB
- Max: ~12,500 requests/sec

**3. Memory:**
- Connection state
- Buffers
- Affects max concurrent connections

**4. Backend Capacity:**
- LB can forward 100K req/s
- But if backends can only handle 10K req/s total
- Overall limit: 10K req/s

**Optimization Techniques:**

**1. Use NIO (Netty):**
- Scales to millions of connections

**2. Minimize work:**
- Avoid logging every request
- Use binary protocols
- Avoid parsing unless needed

**3. Kernel tuning:**
```bash
net.core.somaxconn = 65535
net.ipv4.tcp_max_syn_backlog = 65535
fs.file-max = 1000000
```

**4. Hardware:**
- More cores
- Faster network (10 Gbps, 40 Gbps)
- More RAM

**Capacity Planning:**
```
Target: 10,000 req/s
Add 50% buffer: 15,000 req/s
Plus error margin: 20,000 req/s capacity needed

If 1 LB = 100,000 req/s
Need: 1 LB (but use 2+ for redundancy)
```

**Interview Answer:**
'It depends on many factors: implementation (blocking vs NIO), hardware, request size, SSL, and backend capacity. A well-optimized software load balancer with NIO can handle 100,000+ req/s on modern hardware. In practice, the backend capacity is usually the bottleneck, not the load balancer.'"

---

### Q20: Load balancer itself is a single point of failure. How do you solve this?

**Answer:**
"Great observation! The load balancer can indeed be a single point of failure. Solutions:

**1. Multiple Load Balancers + DNS Round Robin:**
```
DNS returns multiple IPs:
lb1.example.com → 1.2.3.4
lb1.example.com → 1.2.3.5

Client tries first, falls back to second if failed
```

**Pros:**
- Simple
- No additional infrastructure

**Cons:**
- DNS caching (TTL issues)
- Client must handle failover

**2. Virtual IP (VIP) + Keepalived (VRRP):**
```
Virtual IP: 1.2.3.100 (floating IP)
LB1 (Master): 1.2.3.4 - holds VIP
LB2 (Backup): 1.2.3.5 - standby

If LB1 fails:
LB2 takes over VIP automatically
```

**Pros:**
- Transparent to clients
- Fast failover (~seconds)
- No DNS caching issues

**Cons:**
- Active-passive (waste of resources)
- Single data center

**3. Anycast:**
```
Same IP announced from multiple locations
Network routes to nearest healthy location
```

**How it works:**
- Multiple LBs have same IP: 1.2.3.100
- BGP routing directs to nearest
- If one fails, traffic routes to others

**Pros:**
- Active-active (all LBs used)
- Geographic distribution
- DDoS mitigation

**Cons:**
- Complex setup
- Requires BGP control

**4. Cloud Load Balancers:**
```
AWS ELB/ALB, GCP Load Balancer
Highly available by design
Multiple availability zones
Automatic scaling
```

**Pros:**
- Managed service
- Built-in HA
- Automatic scaling

**Cons:**
- Vendor lock-in
- Cost
- Less control

**5. Multi-layer Architecture:**
```
Layer 1: DNS (Route53, Cloudflare)
Layer 2: Global LB (Cloudflare, Akamai)
Layer 3: Regional LBs (AWS ALB)
Layer 4: Our application LBs

Redundancy at each layer
```

**Complete Solution:**
```
         DNS (multiple providers)
              ↓
         Anycast IP
         /          \
    Region 1     Region 2
    /     \       /     \
  LB1    LB2    LB3    LB4
   |      |      |      |
Backends in each region
```

**Our recommendation:**
- Start: 2 LBs + Keepalived (VIP)
- Scale: Anycast across regions
- Ultimate: Cloud LB (AWS ALB) + multiple regions

**Interview Tip:** This leads naturally to discussing multi-region architectures, disaster recovery, and CAP theorem."

---

## 🎯 System Design Questions

### Q21: Design a system like AWS Elastic Load Balancer (ELB).

**Answer:**
"I'll design this step by step, starting simple and adding complexity.

**Requirements Clarification:**
- Scale: Millions of requests/sec
- Availability: 99.99% SLA
- Global: Multiple regions
- Features: Auto-scaling, health checks, SSL termination, metrics

**High-Level Design:**

**1. DNS Layer:**
```
example.com → [Route53]
├─ Region 1: elb-us-east.amazonaws.com
├─ Region 2: elb-eu-west.amazonaws.com
└─ Region 3: elb-ap-south.amazonaws.com
```

**2. Load Balancer Layer:**
```
Each region has:
├─ Multiple Availability Zones
│  ├─ AZ-1: LB nodes 1, 2, 3
│  ├─ AZ-2: LB nodes 4, 5, 6
│  └─ AZ-3: LB nodes 7, 8, 9
```

**3. Components:**

**A. Control Plane:**
- API for creating/configuring LBs
- Health check coordination
- Auto-scaling decisions
- Metrics aggregation
- Certificate management

**B. Data Plane:**
- Actual request forwarding (separate from control)
- High performance, low latency
- Minimal dependencies

**Architecture:**
```
           ┌─────────────────┐
           │   Route53 DNS   │
           └────────┬────────┘
                    │
         ┌──────────┴──────────┐
         │                     │
    ┌────▼────┐          ┌────▼────┐
    │ Region 1│          │ Region 2│
    └────┬────┘          └────┬────┘
         │                     │
    ┌────▼─────────┐    ┌─────▼──────┐
    │              │    │            │
┌───▼───┐      ┌───▼───┐┌───▼───┐
│ AZ-1  │      │ AZ-2  ││ AZ-1  │
│  LB   │      │  LB   ││  LB   │
└───┬───┘      └───┬───┘└───┬───┘
    │              │        │
    ▼              ▼        ▼
[Backend Instances]
```

**4. Key Features:**

**Auto-scaling:**
```
Monitor: Requests/sec per LB node
Threshold: > 80% capacity
Action: Add more LB nodes
Time: ~30 seconds to scale up
```

**Health Checks:**
```
Active: HTTP GET /health every 30s
Passive: Monitor actual traffic
Unhealthy threshold: 2 failures
Healthy threshold: 3 successes
```

**SSL Termination:**
```
Certificates: Stored in AWS Certificate Manager
Encryption: TLS 1.2, TLS 1.3
Ciphers: Strong only
HSTS: Enabled
```

**5. Data Model:**

**Load Balancer:**
```json
{
  "id": "lb-12345",
  "name": "my-load-balancer",
  "scheme": "internet-facing",
  "type": "application",
  "subnets": ["subnet-1", "subnet-2"],
  "securityGroups": ["sg-1"],
  "targets": [{
    "id": "i-instance1",
    "port": 80,
    "healthStatus": "healthy"
  }]
}
```

**6. Algorithms:**
- L7 (ALB): Round-robin within AZ, least outstanding requests
- L4 (NLB): Flow hash (5-tuple)
- Cross-zone load balancing: Optional

**7. Resilience:**
- Circuit breakers
- Connection draining
- Slow start (gradually increase load to new instances)
- Deregistration delay

**8. Observability:**
```
Metrics:
- RequestCount
- TargetResponseTime
- HealthyHostCount
- HTTP 4xx, 5xx counts
- ProcessedBytes

Logs:
- Access logs to S3
- Request/response details
- Timestamps, latencies

Tracing:
- X-Amzn-Trace-Id header
- Integration with X-Ray
```

**9. Scaling Numbers:**

**Single LB node:**
- ~50,000 requests/sec
- ~1,000,000 concurrent connections

**Auto-scaling:**
- Start with 2 nodes per AZ
- Scale to 100s based on load

**Regional capacity:**
- Millions of requests/sec
- Automatic, transparent

**10. Cost Optimization:**
- Share infrastructure across customers (multi-tenant)
- Efficient resource packing
- Auto-scale down during low traffic

**11. Security:**
- VPC integration
- Security groups
- WAF integration
- DDoS protection (AWS Shield)
- SSL/TLS policies

**Interview Tips:**
- Start with requirements
- Draw diagrams
- Discuss trade-offs
- Mention specific technologies
- Talk about scaling, HA, monitoring
- Compare with real AWS ELB"

---

## 💡 General Tips for Interviews

### How to Answer System Design Questions

1. **Clarify Requirements:**
   - Functional requirements (what it does)
   - Non-functional requirements (scale, latency, availability)
   - Constraints (budget, time, resources)

2. **Start Simple:**
   - Single server → Multiple servers → Add LB
   - Don't jump to complex solution immediately

3. **Draw Diagrams:**
   - Visual > words
   - Show data flow
   - Label components

4. **Discuss Trade-offs:**
   - No perfect solution
   - Everything is a trade-off
   - "It depends on..."

5. **Numbers:**
   - Back-of-the-envelope calculations
   - Estimate QPS, storage, bandwidth
   - Show you can think about scale

6. **Specific Technologies:**
   - Mention real systems: nginx, HAProxy, AWS ELB
   - Show you've used them
   - But also show you understand concepts

7. **Iterate:**
   - V1: Basic solution
   - V2: Handle scale
   - V3: Handle failures
   - V4: Add features

### Common Mistakes to Avoid

1. ❌ Jumping to solution without understanding requirements
2. ❌ Not discussing trade-offs
3. ❌ Ignoring failure scenarios
4. ❌ Not considering scale
5. ❌ Being too vague (use specific numbers)
6. ❌ Not asking questions
7. ❌ Overcomplicating (start simple!)

### What Interviewers Look For

1. ✅ Understanding of fundamentals
2. ✅ Ability to think about scale
3. ✅ Trade-off analysis
4. ✅ Communication skills
5. ✅ Practical experience
6. ✅ Problem-solving approach
7. ✅ Asking clarifying questions

---

## 📚 Further Study

### Books
- "Designing Data-Intensive Applications" - Martin Kleppmann
- "System Design Interview" - Alex Xu
- "Site Reliability Engineering" - Google

### Online Resources
- [System Design Primer](https://github.com/donnemartin/system-design-primer)
- [AWS Well-Architected Framework](https://aws.amazon.com/architecture/well-architected/)
- [High Scalability Blog](http://highscalability.com/)

### Practice
- [LeetCode System Design](https://leetcode.com/discuss/interview-question/system-design)
- [Pramp - System Design Practice](https://www.pramp.com/)

---

**Good luck with your interviews! 🚀**

Remember: This load balancer project gives you practical experience to back up your theoretical knowledge. You've actually built this - that's powerful in interviews!

