$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    if (-not $gradle) { throw "Gradle 8.8 not found in wrapper cache" }
    & $gradle --offline --console=plain clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
    $jarFile = "build/libs/starbolt-1.0.0.jar"
    $entries = & "$env:JAVA_HOME\bin\jar.exe" tf $jarFile
    foreach ($req in @(
        'pvp/starbolt/StarboltMod.class',
        'pvp/starbolt/client/StarboltKeys.class',
        'pvp/starbolt/client/StarboltVfxRenderer.class',
        'assets/starbolt/models/item/starbolt_crossbow.json',
        'pack.mcmeta'
    )) {
        if ($entries -notcontains $req) { throw "Missing expected JAR entry: $req" }
    }
    Copy-Item -LiteralPath $jarFile -Destination ../../../mods/ -Force
    Get-FileHash ../../../mods/starbolt-1.0.0.jar
} finally {
    Pop-Location
}
