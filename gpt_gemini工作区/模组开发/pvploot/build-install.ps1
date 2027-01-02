$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    & $gradle --offline --console=plain clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
    $file = "build/libs/pvploot-1.1.0.jar"
    $entries = & "$env:JAVA_HOME\bin\jar.exe" tf $file
    if ($entries -notcontains 'pvp/pvploot/PvpLootMod.class' -or $entries -notcontains 'pvp/pvploot/PvpLootClient.class' -or $entries -notcontains 'pack.mcmeta') {
        throw "Unexpected JAR contents"
    }
    if ($entries -contains 'pvp/pvploot/ReconCompassProbe.class' -or $entries -contains 'pvp/pvploot/qa/PairLootProbe.class') {
        throw "Refusing a QA-instrumented JAR in the formal instance"
    }
    $mods = (Resolve-Path '../../../mods').Path
    Copy-Item -LiteralPath $file -Destination (Join-Path $mods 'pvploot-1.1.0.jar') -Force
    if ((Get-FileHash $file).Hash -ne (Get-FileHash (Join-Path $mods 'pvploot-1.1.0.jar')).Hash) { throw "JAR install verification failed" }
    $old = Join-Path $mods 'pvploot-1.0.1.jar'
    if (Test-Path -LiteralPath $old -PathType Leaf) {
        $backup = Join-Path $mods ('pvploot-1.0.1.jar.' + (Get-FileHash -LiteralPath $old).Hash.Substring(0,12) + '.disabled')
        if (-not (Test-Path -LiteralPath $backup)) { Move-Item -LiteralPath $old -Destination $backup }
        elseif ((Get-FileHash -LiteralPath $old).Hash -eq (Get-FileHash -LiteralPath $backup).Hash) { Remove-Item -LiteralPath $old }
        else { throw "Existing backup differs; resolve conflicting active 1.0.1 manually" }
    }
    Get-FileHash ../../../mods/pvploot-1.1.0.jar
} finally {
    Pop-Location
}
