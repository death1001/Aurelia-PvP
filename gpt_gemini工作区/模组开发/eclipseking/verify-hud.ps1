# Two isolated, timestamped client fixtures: no production mods or playable world touched.
param([switch]$CompatOnly)
$ErrorActionPreference='Stop'
Push-Location $PSScriptRoot
try {
 $env:JAVA_HOME='D:\我的世界\Java\java17'
 $g=(Get-Item "$HOME/.gradle/wrapper/dists/gradle-8.8-bin/*/gradle-8.8/bin/gradle.bat"|Select-Object -First 1).FullName
 & $g --offline --console=plain build -PtrialQA -PformsQA
 if($LASTEXITCODE){throw 'HUD QA build failed'}
 $jar=(Get-Item run/build-forms-qa/libs/eclipseking-1.0.0.jar).FullName
 $battle=(Get-Item ../pvpbattle/build/libs/pvpbattle-1.2.2.jar).FullName
 Set-Location ../../..
 $tag=Get-Date -Format yyyyMMdd-HHmmss
 $root=(Get-Location).Path
 $modes=if($CompatOnly){@(2)}else{@(1,2)}
 foreach($mode in $modes){
  $out=Join-Path $root "tools/vfx/.work/eclipseking/hud-$tag/mode$mode"
  $sandbox=Join-Path $root "tools/vfx/.work/eclipseking/hud-client-$tag-$mode"
  $width=if($mode -eq 1){1280}else{1024}
  $height=if($mode -eq 1){720}else{768}
  $args2=@('tools/vfx/vfx_ingame_launch.py','--mod-jar',$jar,'--extra-mod',$battle,'--extra-jvm=-Dking.model=true','--extra-jvm=-Dking.hud=true','--graphics-mode',"$mode",'--width',"$width",'--height',"$height",'--sandbox',$sandbox,'--out',$out,'--timeout','215')
  if($CompatOnly){$args2+='--extra-jvm=-Dking.hudCompat=true'}
  foreach($pat in 'curios-forge*.jar','crescentbow*.jar','ftb-chunks*.jar','aureliacurios*.jar','playerstats*.jar'){$args2+=@('--extra-mod',(Get-Item "mods/$pat"|select -First 1).FullName)}
  & python -X utf8 @args2
  if($LASTEXITCODE){throw "HUD client failed: $out"}
  if($CompatOnly -and (@(Get-ChildItem -LiteralPath $out -Filter 'compat-*.png' -Recurse).Count -ne 2)){throw "Missing class/map captures"}
  if(!(Select-String -Path "$out/client_launch.log" -Pattern 'CROWN HUD COMPLETE 10/10') -or @(Get-ChildItem -LiteralPath $out -Filter 'hud-*.png' -Recurse).Count -ne 10){throw "Incomplete captures: $out"}
 }
 Write-Output "HUD GALLERY: $root/tools/vfx/.work/eclipseking/hud-$tag"
} finally {Pop-Location}