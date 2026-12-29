param([Parameter(Mandatory=$true)][string]$FormalBaseline,[string]$Output)
$ErrorActionPreference='Stop'
$project=(Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$baseSha='ADF359F4FAE0610AB6A6A9ADC45F65EEC306FC8384EEF0513B5EA8A7A652095E'
if((Get-FileHash -LiteralPath $FormalBaseline).Hash -ne $baseSha){throw 'Not the original verified 0.8.0 release.'}
if(!$Output){$Output=Join-Path $project 'releases/malga-0.8.0-aggro-candidate.jar'}
$built=Join-Path $project 'build/aggro-compile/libs/malga-0.8.0-aggro-isolated.jar'
if((Resolve-Path -LiteralPath $FormalBaseline).Path -eq [IO.Path]::GetFullPath($Output)){throw 'Do not overwrite baseline'}
Copy-Item -LiteralPath $FormalBaseline -Destination $Output -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
$a=[IO.Compression.ZipFile]::OpenRead($built);$b=[IO.Compression.ZipFile]::Open($Output,[IO.Compression.ZipArchiveMode]::Update);$sha=[Security.Cryptography.SHA256]::Create()
function EntryHash($e){$s=$e.Open();try{[Convert]::ToHexString($sha.ComputeHash($s))}finally{$s.Dispose()}}
try {
 foreach($e in $a.Entries|? FullName -match '^pvp/malga/Duke(\$.*)?\.class$'){
  $prev=$b.GetEntry($e.FullName);if(!$prev){throw 'unexpected new Duke class'};$stamp=$prev.LastWriteTime
  if((EntryHash $prev) -eq (EntryHash $e)){continue};$prev.Delete()
  $new=$b.CreateEntry($e.FullName,[IO.Compression.CompressionLevel]::Optimal);$new.LastWriteTime=$stamp;$i=$e.Open();$o=$new.Open();try{$i.CopyTo($o)}finally{$o.Dispose();$i.Dispose()}
  "replaced $($e.FullName)"
 }
}finally{$a.Dispose();$b.Dispose()}
$a=[IO.Compression.ZipFile]::OpenRead($FormalBaseline);$b=[IO.Compression.ZipFile]::OpenRead($Output)
try{if($a.Entries.Count -ne $b.Entries.Count){throw 'entry count changed'};foreach($e in $a.Entries|? Name){$peer=$b.GetEntry($e.FullName);if(!$peer){throw 'entry removed'};if((EntryHash $e) -ne (EntryHash $peer)){if($e.FullName -notmatch '^pvp/malga/Duke(\$.*)?\.class$'){throw "nonAI changed: $($e.FullName)"};"verified AI-only delta $($e.FullName)"}}}finally{$a.Dispose();$b.Dispose()}
Get-FileHash -LiteralPath $Output
