[CmdletBinding()]
param([ValidateSet(1,2)][int]$Quality=1,[switch]$Extended)
$ErrorActionPreference = "Stop"
$module = (Resolve-Path "$PSScriptRoot/..").Path
$instance = (Resolve-Path "$module/../../..").Path
$qaJars = @(Get-ChildItem -LiteralPath "$module/build/libs" -File | Where-Object Name -like "*-qa.jar")
if ($qaJars.Count -ne 1) { throw "First build the opt-in QA variant: gradlew.bat --offline -PhudQA jar" }
$jar = $qaJars[0].FullName
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead($jar)
try { if (!$zip.GetEntry("pvp/hud/client/MorpherModeWitness.class")) {throw "Missing QA witness"} } finally {$zip.Dispose()}
$out = Join-Path $module ("qa/morpher-test-{0}-{1}" -f $Quality,[guid]::NewGuid().ToString("N"))
$argv = @("-B","$instance/tools/vfx/vfx_ingame_launch.py","--mod-jar",$jar,"--out",$out,
          "--world","morpher_mode_qa","--graphics-mode","$Quality","--width","960","--height","540",
          "--render-distance","4","--max-screenshots","4","--evidence-mib","12","--timeout","235",
          "--extra-jvm=-Daurelia.morphqa=true","--replace-prefix","photon-",
          "--reason","Actual held-morpher mode, HUD and input checks in a single tiny flat client")
if ($Extended) {$argv += "--extra-jvm=-Daurelia.morphqa.extended=true"}
foreach($prefix in @("saiyan-","thanos-","taotie-","hulk-","captainamerica-","ironman-","spiderman-","joker-","witherstorm-","eclipseking-","pvpbattle-","tacz-forge","epictaczcompat","player-animation-lib","curios-forge","ftb-chunks-forge","alexweapon-","aurelia-refit-ui-","aurelia-virtual-refit-")){
    $matches = @(Get-ChildItem -LiteralPath "$instance/mods" -File | Where-Object Name -like "$prefix*.jar")
    if ($matches.Count -ne 1) {throw "Expected one formal jar for $prefix"}
    $argv += @("--extra-mod",$matches[0].FullName)
}
& python @argv
if ($LASTEXITCODE -ne 0) {throw "Central launcher refused or failed; inspect $out"}
$disk = Get-Content -Raw -LiteralPath "$out/disk_postflight.json" | ConvertFrom-Json
if (!(Select-String -LiteralPath "$out/client_launch.log" -SimpleMatch "MORPH_MODE_PASS" -Quiet) -or
    (Select-String -LiteralPath "$out/client_launch.log" -SimpleMatch "MORPH_MODE_FAIL" -Quiet) -or
    $disk.retained_screenshots -ne 2 -or !$disk.ownership_marker_removed -or $disk.cleanup_error) {throw "Witness or cleanup failed: $out"}
Write-Output "Passed: $out"
