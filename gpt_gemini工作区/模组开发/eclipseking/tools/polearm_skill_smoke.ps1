# Reuse the installed Forge harness and its pinned no-shader mod selection. Disposable save only.
$ErrorActionPreference="Stop"
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    $stamp=Get-Date -Format yyyyMMdd-HHmmss
    $out="run/polearm-skills-$stamp"
    $w=Resolve-Path tools/sfx_smoke.py
    $src=(Get-Content -Raw -LiteralPath $w).Replace("run/build-witness/libs/crownwitness-1.0.0.jar","run/build-polearm-guard/libs/crownwitness-1.0.0.jar").Replace("run/sfx-final-evidence",$out).Replace("-Dking.sfx.verify=true","-Dking.guard.verify=true")
    $src | python -c "import sys; p=sys.argv[1]; exec(compile(sys.stdin.read(),p,'exec'), {'__name__':'__main__','__file__':p})" $w
    if($LASTEXITCODE -ne 0){throw "Forge launch failed"}
    $log=Get-Content -Raw "$out/client_launch.log"
    foreach($mark in @("REAL KEY DAMAGE Z=48","REAL KEY DAMAGE B=32","GUARD CLIENT PASS","GUARD SERVER WITNESS PASS","RELEASE WITNESS PASS")){
        if(!$log.Contains($mark)){throw "Missing acceptance: $mark"}
    }
    Write-Output "Native-guard + skills real-client PASS $out"
} finally { Pop-Location }
