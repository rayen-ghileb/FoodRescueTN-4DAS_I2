param([switch]$SkipBuild)
. "$PSScriptRoot/Common.ps1"
if (!$SkipBuild) {
    foreach ($module in @('eureka-server','microservices/matching','gateway')) {
        Push-Location (Join-Path $Backend $module)
        try { & "$Backend/gateway/mvnw.cmd" -B -f pom.xml verify; if ($LASTEXITCODE -ne 0) { throw "Build failed: $module" } } finally { Pop-Location }
    }
}
if (Get-NetTCPConnection -State Listen -LocalPort 8761 -ErrorAction SilentlyContinue) {
    Get-Registry | Out-Null
    Write-Host 'Reusing existing Eureka; Stop-Demo will not stop it.'
} else { & "$PSScriptRoot/Start-Service.ps1" -Service Eureka }
& "$PSScriptRoot/Start-Service.ps1" -Service Matching -Port 8082
& "$PSScriptRoot/Start-Service.ps1" -Service Matching -Port 8182 -ValidateSchema
& "$PSScriptRoot/Start-Service.ps1" -Service Matching -Port 8282 -ValidateSchema
& "$PSScriptRoot/Start-Service.ps1" -Service Gateway
& "$PSScriptRoot/Start-Monitoring.ps1"
Wait-MatchingPool
Write-Host 'Local demo ready: Gateway has reached all three Matching instances.'
