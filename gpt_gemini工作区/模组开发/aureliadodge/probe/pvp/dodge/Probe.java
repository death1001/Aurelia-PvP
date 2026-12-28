package pvp.dodge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import yesman.epicfight.skill.*;
import yesman.epicfight.gameasset.EpicFightSkills;
@Mod.EventBusSubscriber(modid=Dodge.ID) public final class Probe{
 static long base=-1;static net.minecraft.world.entity.monster.Zombie zombie;static float fee;
 static void check(String name,boolean ok){System.out.println("STAMINA_QA "+name+"="+ok);if(!ok)throw new AssertionError(name);}
 static boolean same(float a,float b){return Math.abs(a-b)<=.001f;}
 @SubscribeEvent public static void server(TickEvent.PlayerTickEvent e){
 if(!Boolean.getBoolean("dodge.qa")||e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
 long n=Server.now(p);if(base<0&&p.tickCount>100){base=n;var w=p.serverLevel();int y=Math.max(79,p.getBlockY()-1);
 for(int x=-10;x<=10;x++)for(int z=-10;z<=10;z++)w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.SMOOTH_STONE.defaultBlockState());
 p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.connection.teleport(.5,y+1,.5,0,0);p.setHealth(20);p.removeAllEffects();zombie=EntityType.ZOMBIE.create(w);zombie.setNoAi(true);zombie.setSilent(true);zombie.setPos(8,y+1,8);w.addFreshEntity(zombie);return;}
 if(base<0)return;long t=n-base;var pp=Server.patch(p);if(pp==null)return;
 if(t==15){check("default_granted",Server.eligible(p,Server.slot(pp)));p.invulnerableTime=0;float h=p.getHealth();p.hurt(p.damageSources().indirectMagic(zombie,zombie),2);check("baseline_magic",p.getHealth()<h);}
 if(t==45){fee=Server.cost(pp);System.out.println("STAMINA_QA native_max="+pp.getMaxStamina()+" fee="+fee);check("finite_realistic_cost",fee>=4&&fee<=pp.getMaxStamina());pp.setStamina(fee-.25f);pp.resetActionTick();float v=pp.getStamina();long c=Server.castCount(p);check("insufficient_rejected",!Server.cast(p,1,1));check("failure_unchanged",same(v,pp.getStamina())&&Server.castCount(p)==c);}
 if(t==50){pp.setStamina(fee);p.invulnerableTime=0;p.hurtTime=0;float h=p.getHealth();check("exact_cost_accepted",Server.intent(p,1,1,1));check("exact_cost_to_zero",same(pp.getStamina(),0));check("native_recovery_wait",pp.getStaminaRegenAwaitTicks()==30);check("same_sequence_rejected",!Server.intent(p,1,1,1));p.hurt(p.damageSources().indirectMagic(zombie,zombie),2);check("magic_window",p.getHealth()==h);}
 if(t==55){p.invulnerableTime=0;float h=p.getHealth();p.hurt(p.damageSources().mobAttack(zombie),2);check("tick5_immune",p.getHealth()==h);}
 if(t==56){p.invulnerableTime=0;float h=p.getHealth();p.hurt(p.damageSources().mobAttack(zombie),2);check("tick6_restored",p.getHealth()<h);pp.setStamina(fee);check("short_gap_rejected",!Server.intent(p,1,0,2));check("gap_no_charge",same(pp.getStamina(),fee));pp.setStamina(0);}
 if(t==65){check("no_early_native_regen",same(pp.getStamina(),0));pp.setStamina(pp.getMaxStamina());float v=pp.getStamina();check("stale_replay_after_window_rejected",!Server.intent(p,1,1,1));check("stale_replay_no_charge",same(pp.getStamina(),v));pp.setStamina(0);}
 if(t==105){check("native_regen_resumed",pp.getStamina()>0);}
 if(t==112){var guard=pp.getSkill(SkillSlots.GUARD);guard.setSkill(EpicFightSkills.GUARD);pp.setStamina(fee+1);float v=pp.getStamina();check("native_guard_consumes",pp.consumeForSkill(EpicFightSkills.GUARD,Skill.Resource.STAMINA,2f));check("native_guard_shared_pool",same(pp.getStamina(),v-2));check("guard_cost_prevents_dodge",!Server.cast(p,1,0));}
 if(t==122){pp.setStamina(pp.getMaxStamina());check("new_intent_accepted",Server.intent(p,1,0,2));check("actual_cost_matches",same(pp.getStamina(),pp.getMaxStamina()-fee));}
 if(t==133){float v=pp.getStamina();int wait=pp.getStaminaRegenAwaitTicks();Server.leave(new PlayerEvent.PlayerLoggedOutEvent(p));pp.setStamina(pp.getMaxStamina());Server.login(new PlayerEvent.PlayerLoggedInEvent(p));check("simulated_logout_login_native_value",same(v,pp.getStamina())&&wait==pp.getStaminaRegenAwaitTicks());Server.dim(new PlayerEvent.PlayerChangedDimensionEvent(p,Level.OVERWORLD,Level.NETHER));check("dimension_callback_no_refill",same(v,pp.getStamina()));}
 if(t==150){pp.setStamina(pp.getMaxStamina());pp.setStaminaRegenAwaitTicks(0);p.setHealth(p.getMaxHealth());System.out.println("STAMINA_QA SERVER_DONE count="+Server.castCount(p));}
 if(t==160){p.setDeltaMovement(Vec3.ZERO);p.connection.teleport(.5,p.getY(),.5,0,0);}
 }
}