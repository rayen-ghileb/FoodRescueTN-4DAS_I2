param([string]$BaseUrl='http://127.0.0.1:8090')
. "$PSScriptRoot/Common.ps1"
$routes=[ordered]@{matching='/api/matching/hello'; donation='/api/offers'; partner='/api/partner/hello'; impact='/api/impact/hello'; volunteer='/volunteer/hello'; surprise='/api/surprise-baskets/hello'; user='/users/hello'}
$results=@(foreach ($service in $routes.Keys) {
    foreach ($path in @($routes[$service],"/docs/$service")) {
        $r=Read-Http ($BaseUrl+$path)
        [pscustomobject]@{Service=$service; Path=$path; Status=$r.Status; Result=$(if ($r.Status -eq 200) {'available'} elseif ($r.Status -eq 503 -and $service -ne 'matching') {'pending team integration'} else {'investigate'})}
    }
})
$results | ConvertTo-Json | Set-Content "$DemoDir/routes.json" -Encoding UTF8
$results | Format-Table
$doc=Invoke-RestMethod "$BaseUrl/docs/matching"
if ($doc.servers[0].url -ne '/' -or @($doc.paths.PSObject.Properties.Name | Where-Object {$_ -like '/api/local*'}).Count) { throw 'Matching OpenAPI server or local endpoint filtering failed.' }
$config=Invoke-RestMethod "$BaseUrl/v3/api-docs/swagger-config"
if (@($config.urls).Count -ne 7) { throw 'Expected seven Swagger selections.' }
if ((Read-Http "$BaseUrl/swagger-ui.html").Status -ne 200) { throw 'Swagger UI failed.' }
foreach ($path in @('/api/local/state','/actuator/env','/actuator/gateway/routes','/hello')) { if ((Read-Http ($BaseUrl+$path)).Status -ne 404) { throw "Internal or ambiguous path exposed: $path" } }
foreach ($path in @('/actuator/health','/actuator/info','/actuator/metrics','/actuator/prometheus')) { if ((Read-Http ($BaseUrl+$path)).Status -ne 200) { throw "Actuator failed: $path" } }
if (@($results | Where-Object Result -eq 'investigate').Count) { throw 'A route needs investigation.' }
Write-Host 'Matching routes/docs, seven Swagger choices, UI, Actuator and excluded paths passed. Remote 503 responses are pending, not successful integration tests.'
