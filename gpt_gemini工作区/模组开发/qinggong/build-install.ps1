$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    & $gradle --offline --console=plain clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
    $file = "build/libs/qinggong-1.1.0.jar"
    $entries = & "$env:JAVA_HOME\bin\jar.exe" tf $file
    if ($entries -contains 'pvp/Probe.class' -or $entries -contains 'pvp/AirJumpQa.class' -or $entries -notcontains 'pvp/ClientJump.class' -or $entries -notcontains 'pack.mcmeta') { throw "Unexpected JAR contents" }
    Get-FileHash $file
    Write-Host "Candidate only: coordinate tested Qinggong/Joker/Spiderman/King release as a group. Formal mods untouched."
} finally {
    Pop-Location
}
