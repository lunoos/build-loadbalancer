# Production Load Balancer - From Scratch

A comprehensive, production-grade load balancer built incrementally to master system design concepts.

## 🎯 Current Status: Phase 5 Complete! 🎉

### What We've Built
- ✅ **Phase 1:** Basic Reverse Proxy with single backend forwarding
- ✅ **Phase 2:** Multi-backend load balancing with Round-Robin, Least Connections, and Random algorithms
- ✅ **Phase 3:** Active & Passive Health Checks - Automatic failure detection and recovery
- ✅ **Phase 4:** Advanced Algorithms - ALL COMPLETE!
  - ✅ Weighted Round-Robin (capacity-based distribution)
  - ✅ IP Hash (session affinity/sticky sessions)
  - ✅ Consistent Hashing (minimal redistribution on backend changes)
- ✅ **Phase 5:** Connection Management - COMPLETE!
  - ✅ Connection Pooling (reuse HTTP connections)
  - ✅ Keep-Alive Strategy (persistent connections)
  - ✅ Advanced Timeout Configuration (connection, socket, request)
  - ✅ Connection Pool Monitoring
- 🚧 **Next:** Phase 6 - Session Persistence (Sticky sessions, consistent hashing improvements)

### Key Concepts (Phase 1)
- **Reverse Proxy**: Sits between clients and servers, forwarding requests
- **Request/Response Forwarding**: Copying headers, body, and status codes
- **Basic HTTP Server**: Handling incoming connections

## 🏗️ Architecture

```
Client → Load Balancer (Port 8080) → Backend Server (Port 9090)
```

## 🚀 Quick Start

### Prerequisites
- Java 17 or higher
- Maven 3.6+

### Build
```bash
mvn clean package
```

### Run the Load Balancer
```bash
java -jar target/loadbalancer-1.0-SNAPSHOT.jar
```

Or run directly:
```bash
mvn exec:java -Dexec.mainClass="com.learningsystemdesign.loadbalancer.LoadBalancerMain"
```

### Test with a Backend Server
We've included a simple test backend server:
```bash
# Terminal 1: Start backend server
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9090

# Terminal 2: Start load balancer
java -jar target/loadbalancer-1.0-SNAPSHOT.jar

# Terminal 3: Test it
curl http://localhost:8080/api/test
```

## 📖 What You'll Learn

### Phase 1: Basic Reverse Proxy ✅
- HTTP protocol fundamentals
- Request/Response handling
- Basic networking concepts
- Reverse proxy vs Forward proxy

### Interview Questions (Phase 1)
1. **Q: What's the difference between a reverse proxy and forward proxy?**
   - **A:** Forward proxy sits on client side (e.g., corporate proxy), reverse proxy sits on server side (hiding backend servers)

2. **Q: What are the benefits of a reverse proxy?**
   - **A:** Security (hide backend), SSL termination, caching, compression, load balancing

3. **Q: What's the difference between L4 and L7 load balancing?**
   - **A:** L4 (Transport) uses IP/Port, faster but less intelligent. L7 (Application) uses HTTP headers/content, slower but more flexible

## 📁 Project Structure
```
src/
├── main/
│   ├── java/
│   │   └── com/learningsystemdesign/loadbalancer/
│   │       ├── LoadBalancerMain.java              # Entry point
│   │       ├── server/
│   │       │   ├── LoadBalancerServer.java        # Main server
│   │       │   └── RequestHandler.java            # Handles requests
│   │       ├── backend/
│   │       │   ├── Backend.java                   # Backend representation
│   │       │   └── BackendManager.java            # Manages backends
│   │       ├── proxy/
│   │       │   └── HttpForwarder.java             # Forwards HTTP requests
│   │       ├── config/
│   │       │   └── LoadBalancerConfig.java        # Configuration
│   │       └── test/
│   │           └── SimpleBackendServer.java       # Test backend
│   └── resources/
│       ├── logback.xml                            # Logging config
│       └── config.json                            # LB configuration
└── test/
    └── java/                                       # Unit tests
```

## 🎓 Learning Notes

### How It Works (Phase 1)
1. Client sends HTTP request to Load Balancer (port 8080)
2. Load Balancer receives request
3. Load Balancer forwards request to Backend Server
4. Backend processes request and sends response
5. Load Balancer forwards response back to client

### Key Components
- **LoadBalancerServer**: Main HTTP server listening on port 8080
- **RequestHandler**: Processes each incoming request
- **HttpForwarder**: Forwards requests to backend using Apache HttpClient
- **Backend**: Represents a backend server (host, port)
- **BackendManager**: Manages list of backend servers

## 🔜 Next Phases
- Phase 2: Round-Robin Load Balancing (multiple backends)
- Phase 3: Health Checks
- Phase 4: Advanced Algorithms
- ... and more!

## 📚 Resources
- [LEARNING_PATH.md](LEARNING_PATH.md) - Complete learning roadmap
- [HTTP Protocol](https://developer.mozilla.org/en-US/docs/Web/HTTP)
- [Reverse Proxy Concepts](https://en.wikipedia.org/wiki/Reverse_proxy)

---
Built with ❤️ for learning system design

