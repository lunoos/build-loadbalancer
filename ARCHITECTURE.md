# Load Balancer Architecture Guide

## 🏗️ High-Level Architecture

```
┌──────────┐
│  Client  │
└────┬─────┘
     │ HTTP Request
     ▼
┌────────────────────────────────┐
│    Load Balancer (Port 8080)   │
│  ┌──────────────────────────┐  │
│  │   RequestHandler         │  │ ← Receives requests
│  └──────────┬───────────────┘  │
│             │                   │
│  ┌──────────▼───────────────┐  │
│  │   BackendManager         │  │ ← Selects backend (algorithm)
│  └──────────┬───────────────┘  │
│             │                   │
│  ┌──────────▼───────────────┐  │
│  │   HttpForwarder          │  │ ← Forwards to backend
│  └──────────────────────────┘  │
└────────────┬───────────────────┘
             │
    ┌────────┼────────┐
    │        │        │
    ▼        ▼        ▼
┌────────┐ ┌────────┐ ┌────────┐
│Backend │ │Backend │ │Backend │
│  9090  │ │  9091  │ │  9092  │
└────────┘ └────────┘ └────────┘
```

## 📦 Component Details

### 1. LoadBalancerMain
**Purpose:** Application entry point  
**Responsibilities:**
- Load configuration
- Initialize server
- Setup shutdown hooks
- Error handling

```java
main() → load config → create server → add shutdown hook → start()
```

### 2. LoadBalancerServer
**Purpose:** HTTP server management  
**Responsibilities:**
- Create HTTP server
- Configure thread pool
- Setup request handler
- Graceful shutdown

**Key Design Decisions:**
- Thread pool size: 2 × CPU cores (I/O bound workload)
- Backlog: 100 queued connections
- Graceful shutdown: 10 second timeout

### 3. RequestHandler
**Purpose:** Request routing  
**Responsibilities:**
- Receive HTTP requests
- Handle special endpoints (/health, /stats)
- Select backend
- Delegate to HttpForwarder
- Error handling

**Flow:**
```
handle(request) 
  → is /health? → send health status
  → is /stats? → send statistics
  → select backend
  → forward to backend
  → handle errors (503, 500)
```

### 4. BackendManager
**Purpose:** Backend pool management  
**Responsibilities:**
- Maintain list of backends
- Implement selection algorithms
- Track backend health
- Add/remove backends dynamically

**Thread Safety:**
- Uses `CopyOnWriteArrayList` (read-heavy, write-rare)
- `AtomicInteger` for round-robin index
- Safe for concurrent access

**Algorithms:**
```java
ROUND_ROBIN       → O(1) - cycle through backends
LEAST_CONNECTIONS → O(n) - find minimum connections
RANDOM            → O(1) - random selection
```

### 5. Backend
**Purpose:** Represent a backend server  
**State:**
- Host, port, weight
- Health status (healthy/unhealthy)
- Active connections count
- Request/error metrics

**Metrics Tracked:**
```java
totalRequests     - Total requests handled
totalErrors       - Total failed requests
activeConnections - Current concurrent requests
errorRate         - errors / requests
```

### 6. HttpForwarder
**Purpose:** HTTP request/response proxying  
**Responsibilities:**
- Forward requests to backends
- Copy headers (filter hop-by-hop)
- Copy request/response bodies
- Add X-Forwarded-* headers
- Handle timeouts and errors

**Key Features:**
- Connection pooling (Apache HttpClient)
- Timeout configuration
- Header filtering
- Error handling (502 Bad Gateway)

### 7. LoadBalancerConfig
**Purpose:** Configuration management  
**Features:**
- JSON-based configuration
- Default values
- Type-safe settings

**Configuration Options:**
```json
{
  "port": 8080,
  "loadBalancingAlgorithm": "ROUND_ROBIN",
  "connectionTimeout": 5000,
  "socketTimeout": 30000,
  "backends": [...]
}
```

## 🔄 Request Flow (Detailed)

```
1. Client sends: GET http://localhost:8080/api/users

2. LoadBalancerServer receives on port 8080
   └─> Assigns to thread from pool

3. RequestHandler.handle(exchange)
   └─> Extracts: method=GET, path=/api/users, clientIp

4. BackendManager.selectBackend()
   └─> Round-robin: returns Backend(localhost:9090)

5. HttpForwarder.forward(exchange, backend)
   ├─> Creates HttpGet("http://localhost:9090/api/users")
   ├─> Copies headers (skips hop-by-hop)
   ├─> Adds: X-Forwarded-For: <clientIp>
   ├─> Executes request via HttpClient
   └─> Receives response from backend

6. Copies response back to client
   ├─> Status: 200 OK
   ├─> Headers: Content-Type, etc.
   └─> Body: user data JSON

7. Client receives response

Metrics updated:
- backend.totalRequests++
- backend.activeConnections++ (during) → --
- Request logged with duration
```

## 🔐 Thread Safety Analysis

### CopyOnWriteArrayList (backends)
- **Why:** Read-heavy (selecting backends), write-rare (adding/removing)
- **Reads:** Lock-free, O(1) access
- **Writes:** Creates new copy, O(n)
- **Trade-off:** Perfect for our use case (frequent reads, rare writes)

### AtomicInteger (round-robin index)
- **Why:** Lock-free counter increment
- **Performance:** Much faster than synchronized
- **Thread-safe:** Uses CAS (Compare-And-Swap)

### AtomicLong (metrics)
- **Why:** Thread-safe counters without locks
- **Use case:** Increment totalRequests, totalErrors

### Thread Pool
- **Size:** 2 × CPU cores
- **Why:** I/O-bound workload (waiting on network)
- **Bounded:** Prevents resource exhaustion
- **Queue:** Handles bursts

## 📊 Data Structures

### Backend List
```
CopyOnWriteArrayList<Backend>
[
  Backend(localhost:9090),
  Backend(localhost:9091),
  Backend(localhost:9092)
]
```

### Round-Robin Index
```
AtomicInteger: 0, 1, 2, 3, 4, 5...
Modulo:        0, 1, 2, 0, 1, 2...
Maps to:       ^  ^  ^  backends
```

### Connection Tracking
```
Backend {
  activeConnections: AtomicInteger(0)
  
  incrementConnections() → 1
  [request processing...]
  decrementConnections() → 0
}
```

## 🎯 Design Patterns Used

### 1. Strategy Pattern
```
BackendManager can use different algorithms:
- RoundRobinStrategy
- LeastConnectionsStrategy
- RandomStrategy

Selected via configuration
```

### 2. Proxy Pattern
```
HttpForwarder is a proxy:
Client → LoadBalancer (Proxy) → Backend Server
```

### 3. Template Method
```
RequestHandler.handle() templates the flow:
- authenticate() [future]
- selectBackend()
- forward()
- logMetrics()
```

### 4. Builder Pattern (future)
```
LoadBalancerConfig built from JSON
Future: Fluent builder API
```

## 🔌 Extension Points

### Current Phase (1-2)
✅ Multiple backends
✅ Load balancing algorithms
✅ Basic metrics
✅ Configuration

### Phase 3: Health Checks
```
HealthChecker (new component)
  ├─> Active checks (periodic)
  ├─> Passive checks (request monitoring)
  └─> Update Backend.healthy status

BackendManager filters unhealthy backends
```

### Phase 4: Advanced Algorithms
```
WeightedRoundRobin
IPHashStrategy
ConsistentHashStrategy
```

### Phase 5: Connection Pooling
```
Enhanced HttpForwarder:
  - PoolingHttpClientConnectionManager
  - Per-backend pools
  - Connection limits
  - Keep-alive tuning
```

### Phase 6: Session Persistence
```
SessionManager (new)
  ├─> Cookie-based stickiness
  ├─> Consistent hashing
  └─> Session store
```

### Phase 7: Resilience
```
CircuitBreaker (new)
RateLimiter (new)
RetryPolicy (new)
```

### Phase 8: Observability
```
MetricsCollector (new)
  ├─> Prometheus metrics
  ├─> Grafana dashboards
  └─> Distributed tracing
```

### Phase 9: Production Features
```
SSLTerminationHandler (new)
ConfigReloader (new)
GracefulShutdown (enhanced)
```

### Phase 10: Performance
```
NettyLoadBalancerServer (replaces current)
  - Non-blocking I/O
  - Event loops
  - 100× throughput
```

## 📈 Scalability Limits

### Current Implementation (Phase 1-2)
```
Threads: 16 (on 8-core machine)
Request duration: 50ms average
Max throughput: 16 × (1000ms / 50ms) = 320 req/s

Concurrent connections: ~10,000
Limited by: Thread pool size

Memory: ~1GB for JVM + connection state
```

### After Phase 10 (NIO)
```
Threads: 8 (event loops)
Request duration: 50ms average (backend limited)
Max throughput: 100,000+ req/s

Concurrent connections: 1,000,000+
Limited by: Network bandwidth, backend capacity

Memory: ~2GB for millions of connections
```

## 🧪 Testing Strategy

### Unit Tests
```
BackendTest            - Backend state
BackendManagerTest     - Algorithm correctness
LoadBalancerConfigTest - Config loading
```

### Integration Tests (future)
```
LoadBalancerIT         - End-to-end flow
HealthCheckIT          - Health monitoring
FailoverIT             - Failure scenarios
```

### Performance Tests (Phase 10)
```
BenchmarkTest          - Throughput, latency
LoadTest               - Under sustained load
StressTest             - Find breaking point
```

## 🎓 Learning Outcomes

By understanding this architecture, you can explain:

1. **Threading Models**
   - Thread-per-request vs Event-driven
   - Thread pool sizing
   - Blocking vs Non-blocking I/O

2. **Load Balancing**
   - Algorithms and trade-offs
   - Stateless vs Stateful
   - Health checks

3. **HTTP Proxying**
   - Request/Response forwarding
   - Header handling
   - Connection management

4. **Distributed Systems**
   - Failure handling
   - Observability
   - Configuration management

5. **Production Readiness**
   - Graceful shutdown
   - Metrics and monitoring
   - Security (SSL termination)

## 🎤 Interview Talking Points

**"Walk me through your load balancer architecture"**

"I built a Layer 7 HTTP load balancer in Java with these key components:

1. **HTTP Server** using Java's built-in HttpServer with a thread pool
2. **Backend Manager** that maintains a pool of backend servers and implements multiple load balancing algorithms
3. **Request Handler** that routes incoming requests based on the configured algorithm
4. **HTTP Forwarder** that proxies requests to backends using Apache HttpClient with connection pooling

I used CopyOnWriteArrayList for the backend pool because it's optimized for read-heavy workloads - we're constantly selecting backends but rarely adding/removing them. For round-robin, I used AtomicInteger for lock-free index increments.

The architecture supports multiple algorithms: round-robin for simple fair distribution, least connections for long-lived connections, and random for stateless operation.

Currently, it's a blocking I/O implementation using thread pools. In Phase 10, I'm planning to migrate to Netty with NIO for 100× better throughput and the ability to handle millions of concurrent connections."

---

This architecture demonstrates understanding of:
- Concurrent programming (thread safety)
- Networking (HTTP, connection pooling)
- Algorithms (load balancing strategies)
- System design (modularity, extensibility)
- Production concerns (observability, graceful shutdown)

Perfect for system design interviews! 🚀

