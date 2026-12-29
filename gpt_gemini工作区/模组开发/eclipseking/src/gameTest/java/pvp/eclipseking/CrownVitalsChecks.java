package pvp.eclipseking;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.gametest.*;
import static pvp.eclipseking.TrialChecks.check;
@GameTestHolder("eclipseking") @PrefixGameTestTemplate(false)
public final class CrownVitalsChecks {
 @GameTest(template="eclipsekit") public static void unifiedLegacyResume(GameTestHelper h){
   var p=MeleeChecks.king(h);var r=Regalia.of(p);
   // Simulate the old 20hp projection, then load an active old-save crown ledger.
   CrownVitality.clear(p);p.setHealth(10);r.d.putFloat("hp",350.5f);KingCombat.resume(p);
   check(!r.d.contains("hp")&&p.getHealth()==350.5f&&p.getMaxHealth()==700,"legacy ledger imported exactly");
   p.setHealth(222);KingCombat.resume(p);check(p.getHealth()==222&&r.hp()==222,"resume does not refill");
   var self=HudChannel.make(p,p,HudChannel.KING,0,0);var hunter=HudChannel.make(p,p,HudChannel.HUNTER,1,0);
   check(self.hp()==222&&hunter.hp()==222&&self.max()==p.getMaxHealth()&&hunter.max()==self.max(),"same source for both audiences");
   Transformation.end(p);check(p.getHealth()>0&&p.getHealth()<7&&p.getMaxHealth()==20,"safe proportional exit");h.succeed();
 }
 @GameTest(template="eclipsekit") public static void largeRaidSaveCycle(GameTestHelper h){
   var p=TrialChecks.actor(h);var normal=TrialChecks.actor(h);var a=normal.getAttribute(Attributes.MAX_HEALTH);
   a.setBaseValue(42);check(Transformation.equip(p,null,false,null,20)==null,"large raid");
   p.setHealth(1891.5f);CompoundTag save=p.saveWithoutId(new CompoundTag());check(save.getFloat("Health")==1891.5f,"vanilla float persisted");
   var restored=TrialChecks.actor(h);restored.load(save);check(restored.getHealth()==1891.5f&&restored.getMaxHealth()==2300,"load attributes before Health");
   check(normal.getMaxHealth()==42,"unrelated player untouched");KingCombat.resume(restored);check(restored.getHealth()==1891.5f,"no refill after disk load");Transformation.end(restored);Transformation.end(p);h.succeed();
 }
 @GameTest(template="eclipsekit") public static void zeroIsNotResurrectedOnOrdinaryDeath(GameTestHelper h){
   var p=MeleeChecks.king(h);p.setHealth(0);new Guards().death(new net.minecraftforge.event.entity.living.LivingDeathEvent(p,p.damageSources().genericKill()));
   check(!Transformation.pending(p)&&p.getHealth()==0&&p.getMaxHealth()==20,"outside arena real death is not canceled by king");h.succeed();
 }
}
