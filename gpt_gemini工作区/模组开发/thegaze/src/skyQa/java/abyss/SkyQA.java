package abyss;

import java.io.File;
import java.util.*;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// Test-only harness, never included in the production jar.
@Mod.EventBusSubscriber(modid="thegaze",value=Dist.CLIENT)
public final class SkyQA {
  static int x,y,z,st,ct,indoor,shots; static volatile boolean ready;
  static volatile boolean logicStart,logicComplete;
  static boolean fearShot;
  static int logicAge;
  static double baseline;
  static final java.util.UUID OTHER_SPEED=java.util.UUID.fromString("eb70dd97-320f-4569-9a65-d82ca0e7bf59");
  static boolean casting,observed,done,inside;
  static final File OUT=new File(System.getProperty("taotie.vfx.capture","."));
  static final List<Integer> sample=new ArrayList<>();
  @SubscribeEvent public static void stage(TickEvent.ServerTickEvent e) {
    if(!Boolean.getBoolean("thegaze.sky.qa") || !e.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().equals("GazeTrial") || e.phase!=TickEvent.Phase.END || !e.getServer().isSingleplayer() || e.getServer().getPlayerCount()!=1)return;
    var p=e.getServer().getPlayerList().getPlayers().get(0);
    if(logicStart&&!logicComplete){logic(p);return;}
    if(++st!=35)return;
    var l=p.serverLevel(); x=p.getBlockX();z=p.getBlockZ(); y=Math.min(l.getMaxBuildHeight()-14,p.getBlockY()+5);
    l.setDayTime(7200);l.setWeatherParameters(15000,0,false,false);
    for(int i=-13;i<=13;i++)for(int k=-4;k<=16;k++)
       l.setBlockAndUpdate(new BlockPos(x+i,y-1,z+k),((i%5==0||k%5==0)?Blocks.POLISHED_ANDESITE:Blocks.STONE_BRICKS).defaultBlockState());
    for(int[] o:new int[][]{{-8,7,9},{5,10,5},{10,1,7},{-7,-3,6}}) {
      for(int j=0;j<o[2];j++)for(int i=0;i<2;i++)for(int k=0;k<2;k++)
        l.setBlockAndUpdate(new BlockPos(x+o[0]+i,y+j,z+o[1]+k),(j==o[2]-1?Blocks.CHISELED_STONE_BRICKS:Blocks.STONE_BRICKS).defaultBlockState());
    }
    for(int i=0;i<5;i++)for(int j=0;j<5;j++)for(int k=0;k<5;k++){
      boolean edge=i==0||i==4||j==4||k==0||k==4;
      if(edge)l.setBlockAndUpdate(new BlockPos(x+13+i,y+j,z+k),Blocks.STONE_BRICKS.defaultBlockState());
    }
    l.setBlockAndUpdate(new BlockPos(x+15,y+3,z+2),Blocks.LANTERN.defaultBlockState());
    p.teleportTo(l,x+.5,y,z+.5,-17,-22);
    p.setGameMode(GameType.CREATIVE);p.getInventory().clearContent();
    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Gaze.STAFF.get()));
    ready=true;
  }
  static void need(boolean v,String name){if(!v)throw new AssertionError("DREAD QA "+name);System.out.println("DREAD QA PASS "+name);}
  static void logic(net.minecraft.server.level.ServerPlayer p){
    var l=p.serverLevel();int a=logicAge++;
    if(a==0){
      var fake=net.minecraftforge.common.util.FakePlayerFactory.get(l,new com.mojang.authlib.GameProfile(UUID.fromString("2bf1247f-cceb-482d-b786-6aff9d77dacc"),"GazeWitness"));
      fake.setGameMode(GameType.SURVIVAL);p.setGameMode(GameType.SURVIVAL);
      p.teleportTo(l,x+.5,y,z+.5,-17,-34);p.setHealth(20f);
      var strike=new Gaze.Strike(l,fake.getUUID(),fake.getId(),p.position(),l.getGameTime()+40);
      var c=new FearJudgment.Cast(strike);
      need(FearJudgment.engaged(p),"open sky cone");
      need(FearJudgment.extra(14)==3.5f&&FearJudgment.extra(100)==8f&&FearJudgment.extra(-1)==0,"damage fraction/cap");
      for(int i=1;i<=10;i++)need(FearJudgment.observe(c,fake,p)==i,"accumulate "+i);
      p.setYRot(80);need(!FearJudgment.engaged(p),"look away");
      need(FearJudgment.observe(c,fake,p)==8,"decay two");
      for(int i=0;i<10;i++)FearJudgment.observe(c,fake,p);
      need(c.progress().isEmpty()&&p.getHealth()==20f,"look away never hits");
      p.setYRot(-17);
      p.teleportTo(l,x+15.5,y,z+2.5,-17,-34);
      need(!FearJudgment.engaged(p),"solid roof blocks ray");
      for(int i=0;i<20;i++)need(FearJudgment.observe(c,fake,p)==0,"roof "+i);
      p.teleportTo(l,x+.5,y,z+.5,-17,-34);
      var board=l.getScoreboard();var team=board.addPlayerTeam("GazeQaAlly");board.addPlayerToTeam(fake.getScoreboardName(),team);board.addPlayerToTeam(p.getScoreboardName(),team);
      need(FearJudgment.observe(c,fake,p)==0&&p.getHealth()==20f,"friendly protected");board.removePlayerTeam(team);
      p.setGameMode(GameType.CREATIVE);need(FearJudgment.observe(c,fake,p)==0,"creative protected");p.setGameMode(GameType.SPECTATOR);need(FearJudgment.observe(c,fake,p)==0,"spectator protected");p.setGameMode(GameType.SURVIVAL);
      for(int i=1;i<16;i++)need(FearJudgment.observe(c,fake,p)==i,"threshold "+i);
      need(FearJudgment.observe(c,fake,p)==-1&&Math.abs(p.getHealth()-16.5)<.001,"one 3.5HP hit at sixteen");
      for(int i=0;i<30;i++)FearJudgment.observe(c,fake,p);
      need(Math.abs(p.getHealth()-16.5)<.001,"only once per cast");
      var attr=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
      attr.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(OTHER_SPEED,"QA independent buff",.10,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL));
      baseline=attr.getValue();p.setHealth(20);p.setSprinting(true);
      try{var method=Gaze.class.getDeclaredMethod("punish",net.minecraft.server.level.ServerPlayer.class,net.minecraft.world.entity.LivingEntity.class);method.setAccessible(true);method.invoke(null,fake,p);}
      catch(Exception e){throw new RuntimeException(e);}
      need(!p.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)&&!p.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS),"no blindness/darkness");
      need(Math.abs(p.getHealth()-6f)<.001,"unchanged 14HP primary");
      need(!p.isSprinting(),"dread cancels sprint immediately");
      need(Math.abs(attr.getValue()-baseline*.8)<.0001,"multiplicative speed -20%");
    }
    if(a==10){var attr=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);need(attr.getModifier(FearJudgment.SPEED_ID)!=null,"dread present before expiration");}
    if(a==42){var attr=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
      need(attr.getModifier(FearJudgment.SPEED_ID)==null&&attr.getModifier(OTHER_SPEED)!=null,"fear expires, independent modifier remains");
      need(Math.abs(attr.getValue()-baseline)<.0001,"speed restored");p.setSprinting(true);
    }
    if(a==43){need(p.isSprinting(),"sprint allowed after expiration");p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).removeModifier(OTHER_SPEED);logicComplete=true;}
  }
  static float age(){try{var m=Client.class.getDeclaredMethod("age",float.class);m.setAccessible(true);return (float)m.invoke(null,0f);}
    catch(Exception e){throw new RuntimeException(e);}}
  static void camera(float yaw,float pitch){var p=Minecraft.getInstance().player;p.setYRot(yaw);p.setXRot(pitch);p.yRotO=yaw;p.xRotO=pitch;}
  static void tp(boolean in){var m=Minecraft.getInstance();var s=m.getSingleplayerServer();s.execute(()->{
    var p=s.getPlayerList().getPlayers().get(0);p.teleportTo(p.serverLevel(),x+(in?15.5:.5),y,z+(in?2.5:.5),-17,in?-50:-22);
  });}
  static void shot(String tag){var m=Minecraft.getInstance();Screenshot.grab(OUT,tag+".png",m.getMainRenderTarget(),c->{});
    System.out.printf(Locale.ROOT,"SKYQA shot=%s age=%.1f fps=%d graphics=%s yaw=%.1f pos=%s%n",tag,age(),m.getFps(),m.options.graphicsMode().get(),m.player.getYRot(),m.player.blockPosition());shots++;}
  @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
    var m=Minecraft.getInstance(); if(e.phase!=TickEvent.Phase.END||!ready||m.player==null||m.level==null||m.gameMode==null||done)return;
    if(logicStart){
      m.options.hideGui=false;
      if(!fearShot&&logicAge>=18&&logicAge<35){fearShot=true;shot("07-dread-hud");}
      if(logicComplete){System.out.println("DREAD QA complete");done=true;m.stop();}
      return;
    }
    if(++ct==10){m.options.hideGui=true;m.options.setCameraType(CameraType.FIRST_PERSON);camera(-17,-22);}
    if(ct==64)shot("01-before");
    if(ct==72){
      if(!m.player.getMainHandItem().is(Gaze.STAFF.get()))throw new AssertionError("wrong held item");
      m.options.keyUse.setDown(true);
      var result=m.gameMode.useItem(m.player,InteractionHand.MAIN_HAND);
      System.out.println("SKYQA real held use "+result);
      casting=true;
    }
    if(casting){
      float t=age(); if(t>=0){observed=true; m.options.keyUse.setDown(false);}
      if(observed && t>=0)sample.add(m.getFps());
      if(t>=44&&shots==1)shot("02-eye");
      if(t>=50&&shots==2)camera(78,-20);
      if(t>=58&&shots==2)shot("03-turned");
      if(t>=64&&shots==3&&!inside){tp(true);inside=true;}
      if(t>=78&&shots==3&&Math.abs(m.player.getX()-(x+15.5))<1)shot("04-under-roof");
      if(t>=84&&shots==4&&inside){tp(false);inside=false;}
      if(t>=96&&shots==4)shot("05-fade");
      if(observed&&t<0&&shots==5&&++indoor==12){
        shot("06-restored"); Collections.sort(sample);
        System.out.println("SKYQA complete samples="+sample.size()+" medianClientFps="+sample.get(sample.size()/2));
        logicStart=true;
      }
    }
    if(ct>385){System.out.println("SKYQA incomplete shots="+shots+" age="+age());done=true;m.stop();}
  }
}
