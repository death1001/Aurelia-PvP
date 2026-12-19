$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    if (-not $gradle) { throw "Gradle 8.8 not found in wrapper cache" }
    & $gradle --offline --console=plain clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
    $jarFile = "build/libs/geminiitems-1.0.0.jar"
    $entries = & "$env:JAVA_HOME\bin\jar.exe" tf $jarFile
    foreach ($req in @(
        'pvp/geminiitems/GeminiItemsMod.class',
        'pvp/geminiitems/PillItem.class',
        'pvp/geminiitems/PillRules.class',
        'pvp/geminiitems/PillEffects.class',
        'pvp/geminiitems/PillEvents.class',
        'pvp/geminiitems/BattleResetBridge.class',
        'assets/geminiitems/models/item/pill.json',
        'assets/geminiitems/textures/item/pill.png',
        'assets/geminiitems/lang/zh_cn.json',
        'assets/geminiitems/lang/en_us.json',
        'pack.mcmeta'
    )) {
        if ($entries -notcontains $req) { throw "Missing expected JAR entry: $req" }
    }
    Copy-Item -LiteralPath $jarFile -Destination ../../../mods/ -Force
    Get-FileHash ../../../mods/geminiitems-1.0.0.jar
} finally {
    Pop-Location
}
