# Run from this project. Does not install the artifact or modify any production save.
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $javaHome = $env:JAVA_HOME
    if (!$javaHome) { $javaHome = 'D:\我的世界\Java\java17' }
    $env:JAVA_HOME = $javaHome
    $gradle = (Get-Item "$HOME/.gradle/wrapper/dists/gradle-8.8-bin/*/gradle-8.8/bin/gradle.bat" | Select-Object -First 1).FullName
    & $gradle --offline --console=plain clean build runGameTestServer 2>&1 | Tee-Object -FilePath verify.log
    if ($LASTEXITCODE -ne 0) { throw 'Gradle failed' }
    if (!(Select-String -Path verify.log -Pattern 'All ([5-9]|[1-9][0-9]+) required tests passed')) { throw 'Expected at least five Forge tests' }
    $jar = Get-Item build/libs/eclipseking-0.4.0.jar
    $entries = & "$javaHome/bin/jar.exe" tf $jar.FullName
    if ($LASTEXITCODE -ne 0 -or $entries -notcontains 'pvp/eclipseking/EclipseKing.class' -or
        $entries -notcontains 'eclipseking.mixins.json' -or
        $entries -notcontains 'assets/eclipseking/models/item/red_meridian.obj' -or
        $entries -notcontains 'assets/eclipseking/models/item/red_meridian.mtl' -or
        $entries -notcontains 'assets/eclipseking/geo/eclipse_king.geo.json' -or
        ($entries -match 'RaidQA|ModelQA|TrialQA|TrialChecks|gameteststructures|^data/pvp_skills/|^data/eclipseking/curios/')) {
        throw 'Invalid or instrumented artifact'
    }
    Get-FileHash -Algorithm SHA256 $jar.FullName | Format-List
} finally {
    Pop-Location
}
