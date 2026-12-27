# Opt-in isolated server mechanics test, never installs a test driver.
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
    $out='tools/vfx/.work/eclipseking/raid-'+(Get-Date -Format yyyyMMdd-HHmmss)
    # No PNG is requested. The launcher returns 1 for an otherwise successful run without PNGs.
    $result=python tools/vfx/vfx_ingame_launch.py --mod-jar $jar --extra-mod (Get-Item mods/curios-forge*.jar).FullName --extra-mod $battle --extra-mod (Get-Item mods/crescentbow*.jar).FullName --extra-jvm=-Dking.raid=true --extra-mod (Get-Item mods/ftb-chunks*.jar).FullName --extra-mod (Get-Item mods/aureliacurios*.jar).FullName --extra-mod (Get-Item mods/playerstats*.jar).FullName --out $out --timeout 200 | Tee-Object -Variable launch
    $rc=$LASTEXITCODE
    $result
    $log=Get-Content "$out/client_launch.log" -Encoding utf8
    if ($rc -notin 0,1 -or !($launch -match 'Client exited with code 0;') -or
        !($log -match 'RAID COMPLETE') -or ($log -match 'RAID FAILED')) { throw "Check $out" }
    Write-Output "PASS $out"
} finally {
    Pop-Location
    & "$PSScriptRoot/verify.ps1"
}
