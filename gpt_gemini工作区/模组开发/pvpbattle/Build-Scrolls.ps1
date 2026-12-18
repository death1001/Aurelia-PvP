param([switch]$Offline)
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME/bin/javac.exe")) {
        throw 'Set JAVA_HOME to a full JDK 17 before building.'
    }
    $versionText = & "$env:JAVA_HOME/bin/javac.exe" -version
    if ("$versionText" -notmatch '^javac 17([.]|$)') { throw "Expected JDK 17; found $versionText" }
    $env:Path = "$env:JAVA_HOME/bin;$env:Path"
    if (Get-Command gradle -ErrorAction SilentlyContinue) { $gradle = (Get-Command gradle).Source }
    elseif (Test-Path '../battleblockguard/gradlew.bat') { $gradle = (Resolve-Path '../battleblockguard/gradlew.bat').Path }
    else {
        $cached = @(Get-ChildItem "$HOME/.gradle/wrapper/dists/gradle-8.8-bin/*/gradle-8.8/bin/gradle.bat" -ErrorAction SilentlyContinue)
        if (-not $cached.Count) { throw 'Install Gradle 8.8, or use the complete repository including the battleblockguard Gradle wrapper.' }
        $gradle = $cached[0].FullName
    }
    $flags = @('--console=plain', '--no-daemon')
    if ($Offline) { $flags += '--offline' }
    & $gradle @flags clean build
    if ($LASTEXITCODE -ne 0) { throw 'Forge build failed. No JAR was installed.' }
    $file = 'build/libs/pvpbattle-1.0.0.jar'
    $entries = @(& "$env:JAVA_HOME/bin/jar.exe" tf $file)
    if ($LASTEXITCODE -ne 0) { throw 'Missing or unreadable output JAR.' }
    foreach ($entry in @('pvp/pvpbattle/BattleScrolls.class','pvp/pvpbattle/ScrollLanding.class','pvp/pvpbattle/ScrollRules.class','pvp/pvpbattle/BattleManager.class','assets/pvpbattle/models/item/teleport_scroll.json','assets/pvpbattle/models/item/revival_scroll.json','assets/pvpbattle/lang/zh_cn.json','assets/pvpbattle/lang/en_us.json','pvp/pvpbattle/CombatScrolls.class','pvp/pvpbattle/VineParticles.class','pvp/pvpbattle/VineParticleClient.class','assets/pvpbattle/models/item/binding_scroll.json','assets/pvpbattle/models/item/demon_scroll.json','assets/pvpbattle/particles/violet_vine.json')) {
        if ($entries -notcontains $entry) { throw "Missing archive entry: $entry" }
    }
    Get-FileHash $file -Algorithm SHA256
    $loot = (Resolve-Path '../pvploot').Path
    & $gradle -p $loot @flags clean build
    if ($LASTEXITCODE -ne 0) { throw 'PvP loot build failed. No JAR was installed.' }
    $lootJar = Join-Path $loot 'build/libs/pvploot-1.0.0.jar'
    $lootEntries = @(& "$env:JAVA_HOME/bin/jar.exe" tf $lootJar)
    if ($LASTEXITCODE -ne 0 -or $lootEntries -notcontains 'pvp/pvploot/BonusScrollRoll.class' -or $lootEntries -notcontains 'pvp/pvploot/LootPoolManager.class') { throw 'Missing loot roll in output JAR.' }
    Get-FileHash $lootJar -Algorithm SHA256
    Write-Output 'Built both modules. No saves, installation folders or runtime JARs were touched.'
} finally { Pop-Location }
