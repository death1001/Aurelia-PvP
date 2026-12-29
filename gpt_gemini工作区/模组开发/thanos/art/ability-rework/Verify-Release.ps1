param([Parameter(Mandatory=$true)][string]$Old,[Parameter(Mandatory=$true)][string]$Candidate,[Parameter(Mandatory=$true)][string]$TestedQa)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
function Fingerprint([string]$f){
 $map=@{}
 $z=[IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $f).Path)
 $sha=[Security.Cryptography.SHA256]::Create()
 try { foreach($ent in $z.Entries) {
  if($ent.FullName.EndsWith('/')){continue}
  $stream=$ent.Open()
  try { $map[$ent.FullName]=[Convert]::ToHexString($sha.ComputeHash($stream)) } finally { $stream.Dispose() }
 }} finally {$z.Dispose();$sha.Dispose()}
 return $map
}
$a=Fingerprint $Old;$b=Fingerprint $Candidate;$q=Fingerprint $TestedQa
$changed=@()
foreach($n in $a.Keys){
 if(!$b.ContainsKey($n)){throw "Missing original entry: $n"}
 if($a[$n] -ne $b[$n]){
  if($n -notmatch '^pvp/thanos/client/PlayerGem(?:Arts|Mesh)(?:\$[^/]+)?\.class$'){throw "Nonvisual change: $n"}
  $changed+=$n
 }
}
foreach($n in $b.Keys){
 if($n -match '(^|/)qa/'){throw "QA contamination: $n"}
 if(!$a.ContainsKey($n)-and $n -notmatch 'PlayerGem(?:Arts|Mesh)|assets/thanos/textures/effect/player_gem_atlas.png'){throw "Unexpected added entry: $n"}
 if(!$q.ContainsKey($n)-or $q[$n] -ne $b[$n]){throw "Test/production mismatch: $n"}
}
"Old entries: $($a.Count); Production: $($b.Count); QA: $($q.Count); Changed: $($changed.Count)."
$changed | Sort-Object
'All original nonvisual entries unchanged; candidate entries identical to tested QA.'
Get-FileHash $Candidate