# Start Eureka before Matching

Eureka and Matching are separate Spring Boot applications. Running
`MatchingApplication` in IntelliJ does not start Eureka automatically.
Reopening the project does not restart previously stopped services.

## Simple local startup

From the repository root, run this in an IntelliJ PowerShell terminal:

```powershell
.\Backend\eureka-server\start.cmd
```

The launcher reuses Matching's Maven Wrapper, compiles Eureka if needed, and
starts it on port 8761. It requires Java 17 and no database or Docker.
Keep the terminal open. Use Ctrl+C to stop Eureka.

Then run `MatchingApplication` with your usual database configuration.
Open http://localhost:8761/ and allow about 30-60 seconds for registration.
If Matching was already running, it normally reconnects without a restart.

## Run directly in IntelliJ instead

Add this folder's `pom.xml` as a Maven project, let Maven sync, then run
`EurekaServerApplication`. Start Matching in a second run configuration.
Use either the launcher or the IntelliJ Eureka configuration, not both at once.

If port 8761 is unavailable, another Eureka instance may already be running.
The Docker setup in `EUREKA_REPORT.md` is an alternative to this local setup.
