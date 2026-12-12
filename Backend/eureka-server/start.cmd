@echo off
setlocal
echo Starting Eureka on http://localhost:8761/ - keep this terminal open.
call "%~dp0..\microservices\matching\mvnw.cmd" -f "%~dp0pom.xml" spring-boot:run
exit /b %errorlevel%
