[CmdletBinding()]param([Parameter(Mandatory)][string]$Run,[Parameter(Mandatory)][string]$ReleaseJar)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$module=(Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$d=(Resolve-Path -LiteralPath $Run).Path
if([IO.Path]::GetDirectoryName($d) -ne (Resolve-Path $PSScriptRoot).Path -or [IO.Path]::GetFileName($d) -notmatch '^end-run-[a-f0-9]{32}$'){throw 'Not private Academy QA evidence'}
$l=[IO.File]::ReadAllText((Join-Path $d 'client_launch.log'))
if($l -notmatch 'ACADEMY_END_PASS verified=' -or $l -notmatch 'ACADEMY_ISOLATION_PASS checks=' -or $l -match 'ACADEMY_END_(FAIL|BLOCKED)'){throw 'Unmet end-to-end or player-isolation gate; no signoff'}
$rows=[regex]::Matches($l,'ACADEMY_END_STEP (\d+) ([a-z_0-9]+) \(authoritative next:')
$ids=@($rows|% {$_.Groups[2].Value})
if($rows.Count -ne 28 -or @($ids|sort -Unique).Count -ne 28 -or $l -notmatch 'complete=63 skipped=0'){throw '28 unique accepted steps and six actual halls required'}
$disk=Get-Content -Raw (Join-Path $d 'disk_postflight.json')|ConvertFrom-Json
if(!$disk.ownership_marker_removed -or $disk.cleanup_error -or $disk.client_rc -ne 0){throw 'Cleanup or exit failed'}
$j=(Resolve-Path -LiteralPath $ReleaseJar).Path
if([IO.Path]::GetFileName($j) -match '(?i)qa|probe'){throw 'Not a production JAR'}
$z=[IO.Compression.ZipFile]::OpenRead($j);try{$entries=@($z.Entries.FullName)
if($entries -notcontains 'pvp/academy/Academy.class' -or $entries -notcontains 'pvp/academy/client/AcademyGuide.class' -or ($entries -match '(?i)(/qa/|[^/]*Pilot|[^/]*QA\.class|^data/whitecourt/|^data/aurelia/dimension/)')){throw 'Unexpected packaging or QA fixture in public JAR'}
}finally{$z.Dispose()}
$out=Join-Path $module 'release/phase5';New-Item -Type Directory -Force $out|Out-Null
$dest=Join-Path $out (Split-Path -Leaf $j)
if((Test-Path $dest) -and (Get-FileHash $dest).Hash -ne (Get-FileHash $j).Hash){throw 'Existing release differs; preserve it before promoting'}
Copy-Item -LiteralPath $j -Destination $dest -Force
if((Get-FileHash $dest).Hash -ne (Get-FileHash $j).Hash){throw 'Copy verification failed'}
[ordered]@{jar=(Split-Path -Leaf $dest);sha256=(Get-FileHash $dest).Hash;datapackSha256=(Get-FileHash (Join-Path $module 'architecture/out/whitecourt-datapack-1.20.1.zip')).Hash;steps=$ids;expectedMask=63;skipMask=0;multiplayer='two real ServerPlayer identities, one renderer, no remote latency measurement';run=(Split-Path -Leaf $d);productionInstalled=$false;qaClasses=0;size=(Get-Item $dest).Length} | ConvertTo-Json -Depth 4 |Set-Content -Encoding utf8 (Join-Path $out 'audit.json')
Write-Host "Candidate verified only; NOT installed: $dest"