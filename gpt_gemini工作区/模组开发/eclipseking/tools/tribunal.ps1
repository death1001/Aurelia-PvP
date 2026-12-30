# Validates the exact release artifact with a separate opt-in witness mod and the central launcher.
param([string]$Tag,[string]$Jar,[switch]$FancyOnly)
$ErrorActionPreference='Stop'
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$root=(Resolve-Path (Join-Path $module '../../..')).Path
Push-Location $root
try{
 $candidate=$Jar
 $hash=(Get-FileHash $candidate -Algorithm SHA256).Hash
 $out="tools/vfx/.work/eclipseking/solarV/$Tag"
 $flags=@('--mod-jar',$candidate,'--out',$out,'--width','864','--height','486','--timeout','350','--max-screenshots','46','--replace-prefix','photon-','--extra-jvm=-Dking.judgment.verify=true','--extra-mod',"$module/run/build-tribunal/libs/crownwitness-solar.jar")
 if($Tag.StartsWith("flight")){$flags+="--extra-jvm=-Dking.solar.air=true"}
 if($Jar.Contains("1.0.7")){$flags+="--extra-jvm=-Dking.solar.final=true"}
 if($FancyOnly){$flags+=@('--graphics-mode','1')}else{$flags+='--dual-graphics'}
 foreach($pat in @('pvpbattle-*.jar','alexweapon*.jar','curios-forge*.jar','crescentbow*.jar','ftb-chunks*.jar','aureliacurios*.jar','playerstats*.jar','aureliacombathud-*.jar')){
  $set=@(Get-Item "mods/$pat");if($set.Count -ne 1){throw "No unique $pat"};$flags+=@('--extra-mod',$set[0].FullName)
 }
 $env:ALSOFT_DRIVERS='null'; python tools/vfx/vfx_ingame_launch.py @flags
 if($LASTEXITCODE -ne 0){throw "Forge launcher failed: $LASTEXITCODE"}
 $logs=Get-ChildItem -LiteralPath $out -Recurse -Filter client_launch.log
 $expected=if($FancyOnly){1}else{2};if(@($logs).Count -ne $expected){throw "missing graphics runs"}
 foreach($log in $logs){
    $s=Get-Content -Raw -LiteralPath $log.FullName
    if($s -notmatch "JUDGMENT WITNESS PASS" -or $s -match "JUDGMENT FAILED"){throw "judgment test failed"}
 }
 if((Get-FileHash $candidate -Algorithm SHA256).Hash -ne $hash){throw 'artifact changed'}
 "$hash candidate" | Set-Content -Encoding ASCII "$out/candidate.sha256"
}finally{Pop-Location}



