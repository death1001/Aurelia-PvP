$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME = 'D:\我的世界\Java\java17'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $gradle = (Get-Item "$HOME\.gradle\wrapper\dists\gradle-8.8-bin\*\gradle-8.8\bin\gradle.bat" | Select-Object -First 1).FullName
    & $gradle --offline --console=plain clean build
    if ($LASTEXITCODE -ne 0) { throw "ForgeGradle build failed" }
    $file = "build/libs/white_night-2.0.0.jar"
    python ../../../tools/vfx/white_night/verify_release.py
    if ($LASTEXITCODE -ne 0) { throw "Release differs from reviewed showcase, or includes tests." }
    $mods = (Resolve-Path ../../../mods).Path
    $previous = Join-Path $mods 'white_night-1.0.0.jar'
    $dest = Join-Path $mods 'white_night-2.0.0.jar'
    $backup = New-Item -ItemType Directory -Path ("../../../backups/WhiteNight-" + (Get-Date -Format 'yyyyMMdd-HHmmss'))
    foreach ($path in @($previous,$dest)) {
        if (Test-Path -LiteralPath $path) {
            $copy = Copy-Item -LiteralPath $path -Destination $backup.FullName -PassThru
            if ((Get-FileHash $path).Hash -ne (Get-FileHash $copy.FullName).Hash) {throw "Backup mismatch"}
        }
    }
    $cfg=(Resolve-Path ../../../config/white_night-common.toml).Path
    Copy-Item -LiteralPath $cfg -Destination $backup.FullName
    $contents=[IO.File]::ReadAllText($cfg)
    $updated=$contents -replace '(?m)^(\s*hpThreshold = )0\.4(?=\r?$)', '${1}0.5'
    $updated=$updated -replace '(?m)^(\s*triggerRange = )14\.0(?=\r?$)', '${1}17.0'
    $updated=$updated -replace '(?m)^(\s*triggerRange = )16\.0(?=\r?$)', '${1}21.0'
    $updated=$updated -replace '(?m)^(\s*triggerRange = )20\.0(?=\r?$)', '${1}24.0'
    Copy-Item -LiteralPath $file -Destination $dest -Force
    if ((Get-FileHash $file).Hash -ne (Get-FileHash $dest).Hash) { throw "Install mismatch" }
    if ($contents -ne $updated) { [IO.File]::WriteAllText($cfg,$updated,[Text.UTF8Encoding]::new($false)) }
    if (Test-Path -LiteralPath $previous) {
        Move-Item -LiteralPath $previous -Destination (Join-Path $backup.FullName "original-1.0.0.jar.disabled")
    }
    Write-Output $backup.FullName
    Get-FileHash $dest
} finally {
    Pop-Location
}
