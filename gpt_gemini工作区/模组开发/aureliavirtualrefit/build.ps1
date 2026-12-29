param([Parameter(Mandatory=$true)][string]$Instance)
$ErrorActionPreference='Stop'
$here=$PSScriptRoot
$mc=(Resolve-Path (Join-Path $Instance '../..')).Path
$jdk='D:\我的世界\Java\java17\bin'
$srg=(Get-Item (Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle/minecraft_user_repo/net/minecraftforge/forge/1.20.1-47.4.10/forge-1.20.1-47.4.10-srg.jar')).FullName
$cp=@($srg,(Get-Item "$Instance/mods/tacz-forge-1.20.1-1.2.0-hotfix2.jar").FullName,(Get-Item "$Instance/mods/epic-fight-20.14.17-mc1.20.1-forge.jar").FullName)
foreach($f in @('org/spongepowered/mixin/0.8.5/mixin-0.8.5.jar','net/minecraftforge/javafmllanguage/1.20.1-47.4.10/javafmllanguage-1.20.1-47.4.10.jar','net/minecraftforge/fmlcore/1.20.1-47.4.10/fmlcore-1.20.1-47.4.10.jar','net/minecraftforge/forge/1.20.1-47.4.10/forge-1.20.1-47.4.10-universal.jar')){ $cp+=(Get-Item (Join-Path "$mc/libraries" $f)).FullName}
$cp+=(Get-Item "$mc/libraries/net/minecraftforge/eventbus/6.0.5/eventbus-6.0.5.jar").FullName; $cp+=(Get-Item "$mc/libraries/io/netty/netty-buffer/4.1.82.Final/netty-buffer-4.1.82.Final.jar").FullName; $cp+=(Get-Item "$mc/libraries/io/netty/netty-common/4.1.82.Final/netty-common-4.1.82.Final.jar").FullName; $cp+=(Get-Item "$mc/libraries/com/mojang/brigadier/1.1.8/brigadier-1.1.8.jar").FullName; $cp+=(Get-ChildItem "$mc/libraries/com/electronwill/night-config" -Recurse -Filter *.jar).FullName; $j=(Get-ChildItem "$here/src" -Filter *.java).FullName
New-Item -ItemType Directory -Path "$here/classes" -Force|Out-Null
& "$jdk/javac.exe" -encoding UTF-8 --release 17 -proc:none -cp ($cp -join ';') -d "$here/classes" $j
if($LASTEXITCODE -ne 0){throw 'Compiling failed'}
& "$jdk/jar.exe" --create --file "$here/aurelia-virtual-refit-1.1.0.jar" --manifest "$here/manifest.txt" -C "$here/classes" . -C "$here/res" .
if($LASTEXITCODE -ne 0){throw 'Packaging failed'}
Get-FileHash "$here/aurelia-virtual-refit-1.1.0.jar" | Format-List
