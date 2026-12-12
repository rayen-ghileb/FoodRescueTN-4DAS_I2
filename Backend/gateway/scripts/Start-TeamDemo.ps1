param([Parameter(Mandatory)][string]$ServiceIp,[string]$EurekaUrl='http://192.168.1.228:8761/eureka/',[switch]$MatchingOnly)
. "$PSScriptRoot/Common.ps1"
if (!(Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue | Where-Object {$_.IPAddress -eq $ServiceIp -and $_.AddressState -eq 'Preferred'})) { throw 'ServiceIp must be a current IPv4 address on this computer. Check the Wi-Fi adapter before switching.' }
$registry=Get-Registry $EurekaUrl
$otherGateway=@($registry.applications.application | Where-Object name -eq 'GATEWAY' | ForEach-Object instance | Where-Object {$_.status -eq 'UP' -and $_.ipAddr -ne $ServiceIp})
if ($otherGateway.Count) { $MatchingOnly=$true; Write-Host 'A shared Gateway already exists. Starting Matching only; do not create a second team Gateway.' }
foreach ($name in @('Gateway-8090','Matching-8282','Matching-8182','Matching-8082')) { & "$PSScriptRoot/Stop-Demo.ps1" -Name $name }
& "$PSScriptRoot/Start-Service.ps1" -Service Matching -Port 8082 -Mode Team -ServiceIp $ServiceIp -EurekaUrl $EurekaUrl
& "$PSScriptRoot/Start-Service.ps1" -Service Matching -Port 8182 -Mode Team -ServiceIp $ServiceIp -EurekaUrl $EurekaUrl -ValidateSchema
& "$PSScriptRoot/Start-Service.ps1" -Service Matching -Port 8282 -Mode Team -ServiceIp $ServiceIp -EurekaUrl $EurekaUrl -ValidateSchema
if (!$MatchingOnly) {
    & "$PSScriptRoot/Start-Service.ps1" -Service Gateway -Mode Team -ServiceIp $ServiceIp -EurekaUrl $EurekaUrl
    Wait-MatchingPool
}
& "$PSScriptRoot/Check-Discovery.ps1" -EurekaUrl $EurekaUrl
Write-Host 'Team registration started. Allow normal Eureka/cache convergence before testing. Only use this mode on the trusted team LAN.'
