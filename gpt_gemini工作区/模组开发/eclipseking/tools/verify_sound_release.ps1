param([string]$Jar = "build/libs/eclipseking-1.0.1.jar")
$ErrorActionPreference = "Stop"
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $z=[IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Jar))
    try {
        function JsonEntry($path) {
            $entry=$z.GetEntry($path);if(!$entry){throw "Missing $path"}
            $s=$entry.Open();$r=[IO.StreamReader]::new($s,[Text.Encoding]::UTF8);try {return ($r.ReadToEnd() | ConvertFrom-Json -AsHashtable)} finally {$r.Dispose()}
        }
        $map=JsonEntry 'assets/eclipseking/sounds.json'
        $zh=JsonEntry 'assets/eclipseking/lang/zh_cn.json'
        $used=@{}
        foreach($name in $map.Keys){
            $def=$map[$name]
            if(!$def.sounds.Count){throw "Empty sound event $name"}
            if(!$def.subtitle -or !$zh.ContainsKey($def.subtitle)){throw "Missing localized subtitle for $name"}
            foreach($sound in $def.sounds){
                if($sound -is [string]){$path=$sound}else{$path=$sound.name}
                if(!($path.StartsWith('eclipseking:'))){throw "External file reference: $path"}
                $file='assets/eclipseking/sounds/'+$path.Substring("eclipseking:".Length)+'.ogg'
                $entry=$z.GetEntry($file);if(!$entry){throw "Missing audio asset $file"}
                $used[$file]=$true
                $s=$entry.Open();try{$buf=New-Object byte[] 4;[void]$s.Read($buf);if([Text.Encoding]::ASCII.GetString($buf) -ne 'OggS'){throw "Not OGG: $file"}}finally{$s.Dispose()}
            }
        }
        $oggs=@($z.Entries|Where-Object FullName -like 'assets/eclipseking/sounds/*.ogg')
        foreach($e in $oggs){if(!$used.ContainsKey($e.FullName)){throw "Unreferenced OGG $($e.FullName)"}}
        $forbidden=@($z.Entries|Where-Object { $_.FullName -cmatch 'QA|Checks|Showcase|Witness|GameTest|gameteststructures|^data/pvp_skills/|^data/eclipseking/curios/' })
        if($forbidden.Count){throw "QA/test leaked into release"}
        if(!$z.GetEntry('pvp/eclipseking/EclipseKing.class')){throw 'Missing entry point'}
        "SFX RELEASE PASS events=$($map.Count) referencedVorbisFiles=$($used.Count) subtitles=$($map.Count) forbidden=0"
        "SHA256 "+(Get-FileHash -LiteralPath $Jar).Hash
    } finally {$z.Dispose()}
} finally {Pop-Location}
