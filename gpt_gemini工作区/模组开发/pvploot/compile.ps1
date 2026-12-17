$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    & $gradle --offline --console=plain clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
} finally {Pop-Location}
