param([Parameter(Mandatory)][string]$Instance,[Parameter(Mandatory)][string]$Evidence)
$ErrorActionPreference='Stop'
$root=(Resolve-Path -LiteralPath $Instance).Path
$mod=Split-Path -Parent $PSScriptRoot
$checks=Get-Content -LiteralPath (Join-Path $Evidence 'checks.txt')
$post=Get-Content -LiteralPath (Join-Path $Evidence 'disk_postflight.json') -Raw | ConvertFrom-Json
if(($checks -match '^PASS .+ unarmored server HP$').Count -ne 13 -or ($checks -match '^PASS .+ armor still mitigates on server$').Count -ne 13){throw 'Missing impact matrix'}
if($checks[-1] -ne 'COMPLETE' -or ($checks -match 'real left mouse -> server projectile/world collision').Count -ne 3 -or $post.client_rc -ne 0 -or $post.cleanup_error){throw 'No verified full test'}
$hash='355C53DF3103B32E27E5E1AD3468BD84739E307C4A6BC37708B57911A364DE8E'
$oldHash='429BA7F0CCA185C925E14B110C70FA143AFD67BA6E7F10C0877D891F1DA057B4'
$src=Join-Path $mod 'aurelia-virtual-refit-1.2.0.jar'
$mods=(Resolve-Path -LiteralPath (Join-Path $root 'mods')).Path
$old=Join-Path $mods 'aurelia-virtual-refit-1.1.0.jar'
$new=Join-Path $mods 'aurelia-virtual-refit-1.2.0.jar'
$stage=$new+'.installing'
function hashOf($path){(Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash}
if((hashOf $src) -ne $hash){throw 'Unverified candidate'}
$lock=[IO.File]::Open((Join-Path $root 'tools/vfx/.work/vfx_client_v2/client.lock'),'Open','ReadWrite','ReadWrite')
try {
 $lock.Lock(0,1)
 $active=Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" | Where-Object { (-not $_.CommandLine) -or $_.CommandLine -match 'forgeclient|forgeserver|net.minecraft.client.main.Main|net.minecraft.server.Main|--gameDir|--quickPlaySingleplayer' }
 if($active){throw 'Minecraft or unknown Java process active; wait'}
 if((Test-Path -LiteralPath $new) -or (Test-Path -LiteralPath $stage) -or (hashOf $old) -ne $oldHash){throw 'Runtime changed; no overwrite'}
 $back=Join-Path 'D:/Aurelia-Backups' ('virtual-refit-sniper-'+(Get-Date -Format 'yyyyMMdd-HHmmss'))
 New-Item -ItemType Directory -Path $back -ErrorAction Stop | Out-Null
 $saved=Join-Path $back ([IO.Path]::GetFileName($old))
 Copy-Item -LiteralPath $old -Destination $saved
 if((hashOf $saved) -ne $oldHash){throw 'Rollback verification failed'}
 Copy-Item -LiteralPath $src -Destination $stage
 if((hashOf $stage) -ne $hash){throw 'Staging verification failed'}
 try {
    Move-Item -LiteralPath $stage -Destination $new
    if((hashOf $new) -ne $hash){throw 'Destination verification failed'}
    Remove-Item -LiteralPath $old
 }catch{if(Test-Path -LiteralPath $new){Remove-Item -LiteralPath $new}; if(!(Test-Path -LiteralPath $old)){Copy-Item -LiteralPath $saved -Destination $old};throw}
 if((Get-ChildItem -LiteralPath $mods -Filter 'aurelia-virtual-refit-*.jar').Count -ne 1){throw 'Unexpected duplicate module'}
 "INSTALLED $(hashOf $new) backup=$saved"
} finally {$lock.Dispose()}
