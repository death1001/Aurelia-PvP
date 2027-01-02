$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    & $gradle --offline --console=plain "-Dnet.minecraftforge.gradle.check.certs=false" clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
    $match = [regex]::Match((Get-Content -LiteralPath build.gradle -Raw), "(?m)^version\s*=\s*'([0-9.]+)'")
    if (!$match.Success) { throw 'PvPBattle module version not found' }
    $jarName = 'pvpbattle-' + $match.Groups[1].Value + '.jar'
    $file = Join-Path 'build/libs' $jarName
    $entries = & "$env:JAVA_HOME\bin\jar.exe" tf $file
    if ($entries -contains 'pvp/pvpbattle/HuntHudWitness.class') { throw 'Refusing to install the test artifact' }
    if ($entries -notcontains 'pvp/pvpbattle/PvpBattleMod.class' -or $entries -notcontains 'pvp/pvpbattle/PvpBattleClient.class' -or $entries -notcontains 'pack.mcmeta') {
        throw "Unexpected JAR contents"
    }
    if (Get-ChildItem ../../../mods -Filter 'pvpbattle-*.jar' | Where-Object Name -ne $jarName) {
        throw "Back up the previous PvPBattle jar outside mods before installing $jarName."
    }
    Copy-Item -LiteralPath $file -Destination ../../../mods/ -Force
    Get-FileHash -LiteralPath (Join-Path '../../../mods' $jarName)
} finally {
    Pop-Location
}


