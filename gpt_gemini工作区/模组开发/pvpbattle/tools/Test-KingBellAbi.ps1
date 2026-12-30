param([Parameter(Mandatory)][string[]]$Jar,[string]$Javap='javap')
# Checks the actual release JAR (not a checkout or a dev stub); runs without starting Minecraft.
$ErrorActionPreference='Stop'
$p='Lnet/minecraft/server/level/ServerPlayer;';$r='Lpvp/eclipseking/Regalia;';$cast='Lpvp/eclipseking/RoyalSkills$Cast;';$m='Lpvp/eclipseking/Halberd$Move;';$hand='Lnet/minecraft/world/InteractionHand;';$v='Lnet/minecraft/world/phys/Vec3;'
$contracts=@{
'RoyalSkills'=@(@('input',"(${p}I)V"),@('update',"($p$r)V",'Retainers.spawn:'),@('view',"($p)$cast"),@('age',"($p${cast})I"),@('casts','Ljava/util/Map;'),@('stop',"($p$cast)V"),@('dodgeLock',"(${p}Z)V"),@('G','I'))
'RoyalSkills$Cast'=@(@('type','I'),@('level','Lnet/minecraft/server/level/ServerLevel;'),@('origin',$v))
'Crowning'=@(@('eligible',"($p)Ljava/lang/String;"),@('cancel',"($p)V"))
'Transformation'=@(@('begin',"($p${hand}Z)Ljava/lang/String;"),@('equip',"($p${hand}ZLjava/util/UUID;I)Ljava/lang/String;"))
'Regalia'=@(@('of',"($p)$r"),@('interrupt','()V'),@('begin','(Lpvp/eclipseking/Regalia$Skill;)Z'))
'Halberd'=@(@('input',"(${p}Ljava/util/UUID;II)V",'Regalia.begin:'),@('cast',"($p$m${r}IZ)V",'RoyalSkills.input:'),@('update',"($p$r)V"),@('view',"($p)$m"),@('target',"(${p}Lnet/minecraft/world/entity/LivingEntity;)Z"),@('COUNTER','I'))
'Halberd$Move'=@(@('pending','I'),@('type','I'),@('sequence','I'),@('last','I'),@('nextUntil','I'),@('buffered','Z'))
'KingSync'=@(,@('reply',"(${p}IILpvp/eclipseking/KingSync`$Result;)V"))
'KingSync$Result'=@(,@('LOCKED','Lpvp/eclipseking/KingSync$Result;'))
'KingCombat'=@(,@('immune','(Lnet/minecraftforge/event/entity/living/LivingAttackEvent;)V','LivingAttackEvent.setCanceled:(Z)V'))
'Totality'=@(@('IMPACT','I'),@('RADIUS','D'))
}
foreach ($j in $Jar) {
    $source=(Resolve-Path -LiteralPath $j).Path;$n=0
    foreach ($pair in $contracts.GetEnumerator()) {
        $out=(& $Javap -p -s -c -classpath $source "pvp.eclipseking.$($pair.Key)" | Out-String -Width 3000)
        if ($LASTEXITCODE -ne 0) {throw "Cannot inspect $($pair.Key)"}
        $members=[regex]::Split($out,'(?m)(?=^  (?!\s))')
        foreach ($entry in $pair.Value) {
            $name,[string]$desc,$inside=$entry
            $found=@($members|Where-Object {$_ -match ('(?m)^  [^\r\n]*\b'+[regex]::Escape($name)+'(?:;|\()') -and $_ -match ('(?m)^\s*descriptor: '+[regex]::Escape($desc)+'\s*$')})
            if($found.Count -ne 1 -or ($inside -and !$found[0].Contains($inside))){throw "$j :: $($pair.Key).$name $desc :: missing/changed call $inside"}
            $n++
        }
    }
    Write-Output "KING_BELL_ABI_PASS $n members; $(Get-FileHash -LiteralPath $source -Algorithm SHA256|Select-Object -ExpandProperty Hash) $source"
}
