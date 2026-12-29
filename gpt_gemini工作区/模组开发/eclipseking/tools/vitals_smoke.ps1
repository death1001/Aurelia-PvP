# Read-only to the PCL instance and all formal saves. Actual candidate JARs + external test-only mod.
# Build both release JARs (Gradle build) and the independent witness (-I tools/vitals.gradle jar) first.
$ErrorActionPreference='Stop'
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$root=(Resolve-Path (Join-Path $module '../../..')).Path
Push-Location $root
try {
$k=$module
$r=Split-Path -Parent $module
$out="$k/run/vitals-qa-"+(Get-Date -Format 'HHmmss');$flags=@('--mod-jar',"$k/build/libs/eclipseking-1.0.2.jar",'--out',$out,'--width','1280','--height','720','--timeout','155','--graphics-mode','fancy','--max-screenshots','2','--replace-prefix','photon-','--extra-jvm=-Dking.vitals.verify=true','--extra-mod',"$k/run/build-vitals-witness/libs/crownvitalswitness-1.0.2.jar",'--extra-mod',"$r/aureliacombathud/build/libs/aureliacombathud-0.4.2-preview.jar");foreach($pat in @('pvpbattle-*.jar','alexweapon*.jar','curios-forge*.jar','crescentbow*.jar','ftb-chunks*.jar','aureliacurios*.jar','playerstats*.jar','aureliatraining-*.jar')){$set=@(Get-Item "mods/$pat");if($set.Count -ne 1){throw "No unique $pat"};$flags+=@('--extra-mod',$set[0].FullName)};$env:ALSOFT_DRIVERS='null';python tools/vfx/vfx_ingame_launch.py @flags; if($LASTEXITCODE -ne 0){throw "Forge fixture failed: $LASTEXITCODE"}; $log=Get-Content -Raw (Join-Path $out "client_launch.log");if($log -notmatch "CROWN_VITAL_PASS" -or $log -match "CROWN_VITAL_FAIL"){throw "Acceptance did not finish"};
}finally{Pop-Location}
