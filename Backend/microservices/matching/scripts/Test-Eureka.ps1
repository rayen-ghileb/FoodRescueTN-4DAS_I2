param(
    [string]$BaseUrl = 'http://localhost:8082',
    [string]$EurekaUrl = 'http://localhost:8761'
)

# Run only against a development database: this creates unique demo records.
# Requires the local Spring profile and PostgreSQL with PostGIS enabled.
$ErrorActionPreference = 'Stop'
$script:checks = 0
function Assert-True($Condition, [string]$Message) {
    if (-not $Condition) { throw "FAIL: $Message" }
    $script:checks++
    Write-Output "PASS: $Message"
}
function Request([string]$Method, [string]$Path, $Body = $null, [int]$Expected = 200) {
    $options = @{ Uri = "$BaseUrl$Path"; Method = $Method; UseBasicParsing = $true; TimeoutSec = 10 }
    if ($null -ne $Body) {
        $options.ContentType = 'application/json'
        $options.Body = $Body | ConvertTo-Json -Depth 6
    }
    try { $response = Invoke-WebRequest @options }
    catch {
        if ($null -ne $_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq $Expected) {
            Write-Host "PASS: $Method $Path -> $Expected"
            $script:checks++
            return
        }
        throw
    }
    if ([int]$response.StatusCode -ne $Expected) { throw "$Method $Path returned $($response.StatusCode), expected $Expected" }
    Write-Host "PASS: $Method $Path -> $Expected"
    $script:checks++
    # PowerShell 7 can return vendor JSON (Actuator) as bytes.
    $content = $response.Content
    if ($content -is [byte[]]) { $content = [System.Text.Encoding]::UTF8.GetString($content) }
    if ($response.Headers['Content-Type'] -match 'json') { return $content | ConvertFrom-Json }
    return $content
}

$ready = $false
for ($attempt = 0; $attempt -lt 60; $attempt++) {
    try {
        $registry = Invoke-RestMethod "$EurekaUrl/eureka/apps/MATCHING-PICKUP-SERVICE" -Headers @{ Accept = 'application/json' } -TimeoutSec 5
        $ready = @($registry.application.instance | Where-Object status -eq 'UP').Count -gt 0
        # Initial discovery caches and Actuator health can settle at different times.
        if ($ready) {
            $startupHealth = Invoke-RestMethod "$BaseUrl/actuator/health" -TimeoutSec 5
            $ready = $startupHealth.status -eq 'UP'
        }
    } catch { $ready = $false }
    if ($ready) { break }
    Start-Sleep -Seconds 2
}
Assert-True $ready 'Matching registered UP in Eureka'
$instance = @($registry.application.instance | Where-Object status -eq 'UP')[0]
Assert-True ($instance.leaseInfo.renewalIntervalInSecs -eq 30) 'Default heartbeat: 30 seconds'
Assert-True ($instance.leaseInfo.durationInSecs -eq 90) 'Default lease: 90 seconds'
Assert-True ($instance.healthCheckUrl -match '/actuator/health$') 'Eureka health link'
Assert-True ($instance.statusPageUrl -match '/actuator/info$') 'Eureka info link'
$dashboard = Invoke-WebRequest $EurekaUrl -UseBasicParsing
Assert-True ($dashboard.StatusCode -eq 200 -and $dashboard.Content -match 'MATCHING-PICKUP-SERVICE' -and $dashboard.Content -match 'UP') 'Dashboard lists Matching UP'

$health = Request GET '/actuator/health'
Assert-True ($health.status -eq 'UP' -and $health.components.db.status -eq 'UP') 'Actuator and PostgreSQL health UP (local details)'
$info = Request GET '/actuator/info'
Assert-True ($info.app.name -eq 'matching-pickup-service') 'Actuator info preserves service name'
$metrics = Request GET '/actuator/metrics'
Assert-True ($metrics.names -contains 'jvm.memory.used') 'JVM metric available'
$null = Request GET '/actuator/metrics/jvm.memory.used'
$null = Request GET '/actuator/env' $null 404
$null = Request GET '/actuator/beans' $null 404
$swagger = Request GET '/swagger-ui.html'
Assert-True ($swagger -match 'Swagger UI') 'Swagger HTML loads'
$api = Request GET '/v3/api-docs'
Assert-True ($null -ne $api.paths.'/api/matches' -and $null -ne $api.paths.'/api/local/matches/nearest') 'OpenAPI contains existing APIs'
$null = Request GET '/api/matching/hello'

$offerId = [guid]::NewGuid().ToString()
$associationId = [guid]::NewGuid().ToString()
$driverId = [guid]::NewGuid().ToString()
$matchBody = @{ offerId = $offerId; associationId = $associationId; quantityKg = 15 }
$match = Request POST '/api/matches' $matchBody 201
Assert-True ($match.status -eq 'PENDING') 'Manual match starts PENDING'
$null = Request GET "/api/matches/$($match.id)"
$pickupBody = @{ matchId = $match.id; scheduledAt = (Get-Date).AddDays(2).ToString('yyyy-MM-ddTHH:mm:ss') }
$pickup = Request POST '/api/pickups' $pickupBody 201
$null = Request POST '/api/pickups' $pickupBody 409
$null = Request PATCH "/api/pickups/$($pickup.id)/status" @{ status = 'DELIVERED' } 409
$assignment = Request POST "/api/pickups/$($pickup.id)/assign" @{ driverId = $driverId } 201
$null = Request POST "/api/pickups/$($pickup.id)/assign" @{ driverId = $driverId } 409
$filtered = @(Request GET "/api/pickups?driverId=$driverId")
Assert-True ($filtered.id -contains $pickup.id) 'Active driver filter returns pickup'
$null = Request PATCH "/api/pickups/$($pickup.id)/status" @{ status = 'IN_TRANSIT' }
$delivered = Request PATCH "/api/pickups/$($pickup.id)/status" @{ status = 'DELIVERED' }
Assert-True ($delivered.status -eq 'DELIVERED' -and $null -ne $delivered.deliveredAt) 'Delivery completed'
$finished = Request GET "/api/matches/$($match.id)"
Assert-True ($finished.status -eq 'FULFILLED') 'Match fulfilled'
$history = @(Request GET "/api/pickups/$($pickup.id)/history")
Assert-True (($history.newStatus -join ',') -eq 'SCHEDULED,ASSIGNED,IN_TRANSIT,DELIVERED') 'Four lifecycle history records'
$null = Request PATCH "/api/pickups/$($pickup.id)/status" @{ status = 'IN_TRANSIT' } 409
$null = Request GET "/api/pickups/$($pickup.id)"
$null = Request GET '/api/pickups'
$null = Request GET "/api/matches/$([guid]::NewGuid())" $null 404
$null = Request POST '/api/matches' @{ offerId = $offerId; associationId = $associationId; quantityKg = -2 } 400

$second = Request POST '/api/matches' $matchBody 201
$secondPickup = Request POST '/api/pickups' @{ matchId = $second.id; scheduledAt = $pickupBody.scheduledAt } 201
$firstAssignment = Request POST "/api/pickups/$($secondPickup.id)/assign" @{ driverId = $driverId } 201
$cancelled = Request PATCH "/api/assignments/$($firstAssignment.id)/cancel"
Assert-True ($cancelled.status -eq 'CANCELLED') 'Assignment cancellation'
$null = Request POST "/api/pickups/$($secondPickup.id)/assign" @{ driverId = [guid]::NewGuid().ToString() } 201
$null = Request PATCH "/api/pickups/$($secondPickup.id)/status" @{ status = 'CANCELLED' }

$category = 'DEMO-' + [guid]::NewGuid().ToString('N')
$candidateId = [guid]::NewGuid().ToString()
$candidate = @{ id = $candidateId; name = 'Eureka test charity'; acceptedCategory = $category; availableCapacityKg = 100; latitude = 36.8065; longitude = 10.1815; verified = $true }
$null = Request POST '/api/local/candidates' $candidate 201
$nearestBody = @{ offerId = [guid]::NewGuid().ToString(); category = $category; quantityKg = 15; latitude = 36.8100; longitude = 10.1850; maxDistanceMeters = 20000 }
$nearest = Request POST '/api/local/matches/nearest' $nearestBody 201
Assert-True ($nearest.associationId -eq $candidateId -and $nearest.distanceM -gt 0 -and $nearest.distanceM -lt 20000) 'PostGIS selects nearby suitable charity'
$candidates = @(Request GET '/api/local/candidates')
Assert-True (($candidates | Where-Object id -eq $candidateId).availableCapacityKg -eq 85) 'Local capacity reserved'
$null = Request PATCH "/api/matches/$($nearest.id)/cancel"
$candidates = @(Request GET '/api/local/candidates')
Assert-True (($candidates | Where-Object id -eq $candidateId).availableCapacityKg -eq 100) 'Cancellation restores local capacity'
$nearestBody.category = 'MISSING-' + [guid]::NewGuid().ToString('N')
$null = Request POST '/api/local/matches/nearest' $nearestBody 404
Write-Output "SUCCESS: $script:checks checks passed. Demo records remain in the development database."
