# Run from this project. Does not install the artifact or modify any production save.
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $javaHome = $env:JAVA_HOME
    if (!$javaHome) { $javaHome = 'D:\我的世界\Java\java17' }
    $env:JAVA_HOME = $javaHome
    $gradle = (Get-Item "$HOME/.gradle/wrapper/dists/gradle-8.8-bin/*/gradle-8.8/bin/gradle.bat" | Select-Object -First 1).FullName
    # Optional Windows trust/proxy bridge, without disabling certificate verification.
    $netArgs=@()
    if($env:ECLIPSE_USE_SYSTEM_TLS -eq '1'){
        $netArgs+=@('-Djavax.net.ssl.trustStoreType=Windows-ROOT','-Djavax.net.ssl.trustStore=NONE')
        $uri=[uri]'https://maven.minecraftforge.net/';$proxy=[net.WebRequest]::GetSystemWebProxy().GetProxy($uri)
        if($proxy -and $proxy.Host -ne $uri.Host){$netArgs+=@("-Dhttps.proxyHost=$($proxy.Host)","-Dhttps.proxyPort=$($proxy.Port)")}
    }
    & $gradle @netArgs --offline --console=plain clean build runGameTestServer 2>&1 | Tee-Object -FilePath verify.log
    if ($LASTEXITCODE -ne 0) { throw 'Gradle failed' }
    if (!(Select-String -Path verify.log -Pattern 'All (5[2-9]|[6-9][0-9]|[1-9][0-9]{2,}) required tests passed')) { throw 'Expected at least fifty-two Forge tests' }
    $jar = Get-Item build/libs/eclipseking-1.0.0.jar
    $entries = & "$javaHome/bin/jar.exe" tf $jar.FullName
    if ($LASTEXITCODE -ne 0 -or $entries -notcontains 'pvp/eclipseking/EclipseKing.class' -or
        $entries -notcontains 'assets/eclipseking/textures/gui/regalia_atlas.png' -or $entries -notcontains 'pvp/eclipseking/HudChannel.class' -or $entries -notcontains 'assets/eclipseking/textures/fx/eclipse_disc3.png' -or $entries -notcontains 'assets/eclipseking/textures/entity/eclipse_form2_glow.png' -or $entries -notcontains 'eclipseking.mixins.json' -or
        $entries -notcontains 'assets/eclipseking/models/item/red_meridian.obj' -or
        $entries -notcontains 'assets/eclipseking/models/item/red_meridian.mtl' -or
        $entries -notcontains 'assets/eclipseking/geo/eclipse_king.geo.json' -or
        $entries -notcontains 'pvp/eclipseking/RoyalSkills.class' -or $entries -notcontains 'assets/eclipseking/textures/fx/royal_solid.png' -or $entries -notcontains 'data/eclipseking/damage_type/domain_burn.json' -or $entries -notcontains 'pvp/eclipseking/Halberd.class' -or $entries -notcontains 'pvp/eclipseking/client/HalberdKeys.class' -or
        $entries -notcontains 'assets/eclipseking/textures/fx/lion_ward.png' -or $entries -notcontains 'assets/eclipseking/textures/fx/halberd_edge.png' -or
        ($entries -match 'QA|Checks|HudQA|HudChecks|RaidQA|ModelQA|MeleeQA|MeleeChecks|UltimateQA|TotalityChecks|FormQA|FormChecks|RoyalQA|RoyalChecks|TrialQA|TrialChecks|gameteststructures|^data/pvp_skills/|^data/eclipseking/curios/')) {
        throw 'Invalid or instrumented artifact'
    }
    Get-FileHash -Algorithm SHA256 $jar.FullName | Format-List
} finally {
    Pop-Location
}
