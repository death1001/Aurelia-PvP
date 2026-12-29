# Isolated renderer and genuine integrated-server witness; do not launch the formal world.
$ErrorActionPreference='Stop'
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$root=(Resolve-Path (Join-Path $module '../../..')).Path
$hud=Join-Path (Split-Path $module -Parent) 'aureliacombathud'
$candidate="$module/build/libs/eclipseking-1.0.2.jar"
$hudJar="$hud/build/libs/aureliacombathud-0.5.0.jar"
$witness="$module/run/build-replica-witness/libs/crownwitness-1.0.2.jar"
$out="$module/run/replica-qa-"+(Get-Date -Format HHmmss)
Push-Location $root
try{
 $flags=@('--mod-jar',$candidate,'--out',$out,'--width','1280','--height','720','--timeout','180','--max-screenshots','8','--replace-prefix','photon-','--replace-prefix','aureliacombathud-','--extra-jvm=-Dking.replica.verify=true','--extra-mod',$witness,'--extra-mod',$hudJar,'--dual-graphics')
 foreach($pat in @('pvpbattle-*.jar','alexweapon*.jar','curios-forge*.jar','crescentbow*.jar','ftb-chunks*.jar','aureliacurios*.jar','playerstats*.jar','malga-*.jar')){
  $set=@(Get-Item "mods/$pat");if($set.Count -ne 1){throw "No unique $pat"};$flags+=@('--extra-mod',$set[0].FullName)
 }
 $hashes=@(Get-FileHash $candidate,$hudJar -Algorithm SHA256)
 $env:ALSOFT_DRIVERS='null'; python tools/vfx/vfx_ingame_launch.py @flags
 if($LASTEXITCODE -ne 0){throw "Forge launcher failed: $LASTEXITCODE"}
 foreach($mode in @('g1_fancy','g2_fabulous')){
  $s=Get-Content -Raw -LiteralPath "$out/$mode/client_launch.log"
  if($s -notmatch 'REPLICA WITNESS PASS' -or $s -match 'REPLICA FAILED'){throw "Invalid witness: $mode"}
  if((Get-Content -Raw -LiteralPath "$out/$mode/disk_postflight.json" | ConvertFrom-Json).ownership_marker_removed -ne $true){throw "Unclean runtime: $mode"}
 }
 foreach($hash in $hashes){if((Get-FileHash $hash.Path -Algorithm SHA256).Hash -ne $hash.Hash){throw 'Artifact changed during test'}}
 $hashes | ConvertTo-Json | Set-Content -Encoding utf8NoBOM "$out/candidate_hashes.json"
}finally{Pop-Location}
