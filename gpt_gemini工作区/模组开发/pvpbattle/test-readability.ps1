$ErrorActionPreference='Stop'
$mod=$PSScriptRoot
$javac=(Get-Command javac -ErrorAction Stop).Source
$java=Join-Path (Split-Path -Parent $javac) 'java.exe'
$outPath=Join-Path ([IO.Path]::GetTempPath()) ('pvpbattle-readability-'+[Guid]::NewGuid().ToString('N'))
$dir=New-Item -ItemType Directory -Path $outPath
try {
    $prod=Join-Path $mod 'src/main/java/pvp/pvpbattle'
    & $javac --release 17 -encoding UTF-8 -d $dir.FullName "$prod/RecapBook.java" "$prod/HitFrames.java" "$prod/DangerSpec.java" "$mod/src/readabilityTest/java/pvp/pvpbattle/ReadabilityTest.java"
    if($LASTEXITCODE -ne 0){throw "javac failed: $LASTEXITCODE"}
    & $java -cp $dir.FullName pvp.pvpbattle.ReadabilityTest
    if($LASTEXITCODE -ne 0){throw "Readability test failed: $LASTEXITCODE"}
} finally {
    $target=(Resolve-Path -LiteralPath $dir.FullName).Path
    if ($target -cne [IO.Path]::GetFullPath($outPath) -or [IO.Path]::GetDirectoryName($target) -ine [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd('\')){throw "Unexpected cleanup path"}
    Remove-Item -LiteralPath $target -Recurse -Force
}
