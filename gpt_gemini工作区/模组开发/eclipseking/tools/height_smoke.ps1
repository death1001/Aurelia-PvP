# Validates the exact release artifact with a separate opt-in witness mod and the central launcher.
param([switch]$FancyOnly)
$ErrorActionPreference='Stop'
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$root=(Resolve-Path (Join-Path $module '../../..')).Path
Push-Location $root
try{
 $candidate="$module/build/libs/eclipseking-1.0.2.jar"
 $hash=(Get-FileHash $candidate -Algorithm SHA256).Hash
 $out="$module/run/height-qa-"+(Get-Date -Format HHmmss)
 $flags=@('--mod-jar',$candidate,'--out',$out,'--width','1280','--height','720','--timeout','170','--max-screenshots','16','--replace-prefix','photon-','--extra-jvm=-Dking.polearm.verify=true','--extra-mod',"$module/run/build-witness/libs/crownwitness-1.0.2.jar")
 if($FancyOnly){$flags+=@('--graphics-mode','fancy')}else{$flags+='--dual-graphics'}
 foreach($pat in @('pvpbattle-*.jar','alexweapon*.jar','curios-forge*.jar','crescentbow*.jar','ftb-chunks*.jar','aureliacurios*.jar','playerstats*.jar','aureliacombathud-*.jar')){
  $set=@(Get-Item "mods/$pat");if($set.Count -ne 1){throw "No unique $pat"};$flags+=@('--extra-mod',$set[0].FullName)
 }
 $env:ALSOFT_DRIVERS='null'; python tools/vfx/vfx_ingame_launch.py @flags
 if($LASTEXITCODE -ne 0){throw "Forge launcher failed: $LASTEXITCODE"}
 $logs=Get-ChildItem -LiteralPath $out -Recurse -Filter client_launch.log
 $expected=if($FancyOnly){1}else{2};if(@($logs).Count -ne $expected){throw "missing graphics runs"}
 foreach($log in $logs){
    $s=Get-Content -Raw -LiteralPath $log.FullName
    foreach($key in @('POLEARM SIX LOOP PASS','POLEARM IDLE/HOLD PASS','POLEARM RAPID PASS','POLEARM WITNESS PASS','POLEARM VANILLA PASS','POLEARM NORMAL SIZE PASS','POLEARM LIFECYCLE PASS')){if($s -notmatch $key){throw "missing $key in $($log.FullName)"}}
    if($s -match 'POLEARM WITNESS FAILED'){throw 'witness failed'}
 }
 if((Get-FileHash $candidate -Algorithm SHA256).Hash -ne $hash){throw 'artifact changed'}
 "$hash eclipseking-1.0.2.jar" | Set-Content -Encoding ASCII "$out/candidate.sha256"
}finally{Pop-Location}
