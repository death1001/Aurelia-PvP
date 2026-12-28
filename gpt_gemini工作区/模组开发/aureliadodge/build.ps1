$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
  if (-not $env:JAVA_HOME) { throw 'Set JAVA_HOME to JDK 17 before building.' }
  $java = Join-Path $env:JAVA_HOME 'bin/java.exe'
  & $java -version
  $gradle = (Get-Item "$HOME/.gradle/wrapper/dists/gradle-8.8-bin/*/gradle-8.8/bin/gradle.bat" | Select-Object -First 1).FullName
  if (-not $gradle) { throw 'Gradle 8.8 cache missing.' }
  & $gradle --offline --console=plain clean build
  if ($LASTEXITCODE -ne 0) { throw 'Build failed.' }
  $artifact = Join-Path $PSScriptRoot 'build/libs/aureliadodge-1.1.0.jar'
  & (Join-Path $env:JAVA_HOME 'bin/jar.exe') tf $artifact | ForEach-Object { if ($_ -match 'Probe') { throw "QA class in distribution: $_" } }
  Get-FileHash -Algorithm SHA256 $artifact
} finally { Pop-Location }
