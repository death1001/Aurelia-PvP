# Runs the separate witness JAR against the candidate in a disposable Forge client, not the formal save.
param([string]$EvidenceName = ('polearm-loop-' + (Get-Date -Format yyyyMMdd-HHmmss)))
$ErrorActionPreference='Stop'
$here=Split-Path -Parent $PSScriptRoot
Push-Location $here
try {
    if ($EvidenceName -notmatch '^[a-zA-Z0-9_-]+$') { throw 'Unsafe evidence directory name' }
    $candidate=Get-Item 'build/libs/eclipseking-1.0.2.jar'
    $candidateSha=(Get-FileHash -Algorithm SHA256 $candidate.FullName).Hash
    $w=Resolve-Path tools/sfx_smoke.py
    $source=(Get-Content -Raw -LiteralPath $w).Replace('"run/sfx-final-evidence"',('"run/'+$EvidenceName+'"')).Replace('"--extra-jvm=-Dcrown.release.test=true","--extra-jvm=-Dking.gilt.slots=true","--extra-jvm=-Dking.sfx.verify=true","--extra-jvm=-Dking.damage.verify=true"','"--extra-jvm=-Dking.polearm.verify=true","--dual-graphics"').Replace('"180","--extra-jvm','"240","--extra-jvm')
    # Preserve the pinned test launcher and its no-Photon / isolated-world constraints.
    $source | python -c "import sys; p=sys.argv[1]; exec(compile(sys.stdin.read(),p,'exec'), {'__name__':'__main__','__file__':p})" $w
    if ($LASTEXITCODE -ne 0) { throw "Forge launcher failed: $LASTEXITCODE" }
    foreach ($mode in @('g1_fancy','g2_fabulous')) {
        $log=Join-Path "run/$EvidenceName/$mode" 'client_launch.log'
        $content=Get-Content -Raw -LiteralPath $log
        if ($content -notmatch 'POLEARM SIX LOOP PASS' -or $content -notmatch 'POLEARM IDLE/HOLD PASS' -or $content -notmatch 'POLEARM RAPID PASS' -or $content -notmatch 'POLEARM PELVIS LIFT RANGE' -or $content -notmatch 'POLEARM WITNESS PASS' -or $content -notmatch 'POLEARM LIFECYCLE PASS' -or $content -match 'POLEARM WITNESS FAILED') {
            throw "Native combo assertion failed: $mode"
        }
        if ((Get-ChildItem -LiteralPath (Split-Path $log -Parent) -Recurse -Filter '*.png').Count -lt 3) {throw "Missing screenshots: $mode"}
    }
    if ((Get-FileHash -Algorithm SHA256 $candidate.FullName).Hash -ne $candidateSha) {throw 'Candidate changed during test; rerun required'}
    "$candidateSha  $($candidate.Name)" | Set-Content -Encoding ASCII "run/$EvidenceName/candidate.sha256"
} finally { Pop-Location }


