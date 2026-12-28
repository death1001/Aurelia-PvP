param([string]$Instance)
$ErrorActionPreference='Stop';$h=$PSScriptRoot;$java='D:\我的世界\Java\java17\bin';$mc=(Resolve-Path "$Instance/../..").Path
$srg=(Get-Item "$HOME/.gradle/caches/forge_gradle/minecraft_user_repo/net/minecraftforge/forge/1.20.1-47.4.10/*-srg.jar").FullName
$cp=@($srg,(Get-Item "$Instance/mods/tacz-forge*.jar").FullName)
$libs=(Get-Content -Raw -Encoding UTF8 (Join-Path $Instance ((Split-Path $Instance -Leaf)+'.json')) |ConvertFrom-Json).libraries
foreach($lib in $libs){if($lib.downloads.artifact.path){$p=Join-Path "$mc/libraries" $lib.downloads.artifact.path;if(Test-Path -LiteralPath $p){$cp+=$p}}}
$cp+=(Get-ChildItem "$mc/libraries/net/minecraftforge/forge/1.20.1-47.4.10/*universal.jar","$mc/libraries/org/spongepowered/mixin/0.8.5/*.jar","$mc/libraries/net/minecraftforge/javafmllanguage/1.20.1-47.4.10/*.jar").FullName
New-Item -ItemType Directory -Force "$h/classes"|Out-Null
$argsfile="$h/compile.args"
[IO.File]::WriteAllText($argsfile,('-encoding UTF-8 --release 17 -proc:none -cp "'+($cp -join ';').Replace('\','/') +'" -d "'+("$h/classes" -replace '\\','/')+'" "'+("$h/Probe.java" -replace '\\','/')+'" "'+("$h/CountMixin.java" -replace '\\','/')+'"'),[Text.UTF8Encoding]::new($false))
& "$java/javac.exe" "-J-Dfile.encoding=UTF-8" "@$argsfile"
if($LASTEXITCODE -ne 0){throw 'probe compilation failed'}
& "$java/jar.exe" --create --file "$h/input-qa.jar" --manifest "$h/qa-manifest.txt" -C "$h/classes" . -C "$h/resources" . -C $h qa.mixins.json
