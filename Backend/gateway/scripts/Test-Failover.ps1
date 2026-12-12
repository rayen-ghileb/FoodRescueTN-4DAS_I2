. "$PSScriptRoot/Common.ps1"
$record=@(Read-State) | Where-Object Name -eq 'Matching-8182'
if (!$record -or $record.Mode -ne 'Local') { throw 'This test requires the script-owned local Matching-8182 instance.' }
& "$PSScriptRoot/Test-RoundRobin.ps1" -OutputName baseline
& "$PSScriptRoot/Stop-Demo.ps1" -Name Matching-8182
& "$PSScriptRoot/Test-RoundRobin.ps1" -Requests 12 -ExpectedInstances 2 -OutputName transition -AllowFailures
function Wait-Pool([int]$Count,[string[]]$Expected) {
    $until=(Get-Date).AddSeconds(180); $stable=0; $observed=@(); $probes=@()
    do {
        $r=Read-Http 'http://127.0.0.1:8090/api/matching/hello'
        $probes += [pscustomobject]@{Status=$r.Status; Instance=$r.Instance}
        if ($r.Status -eq 200 -and $r.Instance -in $Expected) { $stable++; $observed+= $r.Instance } else { $stable=0; $observed=@() }
        if ($stable -ge 12 -and @($observed | Select-Object -Unique).Count -eq $Count) {
            $probes | ConvertTo-Json | Set-Content "$DemoDir/convergence-$Count.json" -Encoding UTF8
            return
        }
        Start-Sleep 1
    } while ((Get-Date) -lt $until)
    throw "Pool did not converge to $Count instances."
}
try {
    Wait-Pool 2 @('matching-8082','matching-8282')
    & "$PSScriptRoot/Test-RoundRobin.ps1" -ExpectedInstances 2 -OutputName failover
} finally {
    & "$PSScriptRoot/Start-Service.ps1" -Service Matching -Port 8182 -ValidateSchema
}
Wait-Pool 3 @('matching-8082','matching-8182','matching-8282')
& "$PSScriptRoot/Test-RoundRobin.ps1" -OutputName recovery
