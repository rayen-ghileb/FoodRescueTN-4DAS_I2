. "$PSScriptRoot/Common.ps1"
$existing = @(docker ps -a --format '{{.Names}}')
if ($LASTEXITCODE -ne 0) { throw 'Start Docker Desktop first.' }
$names = @('foodrescue-monitoring-prometheus-1','foodrescue-monitoring-grafana-1')
if (@($names | Where-Object { $_ -notin $existing }).Count -eq 0) {
    docker start @names
} else {
    docker compose -f "$Backend/monitoring/compose.yaml" up -d
}
if ($LASTEXITCODE -ne 0) { throw 'Monitoring startup failed. New installations need monitoring/.env with GRAFANA_ADMIN_PASSWORD.' }
