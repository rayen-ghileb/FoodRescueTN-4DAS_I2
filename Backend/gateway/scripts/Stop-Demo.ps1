param([string]$Name)
. "$PSScriptRoot/Common.ps1"
$records = @(Read-State)
$selected = @($records | Where-Object { !$Name -or $_.Name -eq $Name } | Sort-Object @{Expression={if ($_.Name -like 'Eureka-*') {1} else {0}}})
foreach ($record in $selected) {
    $process = Get-Process -Id $record.ProcessId -ErrorAction SilentlyContinue
    if ($process) {
        $details = Get-CimInstance Win32_Process -Filter "ProcessId=$($record.ProcessId)"
        if ($process.StartTime.ToUniversalTime().Ticks -ne ([datetime]$record.Started).ToUniversalTime().Ticks -or !$details.CommandLine -or !$details.CommandLine.Replace('\\','\').Contains($record.Jar)) { throw "PID identity changed for $($record.Name); refusing to stop it." }
        Stop-Process -Id $record.ProcessId
        $process.WaitForExit(15000) | Out-Null
        if (Get-Process -Id $record.ProcessId -ErrorAction SilentlyContinue) { throw "Process $($record.ProcessId) has not stopped." }
    }
    # Windows Stop-Process does not run the JVM shutdown hook. Explicitly cancel
    # only this script-owned lease, then let clients' normal caches refresh.
    if ($record.Name -notlike 'Eureka-*') {
        $url = $record.EurekaUrl.TrimEnd('/') + '/apps/' + $record.App + '/' + [Uri]::EscapeDataString($record.InstanceId)
        try { Invoke-WebRequest $url -Method Delete -UseBasicParsing -TimeoutSec 5 | Out-Null }
        catch { if (!$_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 404) { Write-Warning "Lease cancellation failed for $($record.Name); normal Eureka expiration applies." } }
    }
    $records = @($records | Where-Object Name -ne $record.Name)
    Write-State $records
    Write-Host "Stopped $($record.Name) and requested cancellation of its own Eureka lease."
}
