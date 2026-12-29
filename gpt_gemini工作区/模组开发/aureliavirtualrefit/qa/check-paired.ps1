param([Parameter(Mandatory)][string]$Instance)
$ErrorActionPreference='Stop';$root=(Resolve-Path -LiteralPath $Instance).Path
$seen=0
foreach($p in Get-ChildItem -LiteralPath (Join-Path $root 'config/pvploot/pools') -Filter '*.json'){
  $pool=Get-Content -LiteralPath $p.FullName -Raw -Encoding UTF8|ConvertFrom-Json
  $n=0
  foreach($g in $pool.bonusGroups){foreach($e in $g.entries){
    if($e.item -ne 'tacz:modern_kinetic_gun'){continue}
    if($e.nbt -notmatch 'GunId:"tacz:(\w+)"'){throw 'Unknown virtual weapon'}
    $id=$Matches[1]
    if($e.nbt -match 'Attachment' -or $e.paired.item -ne 'tacz:ammo_box'){throw "$id naked/paired invariant"}
    $f=Join-Path $root ("tacz/tacz_default_gun/data/tacz/data/guns/"+$id+"_data.json")
    $d=Get-Content -LiteralPath $f -Raw -Encoding UTF8|ConvertFrom-Json
    if($e.paired.nbt -notmatch 'AmmoId:"([^"]+)",AmmoCount:(\d+)' -or $Matches[1] -ne $d.ammo -or [int]$Matches[2] -le 0){throw "$id incorrect finite virtual ammo"}
    $seen++;$n++
  }}
  "$($p.BaseName): $n"
}
if($seen -ne 17){throw "unexpected pool count $seen"}
"PASS: All 17 current item/box pairs; independent of optics and damage."
