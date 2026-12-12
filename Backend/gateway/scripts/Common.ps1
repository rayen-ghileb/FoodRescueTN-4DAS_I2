$ErrorActionPreference = 'Stop'
$Backend = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$DemoDir = Join-Path $Backend 'gateway/target/demo'
New-Item -ItemType Directory -Force $DemoDir | Out-Null
$StateFile = Join-Path $DemoDir 'processes.json'
function Read-State { if (Test-Path $StateFile) { @(Get-Content $StateFile -Raw | ConvertFrom-Json) } }
function Write-State($Records) { ConvertTo-Json -InputObject @($Records) -Depth 6 | Set-Content $StateFile -Encoding UTF8 }
function Wait-Health([int]$Port, [int]$Seconds = 120) {
    $until = (Get-Date).AddSeconds($Seconds)
    $healthy = 0
    do {
        try {
            if ((Invoke-RestMethod "http://127.0.0.1:$Port/actuator/health" -TimeoutSec 3).status -eq 'UP') { $healthy++ } else { $healthy=0 }
        } catch { $healthy=0 }
        if ($healthy -ge 3) { return }
        Start-Sleep 2
    } while ((Get-Date) -lt $until)
    throw "Port $Port did not become healthy. Read logs in $DemoDir."
}
function Wait-MatchingPool([string]$BaseUrl='http://127.0.0.1:8090') {
    $until=(Get-Date).AddSeconds(180); $recent=@()
    do {
        $r=Read-Http "$BaseUrl/api/matching/hello"
        if ($r.Status -eq 200 -and $r.Instance -in @('matching-8082','matching-8182','matching-8282')) { $recent += $r.Instance } else { $recent=@() }
        if ($recent.Count -gt 9) { $recent=@($recent | Select-Object -Last 9) }
        if ($recent.Count -eq 9 -and @($recent | Select-Object -Unique).Count -eq 3) { return }
        Start-Sleep 2
    } while ((Get-Date) -lt $until)
    throw 'Gateway did not converge to three healthy Matching instances. Run Check-Discovery.'
}
function Get-Registry([string]$Url = 'http://127.0.0.1:8761/eureka/') {
    Invoke-RestMethod ($Url.TrimEnd('/') + '/apps') -Headers @{Accept='application/json'} -TimeoutSec 5
}
function Read-Http([string]$Url) {
    try {
        $r = Invoke-WebRequest $Url -UseBasicParsing -TimeoutSec 15
        $body = if ($r.Content -is [byte[]]) { [Text.Encoding]::UTF8.GetString($r.Content) } else { [string]$r.Content }
        [pscustomobject]@{Status=[int]$r.StatusCode; Instance=[string]$r.Headers['X-Matching-Instance']; Body=$body}
    } catch {
        $code = 0
        if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
        [pscustomobject]@{Status=$code; Instance=''; Body=''}
    }
}
