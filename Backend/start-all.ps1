<#
  FoodRescue TN - run the services directly on this computer (for development).
  To only show the application, "docker compose up -d --build --wait" is enough.

  Docker runs PostgreSQL, MongoDB, RabbitMQ and Keycloak. Each service runs in its own window:

    Eureka 8761   Gateway 8090   donation 8081   matching 8082   partner 8083
    impact 8084   volunteer 8085   surprise 8086   user 8087

  Needed: Docker Desktop, a JDK 17, and Python 3.12 for impact.

    .\start-all.ps1 -Build              # build, then start everything
    .\start-all.ps1                     # start (already built)
    .\start-all.ps1 -Skip surprise      # start everything except surprise, to run it from the IDE
    .\start-all.ps1 -SecondInstance     # also a 2nd partner (8183) and volunteer (8185): load balancing
    .\stop-all.ps1
#>
param(
    [switch]$Build,
    [switch]$SecondInstance,
    [string[]]$Skip = @()
)
$ErrorActionPreference = 'Stop'
$Backend = $PSScriptRoot

# ---- Java 17 ------------------------------------------------------------------------------
# Every JDK has a "release" file with its version. A newer JDK does not compile all the services.
function Test-Jdk17([string]$Folder) {
    $release = Join-Path $Folder 'release'
    (Test-Path $release) -and (Test-Path (Join-Path $Folder 'bin\javac.exe')) -and
        [bool](Select-String -Path $release -Pattern '^JAVA_VERSION="17\.' -Quiet)
}
$folders = @($env:JAVA_HOME) + @(
    Get-ChildItem "$HOME\.jdks", "$env:ProgramFiles\Java", "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Microsoft" `
        -Directory -ErrorAction SilentlyContinue | ForEach-Object FullName)
$jdk = $folders | Where-Object { $_ -and (Test-Jdk17 $_) } | Select-Object -First 1
if (-not $jdk) { throw 'JDK 17 not found. In IntelliJ: File > Project Structure > SDKs > Download JDK > 17.' }
$env:JAVA_HOME = $jdk
$java = Join-Path $env:JAVA_HOME 'bin\java.exe'
Write-Host "Using Java: $java"

$services = @(
    @{ Name='eureka';    Dir='eureka-server';           Port=8761 },
    @{ Name='donation';  Dir='microservices\donation';  Port=8081 },
    @{ Name='matching';  Dir='microservices\matching';  Port=8082 },
    @{ Name='partner';   Dir='microservices\partner';   Port=8083 },
    @{ Name='impact';    Dir='microservices\impact';    Port=8084 },
    @{ Name='volunteer'; Dir='microservices\volunteer'; Port=8085 },
    @{ Name='surprise';  Dir='microservices\surprise';  Port=8086 },
    @{ Name='user';      Dir='microservices\user';      Port=8087 },
    @{ Name='gateway';   Dir='gateway';                 Port=8090 }
) | Where-Object { $_.Name -notin $Skip }
foreach ($s in $services) { $s.Dir = Join-Path $Backend $s.Dir }

# ---- Build ----------------------------------------------------------------------------------
if ($Build) {
    foreach ($s in $services) {
        Write-Host "Building $($s.Name) ..."
        Push-Location $s.Dir
        try {
            if ($s.Name -eq 'impact') {
                if (-not (Test-Path '.venv')) { python -m venv .venv }
                & .\.venv\Scripts\python.exe -m pip install -q -r requirements.txt
            } else {
                & (Join-Path $Backend 'gateway\mvnw.cmd') -B -q clean package -DskipTests
            }
            if ($LASTEXITCODE -ne 0) { throw "Build failed: $($s.Name)" }
        } finally { Pop-Location }
    }
}

# ---- Databases, RabbitMQ and Keycloak --------------------------------------------------------
Push-Location $Backend
try {
    docker compose up -d --wait postgres mongo rabbitmq keycloak
    if ($LASTEXITCODE -ne 0) { throw 'Docker is not running, or a container did not start.' }
} finally { Pop-Location }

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

# Opens a window titled "<name> :<port>" that runs the service from its own folder.
function Start-Microservice($s, [int]$Port = $s.Port) {
    if (Test-Port $Port) { Write-Warning "Port $Port is already in use - $($s.Name) not started."; return }
    if ($s.Name -eq 'impact') {
        $run = "& '.\.venv\Scripts\python.exe' -m app"
        $ready = Test-Path (Join-Path $s.Dir '.venv\Scripts\python.exe')
    } else {
        $jar = Get-ChildItem (Join-Path $s.Dir 'target') -Filter *.jar -ErrorAction SilentlyContinue | Select-Object -First 1
        $run = "& '$java' -Xmx256m -jar '$($jar.FullName)'"
        $ready = [bool]$jar
    }
    if (-not $ready) { throw "$($s.Name) is not built - run .\start-all.ps1 -Build first." }
    $portVariable = if ($s.Name -eq 'gateway') { 'GATEWAY_PORT' } else { 'SERVER_PORT' }
    $cmd = "`$host.UI.RawUI.WindowTitle = '$($s.Name) :$Port'; `$env:$portVariable = '$Port'; Set-Location '$($s.Dir)'; $run"
    Start-Process powershell -ArgumentList @('-NoExit', '-Command', $cmd) | Out-Null
    Write-Host "Started $($s.Name) :$Port"
}

# Eureka first: every other service registers with it.
$services | Where-Object Name -eq 'eureka' | ForEach-Object { Start-Microservice $_ }
if (-not (Wait-Url 'http://localhost:8761/eureka/apps')) { throw 'Eureka did not start - read its window.' }
$services | Where-Object Name -ne 'eureka' | ForEach-Object { Start-Microservice $_ }
if ($SecondInstance) {
    $services | Where-Object Name -eq 'partner' | ForEach-Object { Start-Microservice $_ 8183 }
    $services | Where-Object Name -eq 'volunteer' | ForEach-Object { Start-Microservice $_ 8185 }
}

Write-Host ''
Write-Host 'Wait about one minute, until the services are in Eureka: http://localhost:8761' -ForegroundColor Green
Write-Host 'Swagger of all the services ..... http://localhost:8090/swagger-ui.html'
Write-Host 'Keycloak (admin / admin) ........ http://localhost:8180'
Write-Host 'RabbitMQ (foodrescue/foodrescue)  http://localhost:15672'
