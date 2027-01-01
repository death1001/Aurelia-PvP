package pvp.pvpbattle;

import java.util.*;
import java.io.File;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="pvpbattle")
public final class JanRoundWitness {
 static final BlockPos C=new BlockPos(13824,-7,-2848);
 static int phase,age,global,specAge,checks;static boolean end,photo; static Mob boss;static UUID first;
 static void ok(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("JAN_ROUND_OK "+(++checks)+" "+label);}
 static void next(){phase++;age=0;}
 static int score(MinecraftServer s,String name){var b=s.getScoreboard();return b.getOrCreatePlayerScore(name,b.getObjective("alba")).getScore();}
 static void cmd(MinecraftServer s,String cmd){s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput().withPermission(4),cmd);}
 static boolean loaded(MinecraftServer s){return s.overworld().areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(C).toLong());}
 static List<Mob> dukes(MinecraftServer s){return s.overworld().getEntitiesOfClass(Mob.class,new AABB(C).inflate(80),e->DukeCourtRound.TYPE.equals(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(e.getType()))&&e.isAlive());}
 static void press(MinecraftServer s,ServerPlayer p){
    var w=s.overworld();var floor=new BlockPos(13680,74,-2336);w.setBlockAndUpdate(floor,Blocks.QUARTZ_BLOCK.defaultBlockState());
    p.teleportTo(w,13680.5,75,-2335.5,180,0);p.setGameMode(GameType.ADVENTURE);
    p.getAbilities().invulnerable=true;p.onUpdateAbilities();
    s.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),"function alba:act4");
    ok(p.getTags().contains("al_ready"),"real ready action succeeded");
 }
 static void pressStart(MinecraftServer s,ServerPlayer p){
    var w=s.overworld();var button=EntityType.INTERACTION.create(w);button.moveTo(13680.5,75,-2337.5,0,0);button.addTag("al_btn5");button.addTag("al_hit");w.addFreshEntity(button);
    p.connection.handleInteract(ServerboundInteractPacket.createInteractionPacket(button,false,InteractionHand.MAIN_HAND));
 }
 static void visit(MinecraftServer s,ServerPlayer p){p.teleportTo(s.overworld(),C.getX()+.5,C.getY()+.05,C.getZ()+12.5,180,0);}
 static void capture(String name){var mc=Minecraft.getInstance();mc.execute(()->{try(var shot=Screenshot.takeScreenshot(mc.getMainRenderTarget())){shot.writeToFile(Path.of(System.getProperty("taotie.vfx.capture"),name+".png").toFile());}catch(Exception ex){throw new RuntimeException(ex);}});}
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
    if(e.phase!=TickEvent.Phase.END||end||!Boolean.getBoolean("aurelia.janRoundQA"))return;
    var s=e.getServer();var mc=Minecraft.getInstance();if(mc.player==null||s.getPlayerList().getPlayers().isEmpty())return;
    var p=s.getPlayerList().getPlayers().stream().filter(a->s.isSingleplayerOwner(a.getGameProfile())).findFirst().orElse(null);if(p==null)return;
    var w=s.overworld();age++;global++;
    try {
       if(global>3300||age>900)throw new AssertionError("Timeout phase "+phase+" age "+age+" state "+score(s,"#state")+" loaded="+loaded(s));
       switch(phase){
       case 0 -> {if(age<12)return;ok(s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().toString().contains("JanRoundInput"),"isolated fixture");ok(DukeCourtRound.center(w).distanceToSqr(13824.5,-7,-2847.5)<.001,"live save config read");ok(!loaded(s),"remote court is cold before host presses Start");press(s,p);next();}
       case 1 -> {if(age==6)pressStart(s,p);if(score(s,"#state")!=1)return;ok(true,"host interaction entered the production five-second countdown");next();}
       case 2 -> {if(!BattleManager.isRunning())return;ok(score(s,"#state")==2,"alba:timer -> open_match -> pvploot start -> alba:launch -> pvpbattle start");next();}
       case 3 -> {if(age<175)return;visit(s,p);next();}
       case 4 -> {if(!w.isPositionEntityTicking(C)||!loaded(s)||dukes(s).isEmpty())return;var ds=dukes(s);ok(ds.size()==1&&ds.get(0).getHealth()==1200,"late arrival finds exactly one full-health Duke");boss=ds.get(0);first=boss.getUUID();ok(boss.getPersistentData().getBoolean(DukeCourtRound.MANAGED),"managed UUID");if(!photo){photo=true;capture("court-visit");}boss.discard();next();}
       case 5 -> {if(dukes(s).isEmpty())return;ok(dukes(s).size()==1&&first.equals(dukes(s).get(0).getUUID()),"unexpected non-death removal recovers original UUID once");boss=dukes(s).get(0);boss.hurt(boss.damageSources().genericKill(),Float.MAX_VALUE);ok(boss.isDeadOrDying(),"normal server death path");next();}
       case 6 -> {if(age<65)return;ok(dukes(s).isEmpty(),"slain boss remains dead for this round");cmd(s,"function alba:reset");ok(!BattleManager.isRunning(),"production lobby reset");next();}
       case 7 -> {if(age<30)return;press(s,p);next();}
       case 8 -> {if(age==6)pressStart(s,p);if(!BattleManager.isRunning())return;ok(score(s,"#state")==2,"second real match start");visit(s,p);next();}
       case 9 -> {if(!w.isPositionEntityTicking(C)||!loaded(s)||dukes(s).isEmpty())return;var ds=dukes(s);ok(ds.size()==1&&!first.equals(ds.get(0).getUUID())&&ds.get(0).getHealth()==1200,"next lobby round has exactly one fresh full-health Duke");p.getAbilities().invulnerable=false;p.onUpdateAbilities();next();}
       case 10 -> {if(SpectateJanWitness.tick(s,specAge++)){capture("spectate-finish");next();}}
       case 11 -> {if(age<25)return;System.out.println("JAN_ROUND_AND_INPUT_PASS "+checks);end=true;mc.execute(mc::stop);}
       }
    }catch(Throwable ex){end=true;ex.printStackTrace();System.err.println("JAN_ROUND_AND_INPUT_FAIL phase="+phase+" "+ex);mc.execute(mc::stop);}
 }
}
