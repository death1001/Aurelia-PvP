$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    if (-not $gradle) { throw "Gradle 8.8 not found in wrapper cache" }
    & $gradle --offline --console=plain clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
    $jarFile = "build/libs/crescentbow-3.0.0.jar"
    $entries = & "$env:JAVA_HOME\bin\jar.exe" tf $jarFile
    if ($entries -match "Showcase|BowChecks|MeshChecks|/test/") { throw "Test driver in production archive" }
    foreach ($req in @(
        'pvp/crescentbow/CrescentBowMod.class',
        'pvp/crescentbow/CrescentEngine.class',
        'pvp/crescentbow/CrescentArrowEntity.class',
        'pvp/crescentbow/client/CrescentKeys.class',
        'pvp/crescentbow/client/CrescentHud.class',
        'assets/crescentbow/models/item/crescent_bow.json',
        'pvp/crescentbow/client/LunarMotion.class',
        'pvp/crescentbow/client/MoonBow.class',
        'pvp/crescentbow/client/MoonRig.class',
        'pvp/crescentbow/client/CrescentArrowRenderer.class',
        'crescentbow.mixins.json',
        'pvp/crescentbow/client/mixin/EpicHook.class',
        'pvp/crescentbow/client/mixin/HumanoidHook.class',
        'pvp/crescentbow/client/SkyArt.class',
        'assets/crescentbow/sounds/summon.ogg',
        'pack.mcmeta'
    )) {
        if ($entries -notcontains $req) { throw "Missing expected JAR entry: $req" }
    }
    $old = '../../../mods/crescentbow-2.1.0.jar'
    if (Test-Path -LiteralPath $old) {
        $backup = New-Item -ItemType Directory -Path ("backups/" + (Get-Date -Format 'yyyyMMdd-HHmmss'))
        Move-Item -LiteralPath $old -Destination $backup.FullName
    }
    try {
        Copy-Item -LiteralPath $jarFile -Destination ../../../mods/ -Force
    } catch {
        if ($backup) {
            Move-Item -LiteralPath (Join-Path $backup.FullName 'crescentbow-2.1.0.jar') -Destination $old
        }
        throw
    }
    Get-FileHash ../../../mods/crescentbow-3.0.0.jar
} finally {
    Pop-Location
}
