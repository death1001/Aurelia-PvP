# Test-only capture. Ship only the output of verify.ps1.
$ErrorActionPreference='Stop'
Push-Location $PSScriptRoot
try {
    $g=(Get-Item "$HOME/.gradle/wrapper/dists/gradle-8.8-bin/*/gradle-8.8/bin/gradle.bat" | Select-Object -First 1).FullName
    & $g --offline clean build -PtrialQA -PformsQA
    if($LASTEXITCODE){throw 'QA build failed'}
    $out='tools/vfx/.work/eclipseking/gilt-'+(Get-Date -Format yyyyMMdd-HHmmss)
    $ek=(Resolve-Path run/build-forms-qa/libs/eclipseking-1.0.0.jar).Path
    Set-Location ../../..
    python -X utf8 tools/vfx/vfx_ingame_launch.py --mod-jar $ek --extra-mod (Get-Item mods/pvpbattle-1.2.2.jar).FullName --extra-mod (Get-Item mods/alexweapon*.jar).FullName --extra-mod (Get-Item mods/curios-forge*.jar).FullName --extra-mod (Get-Item mods/crescentbow*.jar).FullName --extra-mod (Get-Item mods/ftb-chunks*.jar).FullName --extra-mod (Get-Item mods/aureliacurios*.jar).FullName --extra-mod (Get-Item mods/playerstats*.jar).FullName --width 960 --height 540 --extra-jvm=-Dking.model=true --extra-jvm=-Dking.showcase=true --extra-jvm=-Dking.gilt=true --dual-graphics --extra-jvm=-Dking.bench=true --sandbox "$out-iso" --out $out --timeout 290
    if($LASTEXITCODE){throw "Launch failed $out"}
    foreach($mode in 'g1_fancy','g2_fabulous'){
        $log=Get-Content "$out/$mode/client_launch.log" -Encoding utf8
        if(!($log -match 'ART TURN TABLE COMPLETE 20') -or !($log -match 'GILT INPUT PASS') -or
           @(Get-ChildItem "$out/$mode/screenshots/plate-*.png").Count -ne 20 -or
           !(Test-Path "$out/$mode/frames.csv")){throw "Incomplete $mode"}
    }
    Write-Output "Inspect both sets of originals in $out"
} finally { Pop-Location }
