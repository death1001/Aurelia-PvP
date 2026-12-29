param([Parameter(Mandatory)][string]$Fancy,[Parameter(Mandatory)][string]$Fabulous)
$ErrorActionPreference='Stop'
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$instance=(Resolve-Path (Join-Path $module '../../..')).Path
$mods=(Resolve-Path (Join-Path $instance 'mods')).Path
function sha($file){(Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash}
foreach($dir in @($Fancy,$Fabulous)){
 $r=Get-Content -Raw -LiteralPath (Join-Path $dir 'disk_postflight.json')|ConvertFrom-Json
 $log=Join-Path $dir 'client_launch.log'
 if($r.client_rc -ne 0 -or $r.cleanup_error -or !$r.ownership_marker_removed -or !(Select-String -LiteralPath $log -SimpleMatch 'SHOT_HUD_PASS checks=48' -Quiet)){throw 'Missing client QA'}
}
$src=Join-Path $module 'build/libs/aureliacombathud-0.5.0.jar';$expected='CA19285B476C48D5685767D73C062BEE6F12BC89C301402D140ECD871B576EC8'
$oldHash='35BB32CCA73C514E0F2F7BF1C4CF69715423E7DA0A1334A71866937200A140BF'
$old=Join-Path $mods 'aureliacombathud-0.4.2-preview.jar';$new=Join-Path $mods 'aureliacombathud-0.5.0.jar';$stage=$new+'.installing'
$lock=[IO.File]::Open((Join-Path $instance 'tools/vfx/.work/vfx_client_v2/client.lock'),'Open','ReadWrite','ReadWrite')
try{
 $lock.Lock(0,1)
 $active=Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" | Where-Object {(!$_.CommandLine) -or $_.CommandLine -match 'forgeclient|forgeserver|net.minecraft.client.main.Main|net.minecraft.server.Main|--gameDir|--quickPlaySingleplayer'}
 if($active){throw 'Active Java/game process: defer installation'}
 if((sha $src) -ne $expected -or (sha $old) -ne $oldHash -or (Test-Path $new) -or (Test-Path $stage) -or @(Get-ChildItem -LiteralPath $mods -Filter 'aureliacombathud-*.jar').Count -ne 1){throw 'Candidate/runtime changed; no write'}
 $backup=Join-Path 'D:/Aurelia-Backups' ('Shooting-Hud-'+(Get-Date -Format 'yyyyMMdd-HHmmss'));New-Item $backup -ItemType Directory |Out-Null
 $save=Join-Path $backup ([IO.Path]::GetFileName($old));Copy-Item -LiteralPath $old -Destination $save;if((sha $save) -ne $oldHash){throw 'Backup verification failed'}
 Copy-Item -LiteralPath $src -Destination $stage;if((sha $stage) -ne $expected){throw 'Staging verification failed'}
 try{Move-Item -LiteralPath $stage -Destination $new
 if((sha $new) -ne $expected){throw 'Installed hash mismatch'}
 Remove-Item -LiteralPath $old
 if(@(Get-ChildItem -LiteralPath $mods -Filter 'aureliacombathud-*.jar').Count -ne 1){throw 'Conflicting module'}
 }catch{if(Test-Path $new){Remove-Item -LiteralPath $new};if(!(Test-Path $old)){Copy-Item -LiteralPath $save -Destination $old};throw}
 "INSTALLED $(sha $new) backup=$backup"
}finally{$lock.Dispose()}
