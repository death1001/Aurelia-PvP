# Offline ABI smoke test against the enabled pack. No game/world is started or written.
[CmdletBinding()]param([string]$Mods, [string]$JavaHome=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
$here=Split-Path $PSScriptRoot -Parent
if(!$Mods){$Mods=(Resolve-Path (Join-Path $here '../../../mods')).Path}
if(!$JavaHome){$JavaHome='D:\我的世界\Java\java17'}
$javap=Join-Path $JavaHome 'bin/javap.exe'
$cache=@{};$script:count=0
function Abi($glob,$type,$members){
 $key="$glob/$type"
 if(!$cache.ContainsKey($key)){
  $j=@(Get-ChildItem -LiteralPath $Mods -File|Where-Object {$_.Name -like $glob})
  if($j.Count -ne 1){throw "Expected one enabled $glob; got $($j.Count)"}
  $cache[$key]=(& $javap -p -s -classpath $j[0].FullName $type) -join "`n"
  if($LASTEXITCODE){throw "javap: $type"}
 }
 foreach($member in $members){if(!$cache[$key].Contains($member)){throw "Missing $type : $member"};$script:count++}
}
$P='net.minecraft.server.level.ServerPlayer';$I='net.minecraft.world.item.ItemStack'
Abi 'arcanegrapple-3.0.0-alpha[12].jar' 'arcane.Grapples' @("void releaseOdm($P)",'void input(')
Abi 'arcanegrapple-3.0.0-alpha[12].jar' 'arcane.legacy.Grapples' @("void cancel($P)")
Abi 'arcanegrapple-3.0.0-alpha[12].jar' 'arcane.OdmGates' @("boolean movementAllowed($P)","boolean allowed($P)")
Abi 'spiderman-1.3.0*.jar' 'pvp.spiderman.ability.SpiderAbilities' @("void motionInput($P, int, int, int)","void superJump($P, boolean, int, int)","void castSlot($P, int)",' GRIPS;')
Abi 'spiderman-1.3.0*.jar' 'pvp.spiderman.item.SpiderArmor' @("void toggle($P, $I)")
Abi 'spiderman-1.3.0*.jar' 'pvp.spiderman.ability.SkillActions' @("void execute($P, java.lang.String)")
Abi 'spiderman-1.3.0*.jar' 'pvp.spiderman.domain.DomainManager' @("void activate($P)")
Abi 'qinggong-1.1.1*.jar' 'pvp.Qinggong' @("boolean tryStartGroundJump($P)","boolean trySpendExtraJump($P, int)")
Abi 'hulk-*gamma*.jar' 'pvp.hulk.ability.GammaCombat' @(' states;',"boolean enemy($P, net.minecraft.world.entity.LivingEntity)")
Abi 'hulk-*gamma*.jar' 'pvp.hulk.ability.GammaCombat$State' @(' cast;')
Abi 'hulk-*gamma*.jar' 'pvp.hulk.ability.GammaCombat$Cast' @(' slot;',' due;',' origin;',' dir;')
Abi 'hulk-*gamma*.jar' 'pvp.hulk.ability.HulkSkillActions' @('boolean isInRoarCone(',' ROAR_RANGE;')
Abi 'ironman-1.2.0*.jar' 'pvp.ironman.ability.IronManAbilities' @("void firePalmLaser($P)","void stopFlight($P)",' FLIGHT_LOCK;',' THRUST;',"void startJetpackFlight($P)")
Abi 'witherstorm-1.0.0*.jar' 'pvp.witherstorm.WitherStormManager' @("void toggle($P, $I)",' active;')
$cfg=Get-Content -LiteralPath (Join-Path $here 'src/main/resources/pvpbattle.mixins.json') -Raw | ConvertFrom-Json
foreach($n in 'HolyBellSpiderMotionMixin','MatchWitherTransformMixin','MatchSpiderTransformMixin','HolyBellIronManCastMixin','HolyBellQinggongMixin'){
 if($cfg.mixins -notcontains $n){throw "server mixin missing: $n"};$script:count++
}
"PASS $count pack ABI and common mixin assertions (not an in-game test)"