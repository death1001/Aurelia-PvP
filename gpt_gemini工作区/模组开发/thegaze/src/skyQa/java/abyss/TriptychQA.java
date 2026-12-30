package abyss;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
@Mod.EventBusSubscriber(modid="thegaze",value=Dist.CLIENT)
public final class TriptychQA{
 static int stage,ct,samples;static long compareAt;static float legacy;
 static net.minecraft.world.entity.ai.attributes.AttributeInstance attr(ServerPlayer p,String key){return java.util.Objects.requireNonNull(p.getAttribute(net.minecraftforge.registries.ForgeRegistries.ATTRIBUTES.getValue(new net.minecraft.resources.ResourceLocation(key))),key);}
 static boolean mage(){return Boolean.getBoolean("thegaze.mage.qa");}static volatile int request,ready,validated;static double x,y,z;static Cow marked,plain,ally;
 static boolean active(){return Boolean.getBoolean("thegaze.triptych.qa");}
 static void ok(boolean yes,String m){if(!yes)throw new IllegalStateException("GAZE FAIL "+m);System.out.println("GAZE PASS "+m);}
 static void hp(Cow t,double h,String m){ok(Math.abs(t.getHealth()-h)<.01,m+" actual="+t.getHealth());}
 static Cow cow(ServerPlayer p,double dx,double dz){var l=p.serverLevel();var b=EntityType.COW.create(l);b.setNoAi(true);b.setPersistenceRequired();b.moveTo(x+dx,y,z+dz,180,0);b.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);b.setHealth(100);l.addFreshEntity(b);return b;}
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent ev){
  if(!active()||ev.phase!=TickEvent.Phase.END||!ev.getServer().isSingleplayer()||ev.getServer().getPlayerCount()!=1||!ev.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().equals("GazeTriptych"))return;
  var p=ev.getServer().getPlayerList().getPlayers().get(0);var w=p.serverLevel();
  if(stage==0){
    x=p.getBlockX()+.5;y=84;z=p.getBlockZ()+.5;w.setDayTime(6000);w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
    for(int i=-15;i<=15;i++)for(int j=-7;j<=17;j++)w.setBlockAndUpdate(BlockPos.containing(x+i,y-1,z+j),(i%5==0||j%5==0?Blocks.POLISHED_ANDESITE:Blocks.STONE_BRICKS).defaultBlockState());
    p.teleportTo(w,x,y,z,0,6);p.setGameMode(GameType.SURVIVAL);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Gaze.STAFF.get()));EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class).toEpicFightMode(true);
    marked=cow(p,0,6);plain=cow(p,3,6);ally=cow(p,-3,6);
    var score=w.getScoreboard();var t=score.addPlayerTeam("gazeqa");score.addPlayerToTeam(p.getScoreboardName(),t);score.addPlayerToTeam(ally.getScoreboardName(),t);
    p.setYRot(180);ok(GazeSkills.aim(p)==null,"no target");GazeSkills.cast(p,0);ok(GazeSkills.left(p,0)==0,"miss free");
    p.setYRot(0);w.setBlockAndUpdate(BlockPos.containing(x,y+1,z+2),Blocks.STONE.defaultBlockState());ok(GazeSkills.aim(p)==null,"wall blocks mark");w.setBlockAndUpdate(BlockPos.containing(x,y+1,z+2),Blocks.AIR.defaultBlockState());
    ok(GazeSkills.aim(p)==marked,"nearest legal target");ok(!GazeSkills.can(p,ally),"party protected");
    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.STICK));GazeSkills.cast(p,0);ok(GazeSkills.left(p,0)==0,"wrong item rejects cast");p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Gaze.STAFF.get()));
    if(mage())attr(p,"playerstats:crit_chance").setBaseValue(0);stage=1;ready=1;
  }
  if(stage==1&&GazeSkills.left(p,0)>0){hp(marked,90,"Z 10");hp(ally,100,"Z ignores ally");ok(GazeSkills.left(p,0)<=160,"Z<=8s");
    ok(GazeSkills.marks.containsKey(new GazeSkills.Link(p.getUUID(),marked.getUUID())),"owned mark");ok(!GazeSkills.marks.containsKey(new GazeSkills.Link(UUID.randomUUID(),marked.getUUID())),"other player has no mark");GazeSkills.cast(p,0);hp(marked,90,"duplicate rejected");stage=2;validated=1;}
  if(stage==2&&GazeSkills.left(p,1)>0){hp(marked,72,"X marked 18");hp(plain,88,"X unmarked 12");hp(ally,100,"X ignores ally");ok(!GazeSkills.locks.isEmpty(),"sprint lock held");stage=3;validated=2;}
  if(stage==3&&GazeSkills.left(p,2)>0){stage=4;validated=3;}
  if(stage==4&&marked.getHealth()<70){hp(marked,58,"C delayed 14");hp(plain,74,"C delayed unmarked 14");hp(ally,100,"C ignores ally");ok(GazeSkills.left(p,2)<=2400&&GazeSkills.left(p,2)>2200,"C cooldown 120s");ok(!marked.getPersistentData().contains("thegaze_impact_owner"),"C scoped owner cleaned");ok(GazeSkills.locks.isEmpty(),"X sprint restored");ok(GazeSkills.marks.isEmpty(),"4s marks expired");stage=5;validated=4;
    if(mage()){
      attr(p,"playerstats:staff_damage_bonus").setBaseValue(.87);attr(p,"puffish_attributes:magic_damage").addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(UUID.randomUUID(),"qa magic",.14,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL));
      net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Finish(p,p.getMainHandItem(),0,p.getMainHandItem()));
      compareAt=Gaze.now(p)+40;stage=6;
    }}
   if(stage==6&&Gaze.now(p)>=compareAt){
      plain.setHealth(100);plain.invulnerableTime=0;plain.hurt(plain.damageSources().magic(),14);legacy=100-plain.getHealth();
      ok(Math.abs(legacy-29.8452)<.03,"old C finished-item hook + 14 raw = "+legacy);
      plain.setHealth(100);plain.invulnerableTime=0;
      GazeDamageContext.run(plain,p,true,()->plain.hurt(plain.damageSources().magic(),14));ok(GazeDamageContext.skyOwner(plain)==null,"scoped resolver popped");ok(Math.abs(100-plain.getHealth()-legacy)<.01,"new C equals legacy baseline");
      for(float base:new float[]{10,12,18}){plain.setHealth(100);GazeSkills.hurt(p,plain,base);ok(Math.abs(100-plain.getHealth()-base*1.87*1.14)<.04,"staves x1.87 magic x1.14 base="+base+" final="+(100-plain.getHealth()));}
      plain.setHealth(100);plain.invulnerableTime=0;plain.hurt(plain.damageSources().magic(),FearJudgment.extra(14));hp(plain,96.5,"judgment outside scaling");
      stage=7;validated=5;
   }
 }
 static void shot(String name){var mc=Minecraft.getInstance();Screenshot.grab(new java.io.File(System.getProperty("taotie.vfx.capture",".")),name+".png",mc.getMainRenderTarget(),c->{});System.out.println("GAZE SHOT "+name);}
 static void press(int k){KeyMapping.click(Sigils.KEYS[k].getKey());}
 static void hud() throws Exception{Class<?> a=Class.forName("pvp.hud.client.WeaponBridge");var f=a.getDeclaredMethod("read",Minecraft.class);f.setAccessible(true);Object track=f.invoke(null,Minecraft.getInstance());ok(track!=null,"weapon HUD cache present");var src=track.getClass().getDeclaredMethod("source");src.setAccessible(true);ok(src.invoke(track).equals("thegaze"),"gaze HUD bridge");var show=Class.forName("pvp.hud.client.BattlePanel").getDeclaredMethod("showing",Minecraft.class);show.setAccessible(true);ok((Boolean)show.invoke(null,Minecraft.getInstance()),"unified combat panel drawing");}
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e) throws Exception{
   if(!active()||e.phase!=TickEvent.Phase.END||ready!=1)return;var m=Minecraft.getInstance();if(m.player==null||m.screen!=null||!GazeSkills.holding(m.player)||request==9)return;
   ct++;if(ct==12){m.options.hideGui=false;m.options.setCameraType(CameraType.FIRST_PERSON);
      var result=m.gameMode.useItem(m.player,InteractionHand.MAIN_HAND);ok(!m.player.isUsingItem(),"RMB no longer channels");}
   if(ct==38){hud();shot("01-ready");press(0);request=1;}
   if(request==1&&validated>=1&&Sigils.eyes.size()>0&&++samples>=9){hud();shot("02-eye-mark");press(1);request=2;samples=0;}
   if(request==2&&validated>=2&&!Sigils.pulses.isEmpty()&&++samples>=6){shot("03-ring");press(2);request=3;samples=0;}
   if(request==3&&validated>=3&&++samples>=8){m.player.setYRot(-17);m.player.yRotO=-17;m.player.setXRot(-34);m.player.xRotO=-34;request=4;}
   if(request==4&&validated>=4){shot("04-eclipse");ok(Sigils.cds[2]>0,"C client cooldown visible");request=5;samples=0;}
   if(request==5&&(!mage()||validated>=5)&&++samples>=18){System.out.println("GAZE TRIPTYCH COMPLETE");request=9;m.stop();}
   if(ct>370&&request!=9){throw new IllegalStateException("GAZE QA timeout stage="+stage+" ct="+ct+" request="+request+" validated="+validated);}
 }
}