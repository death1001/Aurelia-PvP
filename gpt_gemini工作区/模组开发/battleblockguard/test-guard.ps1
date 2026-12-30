$ErrorActionPreference='Stop'
$d=Join-Path ([IO.Path]::GetTempPath()) ('guard-rules-'+[Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $d|Out-Null
try {
 & 'D:\我的世界\Java\java17\bin\javac.exe' --release 17 -encoding UTF-8 -d $d "$PSScriptRoot/src/main/java/battleblockguard/GuardRules.java" "$PSScriptRoot/src/guardTest/java/battleblockguard/GuardRulesTest.java"
 if($LASTEXITCODE -ne 0){throw 'compile failed'}
 & 'D:\我的世界\Java\java17\bin\java.exe' -cp $d battleblockguard.GuardRulesTest
 if($LASTEXITCODE -ne 0){throw 'guard rules failed'}
} finally {
 $resolved=(Resolve-Path -LiteralPath $d).Path
 if($resolved -ne [IO.Path]::GetFullPath($d) -or [IO.Path]::GetDirectoryName($resolved) -ne [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd('\')){throw 'cleanup path mismatch'}
 Remove-Item -LiteralPath $resolved -Recurse -Force
}
