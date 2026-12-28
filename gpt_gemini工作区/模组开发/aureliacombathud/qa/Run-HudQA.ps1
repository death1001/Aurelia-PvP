[CmdletBinding()]param([Parameter(Mandatory)][string]$QaJar,[ValidateSet(1,2)][int]$Quality=1)
$ErrorActionPreference='Stop'
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$root=(Resolve-Path (Join-Path $module '../../..')).Path
$jar=(Resolve-Path -LiteralPath $QaJar).Path
Add-Type -AssemblyName System.IO.Compression.FileSystem
$z=[IO.Compression.ZipFile]::OpenRead($jar)
try {if(!$z.GetEntry("pvp/hud/client/BattlePanelQA.class")){throw "Expected QA jar"}}finally{$z.Dispose()}
$out=Join-Path $module ('qa/run-'+$Quality+'-'+[guid]::NewGuid().ToString('N'))
$argsList=@('-B',(Join-Path $root 'tools/vfx/vfx_ingame_launch.py'),'--mod-jar',$jar,'--out',$out,'--world','combat_hud_qa','--graphics-mode',"$Quality",'--render-distance','4','--width','1920','--height','1080','--max-screenshots','6','--evidence-mib','16','--floor-gib','20','--scratch-mib','1536','--timeout','260','--extra-jvm=-Daurelia.hudqa=true','--replace-prefix','photon-','--reason','Short combat status replacement preview; no full world/resources. Real local HUD and synchronized health/stamina/food. F1, menu, noncombat and creative fallback.')
foreach($pat in @('aureliadodge-*.jar','ftb-chunks-forge-*.jar','curios-forge-*.jar','guandao-*.jar','excalibur-*.jar','eclipseking-*.jar','alexweapon-*.jar','starbolt-*.jar')){
 $found=@(Get-ChildItem -LiteralPath (Join-Path $root 'mods') -File|Where-Object {$_.Name -like $pat})
 if($found.Count -ne 1){throw "Missing or ambiguous $pat"}
 $argsList+=@('--extra-mod',$found[0].FullName)
}
& python @argsList
if($LASTEXITCODE){throw "Isolated launcher refused or failed: $out"}
$r=Get-Content -Raw (Join-Path $out 'disk_postflight.json') |ConvertFrom-Json;$log=Join-Path $out 'client_launch.log'
if(!(Select-String -LiteralPath $log -SimpleMatch 'BATTLE_HUD_PASS' -Quiet) -or (Select-String -LiteralPath $log -SimpleMatch 'BATTLE_HUD_FAIL' -Quiet) -or $r.retained_screenshots -ne 6 -or !$r.ownership_marker_removed -or $r.cleanup_error){throw "Missing correct screen acceptance or cleanup: $out"}
Write-Host "Verified: $out"