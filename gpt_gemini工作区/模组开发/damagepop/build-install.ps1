$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    & $gradle --offline --console=plain clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
    $file = "build/libs/damagepop-1.0.0.jar"
    $entries = & "$env:JAVA_HOME\bin\jar.exe" tf $file
    $required = @(
        'pvp/damagepop/DamagePopMod.class',
        'pvp/damagepop/DamagePopConfig.class',
        'pvp/damagepop/DamageKind.class',
        'pvp/damagepop/DamagePopNetwork.class',
        'pvp/damagepop/DamageTrackerEvents.class',
        'pvp/damagepop/DamagePopClient.class',
        'pvp/damagepop/DamagePopRenderer.class',
        'pvp/damagepop/DamageFeedOverlay.class',
        'META-INF/mods.toml',
        'pack.mcmeta',
        'assets/damagepop/lang/zh_cn.json',
        'assets/damagepop/lang/en_us.json'
    )
    foreach ($req in $required) {
        if ($entries -notcontains $req) {
            throw "Missing required JAR entry: $req"
        }
    }
    $forbidden = $entries | Where-Object { $_ -match 'Showcase|Test' }
    if ($forbidden) {
        throw "Forbidden test/showcase classes found in release JAR: $($forbidden -join ', ')"
    }
    Copy-Item -LiteralPath $file -Destination ../../../mods/ -Force
    Get-FileHash ../../../mods/damagepop-1.0.0.jar
} finally {
    Pop-Location
}
