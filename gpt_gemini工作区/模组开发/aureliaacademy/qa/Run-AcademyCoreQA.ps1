# Launch only when the local PC / formal user's game is idle and the parent authorizes.
# The existing central launcher owns preflight, single-client lock and private world cleanup.
[CmdletBinding()]param([Parameter(Mandatory)][string]$QaJar,[string]$ClassSkillsJar='')
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$root=(Resolve-Path (Join-Path $module '../../..')).Path
$jar=(Resolve-Path -LiteralPath $QaJar).Path
$z=[IO.Compression.ZipFile]::OpenRead($jar)
try {
  if (-not $z.GetEntry('pvp/academy/qa/AcademyCoreQA.class') -or -not $z.GetEntry('data/aurelia/dimension/training_ground.json')){
    throw 'Not a QA jar with the synthetic dimension. Refusing to launch.'
  }
} finally {$z.Dispose()}
$out=Join-Path $module ('qa/core-run-'+[guid]::NewGuid().ToString('N'))
$cli=Join-Path $root 'tools/vfx/vfx_ingame_launch.py'
$argsList=@($cli,'--mod-jar',$jar,'--out',$out,'--world','academy_core_qa','--graphics-mode','1','--render-distance','2','--width','960','--height','540','--max-screenshots','1','--evidence-mib','8','--floor-gib','20','--scratch-mib','1536','--timeout','280','--extra-jvm=-Daurelia.academy.coreqa=true','--replace-prefix','photon-','--reason','Fresh isolated synthetic entry, inventory restoration, proof dispatch and old train checks; not architecture or human-input validation.')
if(-not [string]::IsNullOrWhiteSpace($ClassSkillsJar)){
  $csJar=(Resolve-Path -LiteralPath $ClassSkillsJar).Path
  $argsList+=@('--replace-prefix','classskills-','--extra-mod',$csJar)
}
foreach($pattern in @('aureliadodge-*.jar','aureliatraining-*.jar','puffish_skills-*.jar','curios-forge-*.jar','aureliacurios-*.jar','tacz-forge-*.jar','aurelia-virtual-refit-*.jar','aurelia-refit-ui-*.jar')){
  $found=@(Get-ChildItem -LiteralPath (Join-Path $root 'mods') -File | Where-Object { $_.Name -like $pattern })
  if($found.Count -ne 1){throw "Expected exactly one runtime dependency: $pattern"}
  $argsList+=@('--extra-mod',$found[0].FullName)
}
& python @argsList
if($LASTEXITCODE -ne 0){throw "QA launcher refused or client failed: code $LASTEXITCODE; see $out (if created)"}
$r=Get-Content -Raw (Join-Path $out 'disk_postflight.json') | ConvertFrom-Json
$log=Join-Path $out 'client_launch.log'
if(-not (Select-String -LiteralPath $log -SimpleMatch 'ACADEMY_CORE_QA_PASS checks=' -Quiet) -or
  (Select-String -LiteralPath $log -SimpleMatch 'ACADEMY_CORE_QA_FAIL' -Quiet)){throw "No verified pass: $log"}
Write-Host "Integrated client probe passed. Postflight: $($r.status); retained PNGs=$($r.retained_screenshots). Output $out"
