param(
    [Parameter(Mandatory)][ValidateSet('Eureka','Gateway','Matching')][string]$Service,
    [int]$Port,
    [ValidateSet('Local','Team')][string]$Mode = 'Local',
    [string]$EurekaUrl = 'http://192.168.1.228:8761/eureka/',
    [string]$ServiceIp,
    [switch]$ValidateSchema
)
. "$PSScriptRoot/Common.ps1"
if (!$Port) { $Port = @{Eureka=8761; Gateway=8090; Matching=8082}[$Service] }
if ($Mode -eq 'Local') { $EurekaUrl='http://127.0.0.1:8761/eureka/'; $ServiceIp='127.0.0.1' }
else {
    if ($Service -eq 'Eureka') { throw 'Team mode uses the existing shared Eureka.' }
    $ip = $null
    if (![Net.IPAddress]::TryParse($ServiceIp,[ref]$ip) -or [Net.IPAddress]::IsLoopback($ip) -or $ServiceIp -eq '0.0.0.0') { throw 'Supply -ServiceIp with this computer LAN IP in team mode.' }
    if ($EurekaUrl -notmatch '^https?://[^/]+/eureka/?$') { throw 'Supply a complete Eureka URL ending in /eureka/.' }
}
if (Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue) { throw "Port $Port is occupied; no process was stopped." }
$module = @{Eureka='eureka-server'; Gateway='gateway'; Matching='microservices/matching'}[$Service]
$artifact = @{Eureka='eureka-server'; Gateway='gateway'; Matching='matching'}[$Service]
$appName = @{Eureka='eureka-server'; Gateway='gateway'; Matching='matching-pickup-service'}[$Service]
$jar = Join-Path $Backend "$module/target/$artifact-0.0.1-SNAPSHOT.jar"
if (!(Test-Path $jar)) { throw "Build $module first." }
$instanceId = "${appName}:${ServiceIp}:$Port"
$arguments = @('-Xms64m','-Xmx384m','-jar',('"' + $jar + '"'),"--server.port=$Port")
if ($Service -ne 'Eureka') {
    Get-Registry $EurekaUrl | Out-Null
    $arguments += @("--eureka.client.service-url.defaultZone=$EurekaUrl",'--eureka.client.enabled=true',"--eureka.instance.ip-address=$ServiceIp", "--eureka.instance.instance-id=$instanceId")
}
$oldPassword = $env:DB_PASSWORD
try {
    if ($Service -eq 'Gateway') {
        $bind = if ($Mode -eq 'Team') { '0.0.0.0' } else { '127.0.0.1' }
        $arguments += "--server.address=$bind"
    }
    if ($Service -eq 'Matching') {
        if (!$env:DB_PASSWORD) {
            $envFile = Join-Path $Backend 'microservices/matching/.env.local'
            if (Test-Path $envFile) {
                $line = Get-Content $envFile | Where-Object { $_ -match '^DB_PASSWORD=' } | Select-Object -First 1
                if ($line) { $env:DB_PASSWORD = $line.Substring(12) }
            }
        }
        if (!$env:DB_PASSWORD) { throw 'Set DB_PASSWORD in this shell or in the ignored Matching .env.local file.' }
        $ddl = if ($ValidateSchema) { 'validate' } else { 'update' }
        $arguments += @("--spring.jpa.hibernate.ddl-auto=$ddl",'--spring.profiles.active=demo','--server.address=0.0.0.0')
    }
    $name = "$Service-$Port"
    $records = @(Read-State)
    $previous = $records | Where-Object Name -eq $name
    if ($previous -and (Get-Process -Id $previous.ProcessId -ErrorAction SilentlyContinue)) { throw "A tracked $name process still exists. Run Stop-Demo first." }
    # Oracle's PATH launcher can spawn a second JVM; launch java.home directly
    # so the stored PID is the server, not the launcher stub.
    $savedPreference = $ErrorActionPreference
    try { $ErrorActionPreference = 'Continue'; $javaSettings = & java -XshowSettings:properties -version 2>&1 }
    finally { $ErrorActionPreference = $savedPreference }
    $javaHomeLine = $javaSettings | Select-String '^\s*java.home\s*=\s*(.+)$' | Select-Object -First 1
    if (!$javaHomeLine) { throw 'Cannot resolve java.home from the installed Java runtime.' }
    $javaExe = Join-Path $javaHomeLine.Matches[0].Groups[1].Value.Trim() 'bin/java.exe'
    $process = Start-Process $javaExe -ArgumentList $arguments -WindowStyle Hidden -PassThru -RedirectStandardOutput "$DemoDir/$name.out.log" -RedirectStandardError "$DemoDir/$name.err.log"
    $record = [pscustomobject]@{Name=$name; ProcessId=$process.Id; Started=$process.StartTime.ToUniversalTime().ToString('o'); Jar=$jar; Port=$Port; App=$appName.ToUpperInvariant(); InstanceId=$instanceId; EurekaUrl=$EurekaUrl; Mode=$Mode; ServiceIp=$ServiceIp}
    Write-State (@($records | Where-Object Name -ne $name) + $record)
} finally { $env:DB_PASSWORD = $oldPassword }
if ($Service -eq 'Eureka') {
    $until=(Get-Date).AddSeconds(120); $ready=$false
    do { try { Get-Registry $EurekaUrl | Out-Null; $ready=$true; break } catch { Start-Sleep 2 } } while ((Get-Date) -lt $until)
    if (!$ready) { throw 'Eureka did not become ready. Check its demo logs.' }
} else { Wait-Health $Port }
Write-Host "$name ready (PID $($process.Id)); registry $EurekaUrl"
