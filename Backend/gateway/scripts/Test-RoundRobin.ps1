param([int]$Requests=30,[int]$ExpectedInstances=3,[string]$BaseUrl='http://127.0.0.1:8090',[string]$OutputName='round-robin',[switch]$AllowFailures)
. "$PSScriptRoot/Common.ps1"
$samples = @(for ($i=1; $i -le $Requests; $i++) { $r=Read-Http "$BaseUrl/api/matching/hello"; [pscustomobject]@{Request=$i; Status=$r.Status; Instance=$r.Instance} })
$ok=@($samples | Where-Object { $_.Status -eq 200 -and $_.Instance })
$counts=@($ok | Group-Object Instance | Sort-Object Name | ForEach-Object { [pscustomobject]@{Instance=$_.Name; Count=$_.Count; Percent=[Math]::Round(100*$_.Count/$Requests,2)} })
$cyclic=$true
for ($i=$ExpectedInstances; $i -lt $ok.Count; $i++) { if ($ok[$i].Instance -ne $ok[$i-$ExpectedInstances].Instance) { $cyclic=$false } }
$balanced=$false
if ($counts.Count -eq $ExpectedInstances) { $values=@($counts | ForEach-Object Count); $stats=$values | Measure-Object -Minimum -Maximum; $balanced=($stats.Maximum-$stats.Minimum -le 1) }
$report=[pscustomobject]@{Timestamp=(Get-Date).ToString('o'); Total=$Requests; Successful=$ok.Count; Failed=$Requests-$ok.Count; ExpectedInstances=$ExpectedInstances; Cyclic=$cyclic; Balanced=$balanced; Distribution=$counts; Sequence=$samples}
$report | ConvertTo-Json -Depth 7 | Set-Content "$DemoDir/$OutputName.json" -Encoding UTF8
$counts | Format-Table
Write-Host "Total=$Requests Successful=$($ok.Count) Failed=$($Requests-$ok.Count) Cyclic=$cyclic Balanced=$balanced"
if (!$AllowFailures -and ($ok.Count -ne $Requests -or !$balanced -or !$cyclic)) { throw "Round Robin validation failed; see $DemoDir/$OutputName.json" }
