# Run only after final candidate real-renderer and regression checks have passed.
param([Parameter(Mandatory=$true)][switch]$Verified)
$ErrorActionPreference='Stop'
$module=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$base=Split-Path $module -Parent
$root=(Resolve-Path (Join-Path $module '../../..')).Path
$mods=Join-Path $root 'mods'
$rows=@(
 [pscustomobject]@{n='eclipseking-1.0.2.jar';module='eclipseking';old='229BDFA2B6A895BF6F93B02C8995EBABCA17DFEAB689CBBA232FE5207E389199';new='38EF2B5691CEF22D1C673AF0D4BF7191902DC0298753E72A1D1D4B89E458AA75'},
 [pscustomobject]@{n='aureliacombathud-0.5.0.jar';module='aureliacombathud';old='7AD6FD977719CC099E8C63EB11331E2464D2546EF5A62F9BFE746A870C13A6A5';new='613C366517A57AE91D696BFE2484807F4073F4E6905AD20081864E833ECCA9EF'},
 [pscustomobject]@{n='playerstats-1.0.0.jar';module='playerstats';old='9A5C6EF5C8D8AFD39BD18AC06EC419B335DAA70604B96BADF083DF6B88815779';new='61EBB16392B8974269842A35FC8FC439C655DEC75326D75601213EA848FA4176'}
)
function assertNoGame {
 $games=@(Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" | Where-Object {$_.CommandLine -match '(?i)(forgeserver|forgeclient|bootstraplauncher|net.minecraft.server.Main|net.minecraft.client.main.Main)'})
 if($games.Count){throw ('Minecraft/game/QA running; no deployment: '+($games.ProcessId -join ','))}
}
function sha($p){(Get-FileHash -LiteralPath $p -Algorithm SHA256).Hash}
assertNoGame
$tag=Get-Date -Format 'yyyyMMdd-HHmmss'
$backup=Join-Path $root ("backups/king-rework-"+$tag)
[IO.Directory]::CreateDirectory($backup)|Out-Null
$staged=@();$changed=@()
foreach($a in $rows){
 $dest=Join-Path $mods $a.n
 $src=Join-Path (Join-Path $base $a.module) ('build/libs/'+$a.n)
 if((sha $dest)-ne $a.old -or (sha $src)-ne $a.new){throw "Baseline/candidate changed: $($a.n)"}
 if(@(Get-ChildItem -LiteralPath $mods -File -Filter ($a.module+'-*.jar')).Count-ne 1){throw "Duplicate installed $($a.module)"}
 $saved=Join-Path $backup $a.n
 Copy-Item -LiteralPath $dest -Destination $saved
 if((sha $saved)-ne $a.old){throw "Backup checksum failed: $($a.n)"}
 $temp=Join-Path $mods ('.king-rework-'+$tag+'-'+$a.module+'.tmp')
 Copy-Item -LiteralPath $src -Destination $temp
 if((sha $temp)-ne $a.new){throw "Stage checksum failed: $($a.n)"}
 $staged+= [pscustomobject]@{row=$a;dest=$dest;saved=$saved;temp=$temp;exchange=(Join-Path $backup ($a.n+'.exchange.tmp'))}
}
try{
 assertNoGame
 foreach($v in $staged){
  [IO.File]::Replace($v.temp,$v.dest,$v.exchange)
  $changed+=$v
  if((sha $v.dest)-ne $v.row.new){throw "Install readback failed: $($v.row.n)"}
 }
 foreach($v in $staged){
  if((sha $v.saved)-ne $v.row.old -or (sha $v.dest)-ne $v.row.new){throw "Final check failed: $($v.row.n)"}
 }
}catch{
 foreach($v in $changed){
  $restore=Join-Path $mods ('.king-rework-'+$tag+'-'+$v.row.module+'.restore.tmp')
  $failed=Join-Path $backup ($v.row.n+'.failed.tmp')
  Copy-Item -LiteralPath $v.saved -Destination $restore -Force
  [IO.File]::Replace($restore,$v.dest,$failed)
  if((sha $v.dest)-ne $v.row.old){throw "Immediate rollback verification failed: $($v.row.n)"}
  if(Test-Path -LiteralPath $failed){Remove-Item -LiteralPath $failed -Force}
 }
 throw
}finally{
 foreach($v in $staged){
  foreach($p in @($v.temp,$v.exchange)){if(Test-Path -LiteralPath $p){Remove-Item -LiteralPath $p -Force}}
 }
}
$rows|ForEach-Object { [pscustomobject]@{File=$_.n;Old=$_.old;Installed=(sha (Join-Path $mods $_.n))} }|ConvertTo-Json|Set-Content -LiteralPath (Join-Path $backup 'install_manifest.json') -Encoding utf8NoBOM
Get-Content -LiteralPath (Join-Path $backup 'install_manifest.json')
"Backup: $backup"