# Opt-in isolated dual graphics coronation test, never installs a test driver.
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $g=(Get-Item "$HOME/.gradle/wrapper/dists/gradle-8.8-bin/*/gradle-8.8/bin/gradle.bat" | Select-Object -First 1).FullName
    & $g -p ../pvpbattle --offline clean build
    if ($LASTEXITCODE) { throw 'Battle build failed' }
    $battle=(Get-Item ../pvpbattle/build/libs/pvpbattle-1.2.2.jar).FullName
    & $g --offline clean build -PtrialQA -PformsQA
    if ($LASTEXITCODE) { throw 'QA build failed' }
    $jar=(Get-Item run/build-forms-qa/libs/eclipseking-1.0.0.jar).FullName
    Set-Location ../../..
    $out='tools/vfx/.work/eclipseking/crown-'+(Get-Date -Format yyyyMMdd-HHmmss)
    $result=python tools/vfx/vfx_ingame_launch.py --mod-jar $jar --extra-mod (Get-Item mods/curios-forge*.jar).FullName --extra-mod $battle --extra-mod (Get-Item mods/crescentbow*.jar).FullName --extra-jvm=-Dking.crown=true --extra-jvm=-Dking.pressure=true --dual-graphics --extra-mod (Get-Item mods/ftb-chunks*.jar).FullName --extra-mod (Get-Item mods/aureliacurios*.jar).FullName --extra-mod (Get-Item mods/playerstats*.jar).FullName --out $out --timeout 320 | Tee-Object -Variable launch
    $rc=$LASTEXITCODE
    $result
    if ($rc) { throw "Check $out" }
    foreach ($mode in 'g1_fancy','g2_fabulous') {
        $log=Get-Content "$out/$mode/client_launch.log" -Encoding utf8
        if (!($log -match 'CROWN COMPLETE') -or ($log -match 'CROWN FAILED')) { throw "Check $out/$mode" }
        foreach ($t in 62,76,99,118,137,158,176,192,231,279,344) {
            if (!(Test-Path "$out/$mode/screenshots/ritual-$t.png")) { throw "Missing $mode frame $t" }
        }
    }
    Write-Output "Review both sets of originals in $out"
} finally {
    Pop-Location
    & "$PSScriptRoot/verify.ps1"
}
