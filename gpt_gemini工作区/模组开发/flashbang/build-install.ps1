$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    # 1. If custom_variants/ contains paired PNG+MP3/OGG/WAV files, auto-convert & import them.
    $python = (Get-Command python -ErrorAction SilentlyContinue).Source
    if ($python -and (Test-Path "import_variants.py")) {
        & $python "import_variants.py"
        if ($LASTEXITCODE -ne 0) { throw "import_variants.py failed" }
    }

    # 2. Build with cached Gradle 8.8 + JDK 17
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    if (-not $gradle) { throw "Gradle 8.8 not found in wrapper cache" }
    & $gradle --offline --console=plain clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }

    # 3. Verify key JAR entries
    $jarFile = "build/libs/flashbang-1.0.0.jar"
    $entries = & "$env:JAVA_HOME\bin\jar.exe" tf $jarFile
    foreach ($req in @(
        'pvp/flashbang/FlashbangMod.class',
        'pvp/flashbang/FlashbangItem.class',
        'pvp/flashbang/FlashbangEntity.class',
        'pvp/flashbang/FlashbangExplosion.class',
        'pvp/flashbang/FlashbangMath.class',
        'pvp/flashbang/FlashbangConfig.class',
        'pvp/flashbang/FlashbangSounds.class',
        'pvp/flashbang/FlashbangVariants.class',
        'pvp/flashbang/FlashbangNetwork.class',
        'pvp/flashbang/FlashEffectS2CPacket.class',
        'pvp/flashbang/client/FlashbangClient.class',
        'pvp/flashbang/client/FlashOverlayState.class',
        'pvp/flashbang/client/FlashOverlayRenderer.class',
        'assets/flashbang/models/item/flashbang.json',
        'assets/flashbang/textures/item/flashbang.png',
        'assets/flashbang/textures/overlay/variant_0.png',
        'assets/flashbang/sounds/bounce.ogg',
        'assets/flashbang/sounds/detonate.ogg',
        'assets/flashbang/sounds/variant_0.ogg',
        'assets/flashbang/sounds.json',
        'assets/flashbang/variants.json',
        'assets/flashbang/lang/zh_cn.json',
        'assets/flashbang/lang/en_us.json',
        'pack.mcmeta'
    )) {
        if ($entries -notcontains $req) { throw "Missing expected JAR entry: $req" }
    }

    # 4. Install to mods/
    Copy-Item -LiteralPath $jarFile -Destination ../../../mods/ -Force
    Get-FileHash ../../../mods/flashbang-1.0.0.jar
} finally {
    Pop-Location
}
