param([ValidateSet('fancy','fabulous')]$Mode='fancy')
$ErrorActionPreference='Stop'
$project=(Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$root=(Resolve-Path -LiteralPath (Join-Path $project '../../..')).Path
$out="$project/build/aggro-evidence/$Mode-$(Get-Date -Format HHmmss)"
$jar="$project/releases/malga-0.8.0-aggro-candidate.jar"
$h=(Get-FileHash -LiteralPath $jar).Hash
New-Item -ItemType Directory -Path $out -Force|Out-Null
Push-Location $root
try {
 $graphics=if($Mode -eq 'fancy'){'1'}else{'2'}
 $env:ALSOFT_DRIVERS='null'
 python tools/vfx/vfx_ingame_launch.py --mod-jar $jar --out $out --width 1280 --height 720 --timeout 260 --max-screenshots 6 --replace-prefix photon- --replace-prefix malga- --extra-jvm=-Dmalga.aggro.verify=true --extra-mod "$project/build/aggro-witness/libs/aggrowitness-0.8.0.jar" --graphics-mode $graphics
 $post=Get-Content -LiteralPath "$out/disk_postflight.json" -Raw|ConvertFrom-Json
 if($post.client_rc -ne 0 -or !$post.ownership_marker_removed){throw 'runtime/cleanup failed'}
 $log=Get-Content -LiteralPath "$out/client_launch.log" -Raw
 if($log -notmatch 'AGGRO WITNESS PASS' -or $log -match 'AGGRO FAILED'){throw 'witness failed'}
 if((Get-FileHash -LiteralPath $jar).Hash -ne $h){throw 'candidate changed during QA'}
 $h|Set-Content -LiteralPath "$out/candidate.sha256" -Encoding utf8NoBOM
}finally{Pop-Location}
