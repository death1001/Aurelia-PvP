# Private lightweight real-client acceptance. The opt-in witness must be built separately.
param([ValidateSet('fancy','fabulous')]$Mode='fancy')
$ErrorActionPreference='Stop'
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$base=Split-Path $module -Parent
$root=(Resolve-Path (Join-Path $module '../../..')).Path
$king="$module/build/libs/eclipseking-1.0.2.jar"
$battle="$base/pvpbattle/build/libs/pvpbattle-1.2.3.jar"
$hud="$base/aureliacombathud/build/libs/aureliacombathud-0.5.0.jar"
$witness="$module/run/build-judgment-witness/libs/crownwitness-1.0.2.jar"
$out="$module/run/judgment-final-$Mode-"+(Get-Date -Format HHmmss)
Push-Location $root
try{
 $graphics=if($Mode -eq 'fancy'){'1'}else{'2'}
 $flags=@('--mod-jar',$king,'--out',$out,'--width','1280','--height','720','--timeout','330','--max-screenshots','12','--replace-prefix','photon-','--replace-prefix','pvpbattle-','--replace-prefix','aureliacombathud-','--extra-jvm=-Dking.judgment.verify=true','--extra-mod',$witness,'--extra-mod',$battle,'--extra-mod',$hud,'--graphics-mode',$graphics)
 if($Mode -eq 'fabulous'){$flags+='--extra-jvm=-Dking.judgment.regularKill=true'}
 foreach($pat in @('alexweapon*.jar','curios-forge*.jar','crescentbow*.jar','ftb-chunks*.jar','aureliacurios*.jar','playerstats*.jar')){
  $set=@(Get-Item "mods/$pat");if($set.Count -ne 1){throw "No unique $pat"};$flags+=@('--extra-mod',$set[0].FullName)
 }
 $hashes=@(Get-FileHash $king,$battle,$hud -Algorithm SHA256)
 $env:ALSOFT_DRIVERS='null'; python tools/vfx/vfx_ingame_launch.py @flags
 if($LASTEXITCODE -ne 0){throw "Forge launcher failed: $LASTEXITCODE"}
 $s=Get-Content -Raw -LiteralPath "$out/client_launch.log"
 if($s -notmatch 'JUDGMENT WITNESS PASS' -or $s -match 'JUDGMENT FAILED'){throw 'Invalid witness'}
 if((Get-Content -Raw -LiteralPath "$out/disk_postflight.json" | ConvertFrom-Json).ownership_marker_removed -ne $true){throw 'Unclean runtime'}
 foreach($hash in $hashes){if((Get-FileHash $hash.Path -Algorithm SHA256).Hash -ne $hash.Hash){throw 'Artifact changed during test'}}
 $hashes | ConvertTo-Json | Set-Content -Encoding utf8NoBOM "$out/candidate_hashes.json"
}finally{Pop-Location}
