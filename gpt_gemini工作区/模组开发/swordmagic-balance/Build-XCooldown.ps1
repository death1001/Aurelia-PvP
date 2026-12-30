param([Parameter(Mandatory)][string]$Original,[Parameter(Mandatory)][string]$Output)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
function Sha([byte[]]$b) { $h=[Security.Cryptography.SHA256]::Create();try{([BitConverter]::ToString($h.ComputeHash($b))).Replace('-','')}finally{$h.Dispose()} }
function EntryBytes($e) {$s=$e.Open();$m=New-Object IO.MemoryStream;try{$s.CopyTo($m);return ,$m.ToArray()} finally{$s.Dispose();$m.Dispose()}}
$baseHash='5565B032895D22AA6E25593E2D9BE2695A13FBCA2C75B49B11243C7B8DEADA76'
if((Get-FileHash -Algorithm SHA256 -LiteralPath $Original).Hash -ne $baseHash){throw 'Not the verified unmodified swordmagic-1.4.0.jar'}
if(Test-Path -LiteralPath $Output){throw 'Output already exists; choose an empty path.'}
[IO.File]::Copy($Original,$Output,$false)
$z=[IO.Compression.ZipFile]::Open($Output,[IO.Compression.ZipArchiveMode]::Update)
try {
$e=$z.GetEntry('swordmagic/WaveSlash.class');$b=EntryBytes $e
if((Sha $b) -ne '91B41E9E08A769B438A4A63A80F78BE4435A4BCA5BE053690BC6DF18A377C96D'){throw 'Unknown WaveSlash class'}
# Known verified v1.4.0 only. Same-size ConstantValue int and cooldownTicks() SIPUSH operand.
if([BitConverter]::ToString($b,148,5) -ne '03-00-00-00-A0' -or [BitConverter]::ToString($b,1118,4) -ne '11-00-A0-AC'){throw 'Unexpected constant or method signature'}
$b[152]=80;$b[1120]=80
$s=$e.Open();try{$s.Position=0;$s.Write($b,0,$b.Length);$s.SetLength($b.Length)}finally{$s.Dispose()}
} finally {$z.Dispose()}
$a=[IO.Compression.ZipFile]::OpenRead($Original);$p=[IO.Compression.ZipFile]::OpenRead($Output)
try {
if($a.Entries.Count -ne $p.Entries.Count){throw 'ZIP entry count differs'}
$changed=@(foreach($e in $a.Entries){$f=$p.GetEntry($e.FullName);if($null -eq $f){throw 'Entry missing'};if((Sha (EntryBytes $e)) -ne (Sha (EntryBytes $f))){$e.FullName}})
if($changed.Count -ne 1 -or $changed[0] -ne 'swordmagic/WaveSlash.class'){throw 'Out-of-scope JAR changes'}
"Jar entries: $($a.Entries.Count); modified entries: $changed; other entries byte-identical."
}finally{$a.Dispose();$p.Dispose()}
