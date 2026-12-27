# Only isolated QA copies; never edits the production mods directory or a playable save.
param([switch]$Single)
$ErrorActionPreference='Stop'
Push-Location $PSScriptRoot
try {
    $env:JAVA_HOME='D:\我的世界\Java\java17'
    $g=(Get-Item "$HOME/.gradle/wrapper/dists/gradle-8.8-bin/*/gradle-8.8/bin/gradle.bat"|Select-Object -First 1).FullName
    # Optional Windows trust/proxy bridge, without disabling certificate verification.
    $netArgs=@()
    if($env:ECLIPSE_USE_SYSTEM_TLS -eq '1'){
        $netArgs+=@('-Djavax.net.ssl.trustStoreType=Windows-ROOT','-Djavax.net.ssl.trustStore=NONE')
        $uri=[uri]'https://maven.minecraftforge.net/';$proxy=[net.WebRequest]::GetSystemWebProxy().GetProxy($uri)
        if($proxy -and $proxy.Host -ne $uri.Host){$netArgs+=@("-Dhttps.proxyHost=$($proxy.Host)","-Dhttps.proxyPort=$($proxy.Port)")}
    }
    & $g @netArgs --offline --console=plain clean build -PtrialQA -PformsQA
    if($LASTEXITCODE){throw 'Instrumented build failed'}
    $jar=(Get-Item run/build-forms-qa/libs/eclipseking-1.0.0.jar).FullName
    $battle=(Get-Item ../pvpbattle/build/libs/pvpbattle-1.2.2.jar).FullName
    Set-Location ../../..
    $root=(Get-Location).Path
    $tag=Get-Date -Format yyyyMMdd-HHmmss
    $out=Join-Path $root "tools/vfx/.work/eclipseking/ultimate-$tag"
    $sandbox=Join-Path $root "tools/vfx/.work/eclipseking/ultimate-client-$tag"
    Write-Output "STAGE09 ARTIFACTS: $out"
    $params=@('tools/vfx/vfx_ingame_launch.py','--mod-jar',$jar,'--extra-mod',$battle,'--extra-jvm=-Dking.model=true','--extra-jvm=-Dking.ultimate=true','--sandbox',$sandbox,'--out',$out,'--timeout','300')
    foreach($pattern in 'curios-forge*.jar','crescentbow*.jar','ftb-chunks*.jar','aureliacurios*.jar','playerstats*.jar'){
        $params+=@('--extra-mod',(Get-Item "mods/$pattern" | Select-Object -First 1).FullName)
    }
    if($Single){$params+=@('--graphics-mode','1')}else{$params+='--dual-graphics'}
    & python -X utf8 @params
    if($LASTEXITCODE){throw 'Client failed'}
    $logs=@(Get-ChildItem -Recurse -LiteralPath $out -Filter client_launch.log)
    if($logs.Count -ne $(if($Single){1}else{2})){throw 'Missing graphics mode'}
    foreach($l in $logs){
        if(!(Select-String -LiteralPath $l.FullName -Pattern 'ULTIMATE COMPLETE live=.+ replay=140') -or (Select-String -LiteralPath $l.FullName -Pattern 'ULTIMATE FAILED')){throw "Incomplete: $l"}
        $files=@(Get-ChildItem -Path $l.DirectoryName -Recurse -Filter 'ultimate-audit-*.png')
        if($files.Count -ne 140){throw "Missing captures ($($files.Count)/140) in $($l.DirectoryName)"}
    }
} finally {Pop-Location}
