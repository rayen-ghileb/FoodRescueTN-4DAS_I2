<#
  Stops the FoodRescue TN services started by start-all.ps1.
  Only the Java and Python processes listening on the FoodRescue ports are stopped.
  The databases, RabbitMQ and Keycloak keep running: "docker compose stop" stops them.
#>
$ports = 8761, 8090, 8081, 8082, 8083, 8084, 8085, 8086, 8087, 8183, 8185
foreach ($port in $ports) {
    $conn = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $conn) { continue }
    $proc = Get-Process -Id $conn.OwningProcess -ErrorAction SilentlyContinue
    if ($proc -and $proc.ProcessName -in 'java', 'python') {
        Stop-Process -Id $proc.Id -Force
        Write-Host "Stopped port $port (PID $($proc.Id))"
    } elseif ($proc) {
        Write-Warning "Port $port is used by $($proc.ProcessName) (PID $($proc.Id)) - left running."
    }
}
