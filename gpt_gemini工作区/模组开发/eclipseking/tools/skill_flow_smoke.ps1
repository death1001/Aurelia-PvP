# Isolated real Forge witness. Production candidate and official mods are untouched.
param([string]$EvidenceName=('skill-flow-'+(Get-Date -Format yyyyMMdd-HHmmss)))
$ErrorActionPreference='Stop'
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
  if($EvidenceName -notmatch '^[a-zA-Z0-9_-]+$'){throw 'Unsafe evidence dir'}
  $candidate=Get-Item 'build/libs/eclipseking-1.0.1.jar'
  $sha=(Get-FileHash -LiteralPath $candidate.FullName).Hash
  $script=Resolve-Path tools/sfx_smoke.py
  $source=(Get-Content -Raw -LiteralPath $script).Replace('"run/sfx-final-evidence"',('"run/'+$EvidenceName+'"')).Replace('"playerstats*.jar")','"playerstats*.jar","aureliadodge*.jar")').Replace('"--timeout","180"','"--timeout","220"').Replace('"run/build-witness/libs/crownwitness-1.0.1.jar"','"run/build-skillflow/libs/crownwitness-1.0.1.jar"').Replace('"--extra-jvm=-Dcrown.release.test=true","--extra-jvm=-Dking.gilt.slots=true","--extra-jvm=-Dking.sfx.verify=true","--extra-jvm=-Dking.damage.verify=true"','"--extra-jvm=-Dking.skillflow.verify=true"')
  $source | python -c "import sys; p=sys.argv[1]; exec(compile(sys.stdin.read(),p,'exec'), {'__name__':'__main__','__file__':p})" $script
  if($LASTEXITCODE -ne 0){throw 'Forge launch failed'}
  $log=Get-Content -Raw "run/$EvidenceName/client_launch.log"
  if($log -notmatch 'SKILL FLOW WITNESS PASS all six' -or $log -match 'SKILL FLOW FAILED'){throw 'Skill Flow witness failure'}
  foreach($id in @('Q','E','R','F','V','G')){if(!$log.Contains("FLOW SKILL PASS $id")){throw "Missing $id"}}
  if((Get-FileHash -LiteralPath $candidate.FullName).Hash -ne $sha){throw 'Candidate changed'}
  "$sha $($candidate.Name)"|Set-Content -Encoding ASCII "run/$EvidenceName/candidate.sha256"
  Write-Output "Skill flow pass: $EvidenceName"
}finally{Pop-Location}


