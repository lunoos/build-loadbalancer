# Getting Started with Load Balancer Project

## 📋 Prerequisites

### 1. Install Java 17 or Higher

**Check if Java is installed:**
```bash
java -version
```

If not installed, download from:
- [Oracle JDK](https://www.oracle.com/java/technologies/downloads/)
- [OpenJDK](https://adoptium.net/)

### 2. Install Maven

**Check if Maven is installed:**
```bash
mvn -version
```

**Windows Installation:**
1. Download Maven from [https://maven.apache.org/download.cgi](https://maven.apache.org/download.cgi)
2. Extract to `C:\Program Files\Apache\maven`
3. Add to PATH:
   - Open "Environment Variables" in Windows
   - Add `C:\Program Files\Apache\maven\bin` to PATH
   - Restart PowerShell/CMD

**Or use Chocolatey:**
```bash
choco install maven
```

**Verify installation:**
```bash
mvn -version
```

You should see output like:
```
Apache Maven 3.9.x
Java version: 17.x.x
```

## 🚀 Quick Start

### Step 1: Build the Project

Open PowerShell in the project directory:

```powershell
mvn clean package
```

This will:
- Download dependencies
- Compile the code
- Run unit tests
- Create JAR file in `target/` directory

### Step 2: Start Backend Servers

Open **3 separate PowerShell windows** and run:

**PowerShell 1:**
```powershell
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9090
```

**PowerShell 2:**
```powershell
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9091
```

**PowerShell 3:**
```powershell
java -cp target/loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer 9092
```

You should see each backend server start with a message like:
```
╔════════════════════════════════════════════╗
║   Backend Server Started on Port 9090    ║
║   Ready to receive requests! 🎯           ║
╚════════════════════════════════════════════╝
```

### Step 3: Start Load Balancer

**PowerShell 4:**
```powershell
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

**PowerShell 5:**

#### Test Health Check
```powershell
curl http://localhost:8080/health
```

Expected: `OK: 3/3 backends healthy`

#### Test Single Request
```powershell
curl http://localhost:8080/api/test
```

#### Test Round-Robin (10 requests)
```powershell
1..10 | ForEach-Object { 
    $response = curl.exe -s http://localhost:8080/api/test
    $response | Select-String "Server Port"
}
```

You should see ports cycling: 9090, 9091, 9092, 9090, 9091, 9092...

#### View Statistics
```powershell
curl http://localhost:8080/stats
```

## 🎯 Success Criteria

You've successfully set up the load balancer if:
- ✅ All 3 backend servers are running
- ✅ Load balancer starts without errors
- ✅ Health check returns "OK: 3/3 backends healthy"
- ✅ Requests are distributed evenly across backends
- ✅ Stats show request counts for each backend

## 🧪 Run Unit Tests

```powershell
mvn test
```

This will run all unit tests and show results.

## 🔧 Troubleshooting

### Error: "mvn command not found"
**Solution:** Maven is not installed or not in PATH. See Prerequisites section above.

### Error: "Address already in use"
**Solution:** Port is already in use.

Find and kill the process:
```powershell
# Find process using port 8080
netstat -ano | findstr :8080

# Kill process (replace PID with actual process ID)
taskkill /PID <PID> /F
```

Or change the port in `src/main/resources/config.json`

### Error: "No healthy backends available"
**Solution:** Backend servers aren't running. Make sure you started all 3 backend servers (step 2).

### Error: "Connection refused"
**Solution:** Check that:
1. Backend servers are running
2. Ports match configuration (9090, 9091, 9092)
3. No firewall blocking connections

### Build Errors
**Solution:**
```powershell
# Clean and rebuild
mvn clean install

# Skip tests if they're failing
mvn clean package -DskipTests
```

## 📁 Project Structure

```
loadBalancer/
├── pom.xml                          # Maven configuration
├── README.md                        # Project overview
├── LEARNING_PATH.md                 # Complete learning roadmap
├── GETTING_STARTED.md              # This file
├── DEMO.md                          # Demo guide
├── PHASE1_GUIDE.md                  # Phase 1 deep dive
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/learningsystemdesign/loadbalancer/
│   │   │       ├── LoadBalancerMain.java
│   │   │       ├── backend/
│   │   │       ├── config/
│   │   │       ├── proxy/
│   │   │       ├── server/
│   │   │       └── test/
│   │   └── resources/
│   │       ├── config.json          # Load balancer configuration
│   │       └── logback.xml          # Logging configuration
│   └── test/
│       └── java/                    # Unit tests
├── start-backend.bat                # Helper script (Windows)
├── start-loadbalancer.bat          # Helper script (Windows)
└── test-loadbalancer.bat           # Test script (Windows)
```

## 🎓 What to Study

### Phase 1 (Current)
You've built a **reverse proxy with load balancing**!

Study these concepts:
1. **Reverse Proxy** - [PHASE1_GUIDE.md](PHASE1_GUIDE.md)
2. **L4 vs L7 Load Balancing**
3. **Round-Robin Algorithm**
4. **HTTP Request/Response Forwarding**
5. **Thread Pools**

### Practice
- Run the demo scenarios in [DEMO.md](DEMO.md)
- Explain the architecture to someone (or yourself)
- Draw diagrams from memory
- Answer the interview questions in [PHASE1_GUIDE.md](PHASE1_GUIDE.md)

## 🔜 Next Steps

Once comfortable with Phase 1:
1. Review [LEARNING_PATH.md](LEARNING_PATH.md) for the full roadmap
2. Study Phase 2 materials (Advanced Algorithms)
3. Implement Phase 3 (Health Checks)
4. Continue through all 10 phases

## 📚 Additional Resources

### Documentation
- [Maven Getting Started Guide](https://maven.apache.org/guides/getting-started/)
- [Java HTTP Server](https://docs.oracle.com/en/java/javase/17/docs/api/jdk.httpserver/com/sun/net/httpserver/package-summary.html)
- [Apache HttpClient](https://hc.apache.org/httpcomponents-client-5.2.x/)

### Load Balancer Concepts
- [nginx Documentation](https://nginx.org/en/docs/)
- [HAProxy Documentation](http://www.haproxy.org/)
- [AWS Elastic Load Balancing](https://aws.amazon.com/elasticloadbalancing/)

### System Design
- [System Design Primer](https://github.com/donnemartin/system-design-primer)
- [Designing Data-Intensive Applications](https://www.oreilly.com/library/view/designing-data-intensive-applications/9781491903063/)

## 💡 Tips for Learning

1. **Hands-on First:** Run the code, break things, fix them
2. **Read the Code:** Every class has detailed comments explaining concepts
3. **Draw Diagrams:** Visualize the request flow
4. **Practice Explaining:** Teach concepts to someone else
5. **Ask "Why?":** Understand trade-offs, not just "how"

## 🆘 Getting Help

If you encounter issues:
1. Check the Troubleshooting section above
2. Review the relevant guide (PHASE1_GUIDE.md, DEMO.md)
3. Check the code comments - they explain everything
4. Try the unit tests - they show how components work

## 🎉 You're Ready!

If you've completed the Quick Start successfully, you're ready to dive deep into load balancer concepts!

Start with:
1. [DEMO.md](DEMO.md) - Run all demo scenarios
2. [PHASE1_GUIDE.md](PHASE1_GUIDE.md) - Understand the concepts
3. Practice explaining to someone

Happy learning! 🚀

