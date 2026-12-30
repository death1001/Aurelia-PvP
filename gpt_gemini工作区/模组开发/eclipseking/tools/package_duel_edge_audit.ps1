param([Parameter(Mandatory)][string]$BaseJar,[Parameter(Mandatory)][string]$AuditOut,[switch]$Probe)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$out=(Resolve-Path $AuditOut).Path; $stock=(Resolve-Path $BaseJar).Path
if ((Get-FileHash $stock).Hash -ne 'FAE07B6AE5F41A025278AFE6E184AD09FC04273FE4370100CF3DF488DD7E4E05'){throw 'unexpected official King'}
function Get-ZipEntryHash($entry){$s=$entry.Open();$sha=[System.Security.Cryptography.SHA256]::Create();try{return [Convert]::ToHexString($sha.ComputeHash($s))}finally{$s.Dispose();$sha.Dispose()}}
function Package($src,$dst,$built,$allow,$newOnly){
  Copy-Item -LiteralPath $src -Destination $dst -Force
  $b=[IO.Compression.ZipFile]::OpenRead($built)
  try{
    $z=[IO.Compression.ZipFile]::Open($dst,[IO.Compression.ZipArchiveMode]::Update)
    try{foreach($n in $allow){
      $prev=$z.GetEntry($n);if($newOnly){if($prev){throw "unexpected $n"}}else{if(!$prev){throw "absent $n"};$prev.Delete()}
      $in=$b.GetEntry($n);if(!$in){throw "missing $n"}
      $de=$z.CreateEntry($n,[IO.Compression.CompressionLevel]::Optimal);$de.LastWriteTime=$in.LastWriteTime
      $s=$in.Open();$o=$de.Open();try{$s.CopyTo($o)}finally{$o.Dispose();$s.Dispose()}
    }}finally{$z.Dispose()}
    $z=[IO.Compression.ZipFile]::OpenRead($dst);$before=[IO.Compression.ZipFile]::OpenRead($src)
    try{
      $expected=$before.Entries.Count+$(if($newOnly){$allow.Count}else{0})
      if($z.Entries.Count -ne $expected){throw 'entry count mismatch'}
      foreach($e in $z.Entries){
        if(@($allow) -contains $e.FullName){$match=$b.GetEntry($e.FullName)}else{$match=$before.GetEntry($e.FullName)}
        if(!$match -or (Get-ZipEntryHash $e) -ne (Get-ZipEntryHash $match)){throw "zip mismatch $($e.FullName)"}
      }
    }finally{$before.Dispose();$z.Dispose()}
  }finally{$b.Dispose()}
  (Get-FileHash $dst).Hash+"  "+$dst
}
$clean=Join-Path $out 'release/eclipseking-1.0.7.jar';$qa=Join-Path $out 'qa/eclipseking-1.0.7.jar';$built=Join-Path $out 'build/libs/eclipseking-1.0.7.jar'
$allow=@('pvp/eclipseking/Regalia.class','pvp/eclipseking/Transformation.class','pvp/eclipseking/RaidLink.class')
if(!$Probe){
  # Approved baseline byte identities were independently reproduced before any source was patched.
  # Fail closed when rebasing to another formal package; inspect it again rather than mixing client changes.
  $baseline=@('F2B6E39CFFF6AD7A4B6CA1ADCFA7F2867919A552D8890FF219A4FFE60F80B5BA','24AE0F67B2E722B0161D3EF0FC3C74DE779A3EBA377F5C60EF215435DDC8B01D','D66FF394DF799C94A0C2F003257247F1EB3E131BA7779B2FA8CA99D4ADCF3CCF')
  $prod=[IO.Compression.ZipFile]::OpenRead($stock)
  try{for($i=0;$i -lt $allow.Count;$i++){if((Get-ZipEntryHash $prod.GetEntry($allow[$i])) -ne $baseline[$i]){throw "unknown class baseline $($allow[$i])"}}}finally{$prod.Dispose()}
  [void][IO.Directory]::CreateDirectory((Split-Path $clean));Package $stock $clean $built $allow $false
}else{
  [void][IO.Directory]::CreateDirectory((Split-Path $qa));Package $clean $qa $built @('pvp/eclipseking/KingAuditProbe.class') $true
}
