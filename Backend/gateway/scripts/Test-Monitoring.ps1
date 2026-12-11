. "$PSScriptRoot/Common.ps1"
docker exec foodrescue-monitoring-prometheus-1 promtool check config /etc/prometheus/prometheus.yml
if ($LASTEXITCODE -ne 0) { throw 'Invalid Prometheus configuration.' }
docker exec foodrescue-monitoring-prometheus-1 wget -q -O /dev/null http://host.docker.internal:8090/actuator/prometheus
if ($LASTEXITCODE -ne 0) { throw 'Prometheus container cannot reach the Gateway.' }
$targets=(Invoke-RestMethod http://localhost:9090/api/v1/targets).data.activeTargets
$expected=@('host.docker.internal:8090','host.docker.internal:8082','host.docker.internal:8182','host.docker.internal:8282')
$selected=@($targets | Where-Object {$_.labels.instance -in $expected})
$selected | Select-Object @{n='Instance';e={$_.labels.instance}},health,lastError | Format-Table
if ($selected.Count -ne 4 -or @($selected | Where-Object health -ne 'up').Count) { throw 'Expected four UP demo scrape targets. Allow one scrape after recovery.' }
$dashboard=Get-Content "$Backend/monitoring/grafana/dashboards/foodrescue-overview.json" -Raw | ConvertFrom-Json
$checks=@(foreach ($panel in $dashboard.panels) {
    $query=$panel.targets[0].expr.Replace('$service','.*')
    $result=Invoke-RestMethod ('http://localhost:9090/api/v1/query?query='+[Uri]::EscapeDataString($query))
    if ($result.status -ne 'success') { throw "Invalid panel query: $($panel.title)" }
    [pscustomobject]@{Panel=$panel.title; Series=@($result.data.result).Count; Status=$result.status}
})
$checks | Format-Table
$checks | ConvertTo-Json | Set-Content "$DemoDir/monitoring.json" -Encoding UTF8
if ((Invoke-RestMethod http://localhost:3000/api/health).database -ne 'ok') { throw 'Grafana database is not healthy.' }
Write-Host 'Prometheus queries and Grafana health passed. Zero series or NaN rates mean no matching recent traffic; they are not fabricated measurements.'
