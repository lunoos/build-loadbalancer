@echo off
REM Start the load balancer

echo Starting load balancer...
java -cp target\loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.LoadBalancerMain

