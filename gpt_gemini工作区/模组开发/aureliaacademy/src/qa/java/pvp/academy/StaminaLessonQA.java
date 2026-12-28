package pvp.academy;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
@Mod.EventBusSubscriber(modid="aureliaacademy")
public final class StaminaLessonQA{
 static volatile int stage;static long start;static long count;static final float original=2.5f;
 static void check(String key,boolean ok){System.out.println("ACADEMY_STAMINA "+key+"="+ok);if(!ok)throw new AssertionError(key);}
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void tick(TickEvent.PlayerTickEvent e){
 if(!Boolean.getBoolean("academy.staminaqa")||e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
 var patch=Journey.stamina(p);if(patch==null)return;long now=p.server.overworld().getGameTime();
 if(stage==0&&p.tickCount>100){p.setGameMode(GameType.SURVIVAL);patch.setStamina(original);patch.setStaminaRegenAwaitTicks(30);check("snapshot_entry",Journey.start(p));
 var w=p.server.getLevel(Academy.DIM);check("synthetic_dimension_present",w!=null);
 var server=p.server;var dispatcher=server.getCommands();var source=server.createCommandSourceStack().withSuppressedOutput();dispatcher.performPrefixedCommand(source,"scoreboard objectives add alba dummy");dispatcher.performPrefixedCommand(source,"scoreboard players set #state alba 0");
 var hall=Coursebook.HALLS.get(1);int x=(int)hall.x(),z=(int)hall.z();
 for(int dx=-13;dx<=13;dx++)for(int dz=-11;dz<=11;dz++)w.setBlockAndUpdate(new BlockPos(x+dx,230,z+dz),Blocks.SMOOTH_STONE.defaultBlockState());
 p.teleportTo(w,hall.x(),231,hall.z(),0,0);check("real_hall_entry",Academy.beginHall(p,1,false));
 int k=0;for(var task:hall.tasks()){if(task.id().equals("dodge1"))break;k++;}
 check("expected_course_dodge1",k<hall.tasks().size());Journey.session(p).putInt("step",k);Academy.resetProof(p);Academy.send(p);
 check("loan_full_native_stamina",Math.abs(patch.getStamina()-patch.getMaxStamina())<.001f);
 count=p.getPersistentData().getLong(CombatLessons.DODGE);start=now;stage=1;return;}
 if(stage==1){var t=Academy.task(p);if(t!=null&&t.id().equals("dodge2")){check("real_first_dodge_proof",p.getPersistentData().getLong(CombatLessons.DODGE)==count+1);check("first_dodge_spent_native",patch.getStamina()<patch.getMaxStamina());stage=2;}}
 if(stage==2){var t=Academy.task(p);if(t!=null&&t.id().equals("target_lock")){check("real_second_dodge_proof",p.getPersistentData().getLong(CombatLessons.DODGE)==count+2);check("second_dodge_spent_native",patch.getStamina()<patch.getMaxStamina()-4);var out=p.server.overworld();Academy.dispose(p);Journey.restore(p);check("restored_exact_original_stamina",Math.abs(patch.getStamina()-original)<.001f);check("restored_native_regen_wait",patch.getStaminaRegenAwaitTicks()==30);check("no_active_escrow",!Academy.active(p));p.teleportTo(out,.5,80,.5,0,0);stage=3;System.out.println("ACADEMY_STAMINA_PASS");}}
 if(stage>0&&stage<3&&now-start>500)throw new AssertionError("lesson timeout");
 }
}
