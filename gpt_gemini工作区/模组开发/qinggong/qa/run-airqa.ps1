param(
    [switch]$WithoutKing,
    [ValidateSet('1','2')] [string]$Graphics = '1',
    [string]$EvidenceLabel = (Get-Date -Format 'yyyyMMdd-HHmmss')
)
$ErrorActionPreference = 'Stop'
if ($EvidenceLabel -notmatch '^[A-Za-z0-9_-]+$') { throw 'Unsafe evidence label' }
$module = Split-Path -Parent $PSScriptRoot
$src = Split-Path -Parent $module
$instance = (Resolve-Path (Join-Path $module '..\..\..')).Path
$work = Join-Path $instance 'tools\vfx\.work'
$out = Join-Path $work ("qinggong-airqa-" + $EvidenceLabel)
if (Test-Path -LiteralPath $out) { throw 'QA evidence directory already exists; use a new label.' }
$qing = Join-Path $module 'build\libs\qinggong-1.1.0-airqa.jar'
$builds = @(
    (Join-Path $src 'joker\build\libs\joker-1.1.1.jar'),
    (Join-Path $src 'spiderman\build\libs\spiderman-1.2.1.jar'),
    (Join-Path $src 'classskills\build\libs\classskills-1.0.1.jar')
)
$argsList = @((Join-Path $instance 'tools\vfx\vfx_ingame_launch.py'), '--mod-jar', $qing, '--out', $out,
    '--replace-prefix','qinggong-','--replace-prefix','joker-','--replace-prefix','spiderman-',
    '--replace-prefix','classskills-','--replace-prefix','eclipseking-',
    '--timeout','140','--graphics-mode',$Graphics,'--extra-jvm=-Dairqa=true','--max-screenshots','2')
if (!$WithoutKing) {
    $builds += (Join-Path $src 'eclipseking\build\libs\eclipseking-1.0.2.jar')
    $argsList += '--extra-jvm=-Dairqa.king=true'
}
foreach ($prefix in 'puffish_skills','puffish_attributes','epic-fight','geckolib','aureliadodge','aureliacombathud','pvpbattle','curios','aureliacurios') {
    $found = @(Get-ChildItem -LiteralPath (Join-Path $instance 'mods') -Filter "$prefix-*.jar")
    if ($found.Count -ne 1) { throw "Expected exactly one formal dependency: $prefix" }
    $builds += $found[0].FullName
}
foreach ($path in $builds) {
    if (!(Test-Path -LiteralPath $path -PathType Leaf)) { throw "Missing candidate/dependency $path" }
    $argsList += @('--extra-mod', $path)
}
$tested = @($qing) + $builds | ForEach-Object { $f = Get-FileHash -LiteralPath $_ -Algorithm SHA256; [ordered]@{path=$f.Path;sha256=$f.Hash} }
Push-Location $instance
try {
    & python @argsList
    if ($LASTEXITCODE -ne 0) { throw "Central client failed ($LASTEXITCODE)" }
    $log = Join-Path $out 'client_launch.log'
    $passes = @(Select-String -LiteralPath $log -Pattern 'AIRQA_PASS ')
    if ((Select-String -LiteralPath $log -Pattern 'AIRQA_FAILED') -or !(Select-String -LiteralPath $log -Pattern 'AIRQA_COMPLETE ')) {
        throw "AirJump assertions did not complete ($($passes.Count) passed); inspect $log"
    }
    foreach ($f in $tested) {
        if ((Get-FileHash -LiteralPath $f.path -Algorithm SHA256).Hash -ne $f.sha256) { throw "Candidate changed during QA; rerun: $($f.path)" }
    }
    $manifest = [ordered]@{status='passed';graphics=$Graphics;king=(-not $WithoutKing);checks=$passes.Count;candidates=$tested}
    [IO.File]::WriteAllText((Join-Path $out 'candidate_hashes.json'),($manifest|ConvertTo-Json -Depth 5),[Text.UTF8Encoding]::new($false))
    Write-Host "AirJump real-client checks complete: $($passes.Count)"
} finally { Pop-Location }