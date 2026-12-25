$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    .\gradlew.bat --offline --no-daemon --console=plain clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
    $file = "build/libs/hulk-1.0.0.jar"
    $entries = & "$env:JAVA_HOME\bin\jar.exe" tf $file
    if ($entries -notcontains 'pvp/hulk/HulkMod.class' -or $entries -notcontains 'assets/hulk/geo/entity/hulk.geo.json') {
        throw "Unexpected JAR contents"
    }
    Copy-Item -LiteralPath $file -Destination ../../../mods/ -Force
    Get-FileHash ../../../mods/hulk-1.0.0.jar
} finally {
    Pop-Location
}
