$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    & $gradle --offline --console=plain "-Dnet.minecraftforge.gradle.check.certs=false" clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
    $file = "build/libs/pvpbattle-1.1.0.jar"
    $entries = & "$env:JAVA_HOME\bin\jar.exe" tf $file
    if ($entries -notcontains 'pvp/pvpbattle/PvpBattleMod.class' -or $entries -notcontains 'pvp/pvpbattle/PvpBattleClient.class' -or $entries -notcontains 'pack.mcmeta') {
        throw "Unexpected JAR contents"
    }
    Copy-Item -LiteralPath $file -Destination ../../../mods/ -Force
    Get-FileHash ../../../mods/pvpbattle-1.1.0.jar
} finally {
    Pop-Location
}
