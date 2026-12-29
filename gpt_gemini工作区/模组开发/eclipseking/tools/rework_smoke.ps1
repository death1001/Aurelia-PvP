# Canonical one-mode QA; only use when the shared lightweight instance lock is available.
param([ValidateSet('rework','judgment','replica')]$Case='rework',[ValidateSet('fancy','fabulous')]$Mode='fancy')
$ErrorActionPreference='Stop'
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$base=Split-Path $module -Parent
$root=(Resolve-Path (Join-Path $module '../../..')).Path
$king="$module/build/libs/eclipseking-1.0.2.jar"
$battle="$root/mods/pvpbattle-1.2.3.jar"
$hud="$base/aureliacombathud/build/libs/aureliacombathud-0.5.0.jar"
$stats="$base/playerstats/build/libs/playerstats-1.0.0.jar"
$witness="$module/run/build-king-rework-witness/libs/crownwitness-1.0.2.jar"
$out="$module/run/king-rework-$Case-$Mode-"+(Get-Date -Format HHmmss)
Push-Location $root
try{
 $graphics=if($Mode -eq 'fancy'){'1'}else{'2'}
 $flags=@('--mod-jar',$king,'--out',$out,'--width','1280','--height','720','--timeout','330','--max-screenshots','10','--replace-prefix','photon-','--replace-prefix','aureliacombathud-','--replace-prefix','playerstats-',"--extra-jvm=-Dking.$Case.verify=true",'--extra-mod',$witness,'--extra-mod',$battle,'--extra-mod',$hud,'--extra-mod',$stats,'--graphics-mode',$graphics)
 if($Case -eq 'judgment' -and $Mode -eq 'fabulous'){$flags+='--extra-jvm=-Dking.judgment.regularKill=true'}
 $patterns=@('alexweapon*.jar','curios-forge*.jar','crescentbow*.jar','ftb-chunks*.jar','aureliacurios*.jar')
 if($Case -eq 'replica'){$patterns+=@('malga-*.jar')}
 foreach($pat in $patterns){$set=@(Get-Item "mods/$pat");if($set.Count -ne 1){throw "No unique $pat"};$flags+=@('--extra-mod',$set[0].FullName)}
 $hashes=@(Get-FileHash $king,$battle,$hud,$stats -Algorithm SHA256)
 $env:ALSOFT_DRIVERS='null'; python tools/vfx/vfx_ingame_launch.py @flags
 if($LASTEXITCODE -ne 0){throw "Forge launcher failed: $LASTEXITCODE"}
 $s=Get-Content -Raw -LiteralPath "$out/client_launch.log"
 $label=if($Case -eq 'rework'){'KING REWORK'}else{$Case.ToUpperInvariant()}
 if($s -notmatch "$label WITNESS PASS" -or $s -match "$label FAILED"){throw "Invalid witness: $out"}
 if((Get-Content -Raw -LiteralPath "$out/disk_postflight.json" | ConvertFrom-Json).ownership_marker_removed -ne $true){throw "Unclean runtime: $out"}
 foreach($hash in $hashes){if((Get-FileHash $hash.Path -Algorithm SHA256).Hash -ne $hash.Hash){throw 'Artifact changed during test'}}
 $hashes|ConvertTo-Json|Set-Content -Encoding utf8NoBOM "$out/candidate_hashes.json"
 $out
}finally{Pop-Location}