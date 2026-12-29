# Run with world closed; backup one region only (no world copy). The path is fixed, no destructive bulk operations.
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
$world=Join-Path $root 'saves/Aurelia'
$target=Join-Path $root 'backups/EclipseTribunal-20261229'
if(!(Test-Path -LiteralPath (Join-Path $world 'region/r.28.-5.mca'))) { throw 'Incorrect world' }
$game=Get-CimInstance Win32_Process -Filter "name='java.exe' OR name='javaw.exe'" | Where-Object { $_.CommandLine -match 'net.minecraft.client.main.Main|forgeclient|forgeserver|minecraft.server.Main' -and $_.CommandLine -notlike '*vfx_client_v2*' }
if($game) { throw 'Minecraft may be running. Save and close voluntarily before putting the structure.' }
$lock=[IO.File]::Open((Join-Path $world 'session.lock'),[IO.FileMode]::Open,[IO.FileAccess]::ReadWrite,[IO.FileShare]::None)
try {
  & python (Join-Path $PSScriptRoot 'place_offline.py') --apply $target
  if($LASTEXITCODE -ne 0){ throw 'Region install stopped' }
} finally {$lock.Dispose()}
