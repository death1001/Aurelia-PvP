param([Parameter(Mandatory)][string]$Instance,[Parameter(Mandatory)][string]$CandidateHash)
$ErrorActionPreference='Stop'
$root=(Resolve-Path -LiteralPath $Instance).Path
$mod=Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$record=@('evidence','fabulous')
foreach($r in $record){
 $d=Join-Path $PSScriptRoot $r
 $lines=@(Get-Content -LiteralPath (Join-Path $d 'catalog.txt'))
 $post=Get-Content -LiteralPath (Join-Path $d 'disk_postflight.json') -Raw|ConvertFrom-Json
 if($lines[-1] -ne 'COMPLETE' -or ($lines -match '^PASS .+ selected for complete catalog$').Count -ne 17 -or ($lines -match 'installed last-page choice, synced from server$').Count -ne 3 -or ($lines -match 'clean unequip with zero physical attachment items$').Count -ne 3 -or $post.client_rc -ne 0 -or $post.cleanup_error -or !$post.ownership_marker_removed){throw "Incomplete $r QA"}
}
$mods=(Resolve-Path -LiteralPath (Join-Path $root 'mods')).Path
$old=Join-Path $mods 'aurelia-virtual-refit-1.2.0.jar'
$new=Join-Path $mods 'aurelia-virtual-refit-1.2.1.jar'
$src=Join-Path $mod 'aurelia-virtual-refit-1.2.1.jar'
$oldHash='355C53DF3103B32E27E5E1AD3468BD84739E307C4A6BC37708B57911A364DE8E'
function hashOf($p){(Get-FileHash -LiteralPath $p -Algorithm SHA256).Hash}
if((hashOf $src) -ne $CandidateHash){throw 'Candidate mismatch'}
$stage=$new+'.installing'
$lock=[IO.File]::Open((Join-Path $root 'tools/vfx/.work/vfx_client_v2/client.lock'),'Open','ReadWrite','ReadWrite')
try{
 $lock.Lock(0,1)
 $active=Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" | Where-Object {(-not $_.CommandLine) -or $_.CommandLine -match 'forgeclient|forgeserver|net.minecraft.client.main.Main|net.minecraft.server.Main|--gameDir|--quickPlaySingleplayer'}
 if($active){throw 'Minecraft or unknown Java active; not installing'}
 if((Test-Path -LiteralPath $new) -or (Test-Path -LiteralPath $stage) -or (hashOf $old) -ne $oldHash){throw 'Formal file mismatch'}
 $back=Join-Path 'D:/Aurelia-Backups' ('virtual-refit-catalog-'+(Get-Date -Format 'yyyyMMdd-HHmmss'))
 [void](New-Item -ItemType Directory -Path $back -ErrorAction Stop)
 $saved=Join-Path $back ([IO.Path]::GetFileName($old));Copy-Item -LiteralPath $old -Destination $saved
 if((hashOf $saved) -ne $oldHash){throw 'Rollback backup hash mismatch'}
 try{
  Copy-Item -LiteralPath $src -Destination $stage
  if((hashOf $stage) -ne $CandidateHash){throw 'Stage hash mismatch'}
  Move-Item -LiteralPath $stage -Destination $new
  if((hashOf $new) -ne $CandidateHash){throw 'Install hash mismatch'}
  Remove-Item -LiteralPath $old
  if(@(Get-ChildItem -LiteralPath $mods -Filter 'aurelia-virtual-refit-*.jar').Count -ne 1){throw 'Duplicate installed'}
 }catch{
  if(Test-Path -LiteralPath $new){Remove-Item -LiteralPath $new}
  if(Test-Path -LiteralPath $stage){Remove-Item -LiteralPath $stage}
  if(!(Test-Path -LiteralPath $old)){Copy-Item -LiteralPath $saved -Destination $old}
  throw
 }
 "INSTALLED $(hashOf $new) backup=$saved"
}finally{$lock.Dispose()}
