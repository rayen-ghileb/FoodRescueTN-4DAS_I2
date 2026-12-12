<#
  One-time setup of the local PostgreSQL databases used by the team services.
  Asks for the password of the PostgreSQL superuser "postgres" (it is not stored).

    Service    Database               Owner / login          Local dev password
    ---------  ---------------------  ---------------------  ---------------------
    matching   matching_db            postgres               (your postgres password, DB_PASSWORD)
    surprise   surprise_basket_db     surprise_basket        surprise_local_dev   (default in its application.properties)
    volunteer  foodrescue_volunteer   foodrescue_volunteer   volunteer_local_dev  (passed by the run configuration)

  Safe to run several times: existing roles and databases are kept.
#>
$ErrorActionPreference = 'Stop'
$pgBin = Get-ChildItem 'C:\Program Files\PostgreSQL' -Directory | Where-Object Name -match '^\d+$' |
         Sort-Object { [int]$_.Name } -Descending |
         Select-Object -First 1 | ForEach-Object { Join-Path $_.FullName 'bin' }
$psql = Join-Path $pgBin 'psql.exe'
if (-not (Test-Path $psql)) { throw "psql.exe not found under C:\Program Files\PostgreSQL." }

$secure = Read-Host 'Password of PostgreSQL user "postgres"' -AsSecureString
$env:PGPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
    [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))

function Invoke-Sql([string]$Sql, [string]$Db = 'postgres') {
    $out = & $psql -h localhost -p 5432 -U postgres -d $Db -v ON_ERROR_STOP=1 -tAc $Sql
    if ($LASTEXITCODE -ne 0) { throw "psql failed: $Sql" }
    $out
}

function New-Role([string]$Name, [string]$Password) {
    if (-not (Invoke-Sql "SELECT 1 FROM pg_roles WHERE rolname = '$Name'")) {
        Invoke-Sql "CREATE ROLE $Name LOGIN PASSWORD '$Password'" | Out-Null
        Write-Host "Created role $Name"
    } else { Write-Host "Role $Name already exists" }
}

function New-Database([string]$Name, [string]$Owner) {
    if (-not (Invoke-Sql "SELECT 1 FROM pg_database WHERE datname = '$Name'")) {
        Invoke-Sql "CREATE DATABASE $Name OWNER $Owner" | Out-Null
        Write-Host "Created database $Name (owner $Owner)"
    } else { Write-Host "Database $Name already exists" }
}

try {
    New-Database 'matching_db' 'postgres'

    New-Role 'surprise_basket' 'surprise_local_dev'
    New-Database 'surprise_basket_db' 'surprise_basket'

    New-Role 'foodrescue_volunteer' 'volunteer_local_dev'
    New-Database 'foodrescue_volunteer' 'foodrescue_volunteer'
    # Volunteer's Flyway migration needs btree_gist; create it as superuser to be safe.
    Invoke-Sql 'CREATE EXTENSION IF NOT EXISTS btree_gist' 'foodrescue_volunteer' | Out-Null
    Write-Host 'Extension btree_gist ready in foodrescue_volunteer'

    Write-Host 'Databases ready.' -ForegroundColor Green
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}
