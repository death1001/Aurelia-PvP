# Only isolates a new, small 1.20.1 QA world. No formal save, JAR, settings or key assignments are edited.
[CmdletBinding()]param([Parameter(Mandatory)][string]$QaJar)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$root=(Resolve-Path (Join-Path $module '../../..')).Path
$jar=(Resolve-Path -LiteralPath $QaJar).Path
$z=[IO.Compression.ZipFile]::OpenRead($jar)
try {
  if (!$z.GetEntry('pvp/academy/qa/AcademyEndQA.class') -or !$z.GetEntry('data/whitecourt/functions/install.mcfunction') -or !$z.GetEntry('data/aurelia/dimension/training_ground.json')){throw 'Expected bundled temporary architecture and test probe, not a production jar'}
} finally {$z.Dispose()}
$out=Join-Path $module ('qa/end-run-'+[guid]::NewGuid().ToString('N'))
$launch=Join-Path $PSScriptRoot 'academy_local_bindings.py'
$argsList=@('-B',$launch,'--mod-jar',$jar,'--out',$out,'--world','academy_end_qa','--graphics-mode','1','--render-distance','5','--width','1200','--height','720','--max-screenshots','1','--evidence-mib','8','--floor-gib','20','--scratch-mib','1536','--timeout','475','--extra-jvm=-Daurelia.academy.endqa=true','--replace-prefix','photon-','--projected-extra-mib','1','--reason','Built six halls on isolated flat synthetic training dimension. Check 29 practical steps, key routing, recovery and player isolation; no full map or formal writes.')
foreach($pattern in @('aureliatraining-*.jar','puffish_skills-*.jar','curios-forge-*.jar','aureliacurios-*.jar','tacz-forge-*.jar','aurelia-virtual-refit-*.jar','aurelia-refit-ui-*.jar','ftb-chunks-forge-*.jar','guandao-*.jar','aureliadodge-*.jar')){
  $found=@(Get-ChildItem -LiteralPath (Join-Path $root 'mods') -File|Where-Object { $_.Name -like $pattern })
  if($found.Count -ne 1){throw "Unique runtime dependency expected: $pattern"}
  $argsList+=@('--extra-mod',$found[0].FullName)
}
& python @argsList
if($LASTEXITCODE -ne 0){throw "Central launcher returned $LASTEXITCODE; $out"}
$r=Get-Content -Raw (Join-Path $out 'disk_postflight.json')|ConvertFrom-Json
$log=Join-Path $out 'client_launch.log'
if(!(Select-String -LiteralPath $log -SimpleMatch 'ACADEMY_END_PASS' -Quiet) -or (Select-String -LiteralPath $log -SimpleMatch 'ACADEMY_END_FAIL' -Quiet) -or $r.retained_screenshots -ne 1 -or !$r.ownership_marker_removed -or $r.cleanup_error){throw "Missing end-to-end evidence/cleanup in $out"}
Write-Host "Verified: $out"