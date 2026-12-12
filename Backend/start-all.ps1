<#
  FoodRescue TN - start the whole backend locally.

  Each microservice runs as its OWN Spring Boot application, in its OWN window, on its OWN port.
  Eureka, the Gateway and Matching come from this folder; every other service runs from its
  owner's folder (one branch per teammate), next to this one in FoodSytemWeb:

    Eureka server ............ 8761   this repo  (eureka-server)
    API Gateway .............. 8090   this repo  (gateway)
    matching-pickup-service .. 8082   this repo  (PostgreSQL matching_db)
    donation-offer-service ... 8081   microservices/      (MongoDB foodrescue_donation)
    partner-service .......... 8083   microservices/      (H2 in memory, demo data)
    volunteer ................ 8085   microservices/      (PostgreSQL foodrescue_volunteer)
    surprise ................. 8086   microservices/      (PostgreSQL surprise_basket_db)
    user-service ............. 8087   microservices/      (H2 file)

  First time only: .\setup-databases.ps1 (creates the PostgreSQL databases).

  Usage (from this Backend folder):
    .\start-all.ps1                  # start everything (jars must already be built)
    .\start-all.ps1 -Build           # build every service first (mvnw package -DskipTests)
    .\start-all.ps1 -SecondInstance  # also start a 2nd volunteer (8185) + 2nd partner (8183) for the load-balancer demo
    .\start-all.ps1 -SkipMatching    # do not start matching (no PostgreSQL password at hand)
    .\stop-all.ps1                   # stop everything
#>
param(
    [switch]$Build,
    [switch]$SecondInstance,
    [switch]$SkipMatching
)
$ErrorActionPreference = 'Stop'
$Backend = $PSScriptRoot
function Get-TeamDir([string]$Branch, [string]$Service) {
    Join-Path $Backend "microservices\$Service"
}

# ---- Java 17 ------------------------------------------------------------------------------
if (-not $env:JAVA_HOME -or -not (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $jdk = Get-ChildItem (Join-Path $HOME '.jdks') -Directory -ErrorAction SilentlyContinue |
           Where-Object Name -match '17' | Select-Object -First 1
    if (-not $jdk) { throw 'Set JAVA_HOME to a JDK 17 (none found in ~/.jdks).' }
    $env:JAVA_HOME = $jdk.FullName
}
$java = Join-Path $env:JAVA_HOME 'bin\java.exe'
Write-Host "Using Java: $java"

$eurekaArg = '--eureka.client.service-url.defaultZone=http://localhost:8761/eureka/'
$volunteerArgs = "--spring.datasource.username=foodrescue_volunteer --spring.datasource.password=volunteer_local_dev $eurekaArg --eureka.instance.ip-address=127.0.0.1"

# ---- Services: folder, jar, port, extra arguments -------------------------------------------
# {port} in Args is replaced by the instance port (used for the second instances).
$services = @(
    @{ Name='eureka-server';           Dir=(Join-Path $Backend 'eureka-server');            Jar='eureka-server-0.0.1-SNAPSHOT.jar'; Port=8761; Args='' },
    @{ Name='donation-offer-service';  Dir=(Get-TeamDir 'donation' 'donation');             Jar='donation-offer-service-0.0.1-SNAPSHOT.jar'; Port=8081; Args='' },
    @{ Name='matching-pickup-service'; Dir=(Join-Path $Backend 'microservices\matching');   Jar='matching-0.0.1-SNAPSHOT.jar'; Port=8082; Args='' },
    @{ Name='partner-service';         Dir=(Get-TeamDir 'partner' 'partner');               Jar='partner-service-1.0.0.jar'; Port=8083; Args='--server.port={port}';
       BuildArgs='-Dstart-class=com.foodrescue.partner.PartnerServiceApplication' },
    @{ Name='volunteer';               Dir=(Get-TeamDir 'volunteer' 'volunteer');           Jar='Volunteer-0.0.1-SNAPSHOT.jar'; Port=8085;
       Args="--server.port={port} $volunteerArgs --eureka.instance.instance-id=Volunteer:127.0.0.1:{port}" },
    @{ Name='surprise';                Dir=(Get-TeamDir 'Surprise' 'surprise');             Jar='Surprise-0.0.1-SNAPSHOT.jar'; Port=8086;
       Args='--eureka.client.enabled=true --spring.datasource.url=jdbc:postgresql://localhost:5432/surprise_basket_db' },
    @{ Name='user-service';            Dir=(Get-TeamDir 'user' 'user');                     Jar='User-0.0.1-SNAPSHOT.jar'; Port=8087;
       Args="--server.port={port} --spring.profiles.active=default $eurekaArg" },
    @{ Name='gateway';                 Dir=(Join-Path $Backend 'gateway');                  Jar='gateway-0.0.1-SNAPSHOT.jar'; Port=8090; Args='' }
)
if ($SkipMatching) { $services = $services | Where-Object Name -ne 'matching-pickup-service' }

# ---- Optional build -------------------------------------------------------------------------
if ($Build) {
    foreach ($s in $services) {
        Write-Host "Building $($s.Dir) ..."
        Push-Location $s.Dir
        try {
            $mvnArgs = @('-B', '-q', 'clean', 'package', '-DskipTests')
            if ($s.BuildArgs) { $mvnArgs += $s.BuildArgs }
            & (Join-Path $Backend 'gateway\mvnw.cmd') @mvnArgs
            if ($LASTEXITCODE -ne 0) { throw "Build failed: $($s.Dir)" }
        } finally { Pop-Location }
    }
}

# ---- Matching needs the PostgreSQL password --------------------------------------------------
if (-not $SkipMatching -and -not $env:DB_PASSWORD) {
    $secure = Read-Host 'PostgreSQL password for user postgres (used by matching-pickup-service)' -AsSecureString
    $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
        [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
}

function Test-Port([int]$Port) {
    [bool](Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue)
}

function Wait-Url([string]$Url, [int]$Seconds = 120) {
    $until = (Get-Date).AddSeconds($Seconds)
    while ((Get-Date) -lt $until) {
        try { Invoke-WebRequest $Url -UseBasicParsing -TimeoutSec 3 | Out-Null; return $true } catch { Start-Sleep 2 }
    }
    return $false
}

# Opens a new PowerShell window titled "<name> :<port>" that runs the service jar from its own folder.
function Start-Microservice($s, [int]$Port) {
    $jar = Join-Path $s.Dir "target\$($s.Jar)"
    if (-not (Test-Path $jar)) { throw "Missing $jar - run .\start-all.ps1 -Build first." }
    if (Test-Port $Port) { Write-Warning "Port $Port already in use - $($s.Name) not started."; return }
    $title = "$($s.Name) :$Port"
    $extra = $s.Args.Replace('{port}', "$Port")
    $cmd = "`$host.UI.RawUI.WindowTitle = '$title'; Set-Location '$($s.Dir)'; & '$java' -Xmx384m -jar '$jar' $extra"
    Start-Process powershell -ArgumentList @('-NoExit', '-Command', $cmd) | Out-Null
    Write-Host "Started $title"
}

# 1) Eureka first: every other service registers with it.
Start-Microservice ($services | Where-Object Name -eq 'eureka-server') 8761
Write-Host 'Waiting for Eureka on http://localhost:8761 ...'
if (-not (Wait-Url 'http://localhost:8761/eureka/apps')) { throw 'Eureka did not start - read its window.' }

# 2) The business microservices.
foreach ($s in $services | Where-Object { $_.Name -notin @('eureka-server', 'gateway') }) {
    Start-Microservice $s $s.Port
}
if ($SecondInstance) {
    Start-Microservice ($services | Where-Object Name -eq 'volunteer') 8185
    Start-Microservice ($services | Where-Object Name -eq 'partner-service') 8183
}

# 3) The API Gateway last (single entry point).
Start-Microservice ($services | Where-Object Name -eq 'gateway') 8090
Write-Host 'Waiting for the Gateway on http://localhost:8090 ...'
Wait-Url 'http://localhost:8090/actuator/health' | Out-Null

Write-Host ''
Write-Host '==================== FoodRescue TN is starting ====================' -ForegroundColor Green
Write-Host 'Eureka dashboard ........ http://localhost:8761'
Write-Host 'Gateway Swagger (all) ... http://localhost:8090/swagger-ui.html'
Write-Host 'Through the Gateway:'
Write-Host '  http://localhost:8090/api/offers                  -> donation-offer-service'
Write-Host '  http://localhost:8090/api/matching/hello          -> matching-pickup-service'
Write-Host '  http://localhost:8090/api/partners                -> partner-service'
Write-Host '  http://localhost:8090/api/drivers/me              -> volunteer'
Write-Host '  http://localhost:8090/api/surprise-baskets        -> surprise'
Write-Host '  http://localhost:8090/api/users                   -> user-service'
Write-Host 'Services need ~30-60 s to appear in Eureka and be routable by the Gateway.'
Write-Host 'Full guide: RUN_GUIDE.md'
