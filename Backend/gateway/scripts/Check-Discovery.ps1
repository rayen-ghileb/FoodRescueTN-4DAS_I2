param([string]$EurekaUrl='http://127.0.0.1:8761/eureka/')
. "$PSScriptRoot/Common.ps1"
Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object LocalPort -in 8761,8090,8082,8182,8282 | Select-Object LocalAddress,LocalPort,OwningProcess | Format-Table
$registry=Get-Registry $EurekaUrl
foreach ($app in $registry.applications.application) {
    foreach ($instance in $app.instance) {
        [pscustomobject]@{App=$app.name; Id=$instance.instanceId; IP=$instance.ipAddr; Port=$instance.port.'$'; Status=$instance.status}
    }
}
if ($EurekaUrl -match '://(127\.0\.0\.1|localhost):') {
    Write-Host 'Local demo expects three UP MATCHING-PICKUP-SERVICE entries on 127.0.0.1 ports 8082/8182/8282 and one GATEWAY.'
} else { Write-Host 'Team registry: verify the three Matching ports advertise this PC Wi-Fi IP. UP alone does not prove network reachability.' }
