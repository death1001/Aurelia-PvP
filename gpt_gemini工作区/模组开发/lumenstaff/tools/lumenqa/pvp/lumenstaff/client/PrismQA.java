package pvp.lumenstaff.client;
import java.io.File;
import java.util.*;
import java.lang.reflect.Field;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.lumenstaff.*;
/** Opt-in lightweight real-game QA; forbidden in release. */
@Mod.EventBusSubscriber(modid="lumenstaff",value=Dist.CLIENT)
public class PrismQA {
 static boolean impactShot;static int t,cam,wait;static Husk one,two,occluded,runner,second,ally;static final List<String> failures=new ArrayList<>();
 static void check(String k,boolean v){System.out.println("PRISM_QA "+k+"="+v);if(!v)failures.add(k);}
 static Object field(Object o,String k)throws Exception{Field f=o.getClass().getDeclaredField(k);f.setAccessible(true);return f.get(o);}
 static List<?> orbs(ServerPlayer sp)throws Exception{Field f=Spells.class.getDeclaredField("states");f.setAccessible(true);return (List<?>)field(((Map<?,?>)f.get(null)).get(sp.getUUID()),"orbs");}
 static Husk mob(ServerLevel l,double x,double z){var e=EntityType.HUSK.create(l);e.setNoAi(true);e.setSilent(true);e.moveTo(x,86,z,0,0);l.addFreshEntity(e);return e;}
 static java.util.Set<Integer> volleyIds=new java.util.HashSet<>();static java.util.Set<Float> beamDeltas=new java.util.HashSet<>();static float prevBeamHp=120;static int runnerHits;static float lastHp=20;static boolean lockSeen,swapSeen;
 static void server(ServerPlayer sp,int q)throws Exception{
    ServerLevel l=sp.serverLevel();
    if(q==1){l.setDayTime(5200);l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
      for(int x=-10;x<=13;x++)for(int z=-5;z<=25;z++)l.setBlockAndUpdate(new BlockPos(x,85,z),((x%4==0||z%4==0)?Blocks.STONE_BRICKS:Blocks.ANDESITE).defaultBlockState());
      sp.teleportTo(l,.5,86,.5,0,0);sp.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(LumenStaff.PIERCER.get()));sp.inventoryMenu.broadcastChanges();
      one=mob(l,.5,8);two=mob(l,.5,15);
      for(var dummy:List.of(one,two)){dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(120);dummy.setHealth(120);}
      var c=new ArmorStand(l,10,88,9);c.setInvisible(true);c.setNoGravity(true);c.moveTo(10,88,9,90,6);l.addFreshEntity(c);cam=c.getId();
    }
    if(q==25)check("staff-held",StaffHand.active(sp));
    if(q>=27&&q<106){float hp=one.getHealth();if(hp<prevBeamHp)beamDeltas.add(prevBeamHp-hp);prevBeamHp=hp;}
    if(q==108){System.out.println("PRISM_QA beam_health_decrements="+beamDeltas);check("pierced-two-enemies",one.getHealth()<120&&two.getHealth()<120);one.discard();two.discard();}
    if(q==118){
       // Occluded enemy is closer than the moving target; targets behind stone must lose priority.
       for(int y=86;y<=90;y++)for(int x=-6;x<=-2;x++)l.setBlockAndUpdate(new BlockPos(x,y,4),Blocks.STONE.defaultBlockState());
       for(int x=-6;x<=-2;x++)for(int y=85;y<=90;y++)for(int z=4;z<=7;z++){
           if(x==-6||x==-2||y==85||y==90||z==4||z==7)l.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState());
       }
       occluded=mob(l,-4,5.6);runner=mob(l,3,14);second=mob(l,5,22);ally=mob(l,-.2,5);
       var team=l.getScoreboard().addPlayerTeam("prismqa");l.getScoreboard().addPlayerToTeam(sp.getScoreboardName(),team);l.getScoreboard().addPlayerToTeam(ally.getScoreboardName(),team);
    }
    if(q>=120&&q<145&&runner!=null)runner.moveTo(3+(q-120)*.055,86,14);
    if(q>=120&&q<215){
       for(Object o:orbs(sp)){
         volleyIds.add((int)field(o,"id"));
         try{Object tgt=field(o,"lock");if(tgt==runner)lockSeen=true;if(q>144&&tgt==second)swapSeen=true;}
         catch(NoSuchFieldException baseline){}
       }
    }
    if(q==145)runner.discard();
    if(q==218){check("eight-projectiles-despite-double-Z",volleyIds.size()==8);check("ally-unhurt",ally.getHealth()==20);check("wall-shielded",occluded.getHealth()==20);check("reacquired-and-hit-after-despawn",second.getHealth()<20);
       System.out.println("PRISM_QA observedFirstLock="+lockSeen+" observedNewLock="+swapSeen+" finalSecondaryHP="+second.getHealth());
       if(Boolean.getBoolean("prism.after")){check("visible-lock",lockSeen);check("reacquired-lock",swapSeen);}
       System.out.println("PRISM_QA projectileIds="+volleyIds.size()+" confirmedImpactShot="+impactShot);
    }
    if(q==243){check("orb-expiry-clean",orbs(sp).isEmpty());System.out.println("PRISM_QA FINISHED failureCount="+failures.size());}
 }
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
    if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();
    if(mc.player==null||mc.level==null||mc.getSingleplayerServer()==null||(++wait<5)|| (t==0&&mc.screen!=null))return;
    var p=mc.player;var host=mc.getSingleplayerServer();var uuid=p.getUUID();mc.options.pauseOnLostFocus=false;int q=++t;
    host.execute(()->{try{var sp=host.getPlayerList().getPlayer(uuid);if(sp!=null)server(sp,q);}catch(Exception ex){ex.printStackTrace(); failures.add("exception"+q);}});
    if(q==5){mc.options.setCameraType(CameraType.FIRST_PERSON);p.setYRot(0);p.setXRot(0);}
    if(q>=30&&q<=102&&q%4==0)StaffNet.NET.sendToServer(new StaffNet.Hold(true));
    if(q==103)StaffNet.NET.sendToServer(new StaffNet.Hold(false));
    if(q==68||q==122){var a=mc.level.getEntity(cam);if(a!=null){mc.setCameraEntity(a);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);}}
    if((q>=68&&q<=108)||q>=122){var a=mc.level.getEntity(cam);if(a!=null){a.setYRot(90f);a.yRotO=90f;a.setXRot(7f);a.xRotO=7f;}}
    if(q==109){mc.setCameraEntity(p);mc.options.setCameraType(CameraType.FIRST_PERSON);}
    if(q==120||q==129)StaffNet.NET.sendToServer(new StaffNet.Key(1));
    String name=switch(q){case 49->"01-first";case 80->"02-side";case 85->"03-side-hit";case 128->"04-orbs";case 142->"05-track";case 156->"06-retarget";default->null;};
    if(q>=73&&q<=99&&!impactShot){
        try{Field f=LightRenderer.class.getDeclaredField("effects");f.setAccessible(true);
            if(((Map<?,?>)f.get(null)).values().stream().anyMatch(v->((LightRenderer.Effect)v).kind()==12)){
                impactShot=true;name="07-confirmed-hit";
            }
        }catch(Exception problem){throw new IllegalStateException(problem);}
    }
    if(name!=null)Screenshot.grab(new File(System.getProperty("taotie.vfx.capture",mc.gameDirectory.toString())),name+".png",mc.getMainRenderTarget(),m->{});
    if(q==248)mc.stop();
 }
}
