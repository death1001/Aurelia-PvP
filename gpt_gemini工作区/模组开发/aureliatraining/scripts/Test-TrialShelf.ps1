$ErrorActionPreference='Stop';
Push-Location (Join-Path $PSScriptRoot '..');
 try {$jar=(Resolve-Path build/libs/aureliatraining-1.5.0-shelfqa.jar).Path;
$root=(Resolve-Path '../../..').Path;
 $out=Join-Path (Get-Location) ('qa/shelf-'+(Get-Date -Format 'yyyyMMdd-HHmmss'));
$params=@((Join-Path $root 'tools/vfx/vfx_ingame_launch.py'),'--mod-jar',$jar,'--out',$out,'--world','shelfqa','--graphics-mode','1','--render-distance','2','--width','960','--height','540','--max-screenshots','1','--evidence-mib','8','--floor-gib','20','--scratch-mib','1536','--timeout','240','--extra-jvm=-Daurelia.training.shelfqa=true','--replace-prefix','photon-','--replace-prefix','aureliatraining-','--reason','Isolated physical /train chest menu catalog and loan lifecycle regression');
 foreach($patt in 'tacz-forge*','FarmersDelight-*','curios-forge*','aureliacurios-*','pvpbattle-*','eclipseking-*'){ $f=@(Get-ChildItem (Join-Path $root 'mods') -Filter $patt);
if($f.Count -ne 1){throw "bad dependency $patt"};
$params+=@('--extra-mod',$f[0].FullName)};
 $until=(Get-Date).AddMinutes(12);
 do { $log=& python @params 2>&1;
 $code=$LASTEXITCODE;
 foreach($l in $log){Write-Host $l};
 if($code -eq 0){$logPath=Join-Path $out 'client_launch.log';
if(!(Select-String -Path $logPath -Pattern 'SHELF_PASS checks=' -Quiet) -or (Select-String -Path $logPath -Pattern 'SHELF_FAIL' -Quiet)){throw 'Client exited without affirmative shelf checks'}};
if($code -ne 2 -or (([string]::Join(' ',[string[]]$log)) -notmatch 'central lock|already running|running Minecraft client|another Minecraft client|existing Minecraft client|Minecraft client is open')){exit $code};
Start-Sleep -Seconds 6 } while((Get-Date) -lt $until);
exit 2 } finally { Pop-Location }