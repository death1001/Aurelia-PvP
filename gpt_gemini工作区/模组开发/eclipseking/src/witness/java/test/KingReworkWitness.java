package test;
import java.io.File;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.eclipseking.*;
import pvp.pvpbattle.BattleManager;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

@Mod.EventBusSubscriber(modid="crownwitness",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
@SuppressWarnings({"rawtypes","unchecked"})
public final class KingReworkWitness {
 static final boolean ON=Boolean.getBoolean("king.rework.verify");
 static final UUID A=JudgmentWitness.A,B=JudgmentWitness.B;
 static final Class<?> REG=cl("pvp.eclipseking.Regalia"),RS=cl("pvp.eclipseking.RoyalSkills"),RET=cl("pvp.eclipseking.Retainers"),J=cl("pvp.pvpbattle.Judgment");
 static ServerPlayer king;static Vec3 center=new Vec3(JudgmentWitness.CX,81,JudgmentWitness.CZ);
 static int checks,stage,t,entry,castAt,spawnAt,pulses;static float savedHp;static long vCD;static int requestedSun;static Zombie mob;
 static List<Cow> ring=new ArrayList<>();static List<Float> melee=new ArrayList<>(),ranged=new ArrayList<>(),pulseAmounts=new ArrayList<>();
 static volatile boolean stop,runMotion,runInventory,motionOK,inventoryOK;static volatile int cmd,shot;static int captureDelay,captureId;static Method mouse;static boolean release;
 static Class<?> cl(String s){try{return Class.forName(s);}catch(Exception e){throw new ExceptionInInitializerError(e);}}
 static Object call(Class<?> c,String name,Class<?>[] args,Object... vals)throws Exception{var m=c.getDeclaredMethod(name,args);m.setAccessible(true);return m.invoke(null,vals);}
 static Field f(Class<?> c,String name)throws Exception{var f=c.getDeclaredField(name);f.setAccessible(true);return f;}
 static Object cas()throws Exception{return call(RS,"view",new Class[]{ServerPlayer.class},king);}
 static Object domain()throws Exception{return ((Map)f(RS,"domains").get(null)).get(king);}
 static int age(Object c)throws Exception{return (int)call(RS,"age",new Class[]{ServerPlayer.class,c.getClass()},king,c);}
 static int type(Object c)throws Exception{return f(c.getClass(),"type").getInt(c);}
 static CompoundTag data(){return king.getPersistentData().getCompound("eclipseking:trial_v1").getCompound("combat");}
 static List<RoyalRetainer> guards(){return king.serverLevel().getEntitiesOfClass(RoyalRetainer.class,new AABB(center,center).inflate(80,30,80),Entity::isAlive);}
 static void must(boolean yes,String msg){if(!yes)throw new AssertionError("stage "+stage+" "+msg);checks++;System.out.println("REWORK OK "+msg);}
 static void near(float a,float b,String msg){must(Math.abs(a-b)<.04f,msg+" actual="+a+" expected="+b);}
 static void next(){stage++;entry=t;}
 static void at(ServerPlayer p,Vec3 v,float yaw){JudgmentWitness.land(p,v,yaw,0);}
 static ServerPlayer a(MinecraftServer s){return s.getPlayerList().getPlayer(A);}
 static ServerPlayer b(MinecraftServer s){return s.getPlayerList().getPlayer(B);}
 static void configure(ServerPlayer p,int form,float ratio){
  p.setHealth(p.getMaxHealth()*ratio);CompoundTag n=data();for(String k:List.of("open","weak","shiftStart","formGoal","action","commitEnd","move"))n.remove(k);
  n.putInt("sun",8);n.putInt("form",form);n.remove("regen");
 }
 static Cow cow(double x,double z){Cow v=EntityType.COW.create(king.serverLevel());v.setNoAi(true);v.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);v.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);v.setHealth(1000);v.moveTo(center.x+x,center.y,center.z+z,0,0);king.serverLevel().addFreshEntity(v);return v;}
 static Zombie hostile(Vec3 v){Zombie z=EntityType.ZOMBIE.create(king.serverLevel());z.setNoAi(true);z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);z.getAttribute(Attributes.ARMOR).setBaseValue(0);z.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);z.setHealth(1000);z.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,2400,0,false,false));z.moveTo(v.x,v.y,v.z,0,0);king.serverLevel().addFreshEntity(z);return z;}
 static void setup(MinecraftServer s)throws Exception{
  JudgmentWitness.setup(s);king=JudgmentWitness.king;
  // Use a physical 81-foot pad for movement and all three damage shells; no real map copy.
  int x=(int)center.x,z=(int)center.z;for(int cx=(x-40)>>4;cx<=(x+40)>>4;cx++)for(int cz=(z-40)>>4;cz<=(z+70)>>4;cz++)s.overworld().getChunk(cx,cz);int floor=s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),String.format(Locale.ROOT,"fill %d 80 %d %d 80 %d minecraft:quartz_block",x-40,z-40,x+40,z+70));must(floor>7000,"actual test floor loaded and physically placed");
  king.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);king.getInventory().clearContent();
  at(king,center,0);for(var p:List.of(a(s),b(s))){p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);p.setHealth(1000);at(p,center.add(10,0,2),0);}
  king.setItemSlot(EquipmentSlot.HEAD,new ItemStack(ForgeRegistries.ITEMS.getValue(ResourceLocation.parse("eclipseking:authority"))));
 }
 static void key(int v){cmd=v;}
 static boolean active(){return KingSync.class!=null&&data().getInt("max")>0;}
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void damage(LivingDamageEvent e){
  if(!ON||stop||king==null||e.getSource().getEntity()!=king)return;
  String id=e.getSource().getMsgId();
  if(id.equals("eclipseking.retainer_melee"))melee.add(e.getAmount());
  if(id.equals("eclipseking.retainer_bolt"))ranged.add(e.getAmount());
  if(id.equals("eclipseking.domain_burn")&&e.getEntity() instanceof ServerPlayer p&&p.getUUID().equals(A)){pulses++;pulseAmounts.add(e.getAmount());}
 }
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
  if(!ON||stop||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer()||e.getServer().getPlayerCount()<1)return;
  var s=e.getServer();t++;int dt=t-entry;
  try{
   JudgmentWitness.ticker();
   if(stage==0&&t>=45){setup(s);next();}
   else if(stage==1&&dt>=100&&active()){
    near(king.getHealth(),king.getMaxHealth(),"real full trial HP");must(king.getBbHeight()==1.8f,"ordinary geometry unchanged");
    patch(king).toEpicFightMode(true);configure(king,1,1);must(EclipseKing.hasRoyalQinggong(king),"active royal Qinggong API");
    at(king,center,0);runMotion=true;cmd=101;next();
   }
   else if(stage==2&&motionOK&&dt>=35){
    must(king.isSprinting()&&king.position().distanceTo(center)>4,"actual sprint movement");cmd=102;runMotion=false;next();
   }
   else if(stage==3&&dt>=15){runInventory=true;next();}
   else if(stage==4&&inventoryOK){
    runInventory=false;at(king,center,0);configure(king,1,.95f);savedHp=king.getHealth();
    must((boolean)call(RET,"ready",new Class[]{ServerPlayer.class},king),"safe summon positions preflight");
    must((int)call(RET,"count",new Class[]{int.class},0)==2&&(int)call(RET,"count",new Class[]{int.class},7)==3&&(int)call(RET,"count",new Class[]{int.class},100)==8,"ceil / 3, min 2 max 8");
    // Poison old posture keys without a real skill exposure; removal must prevent hard stagger.
    data().putInt("guard",1);data().putInt("down",data().getInt("tick")+900);
    must(EclipseKing.hasRoyalQinggong(king),"legacy posture cannot immobilize crowned player");
    castAt=0;key(86);next();
   }
   else if(stage==5&&cas()!=null){
    Object c=cas();must(type(c)==10&&data().getInt("form")==1,"actual V key usable stage one");must(data().getInt("sun")==4,"V debits only four");
    must(data().getInt("cdV")-data().getInt("tick")>=1198,"V real 60s cooldown");vCD=data().getInt("cdV");
    must(domain()==null,"V no longer creates field");castAt=t;next();
   }
   else if(stage==6&&guards().size()==2){
    spawnAt=t;for(var g:guards()){near(g.getHealth(),50,"guard true 50HP");near(g.getMaxHealth(),50,"guard true max");must(g.getMainHandItem().is(Items.NETHERITE_SWORD)&&king.getUUID().equals(g.getOwnerUUID()),"netherite sword and owner token");}
    near(king.getHealth(),savedHp,"summoning not a heal");must(!guards().get(0).hurt(king.damageSources().playerAttack(king),30),"owner cannot damage own guard");
    Vec3 p=guards().get(0).position();mob=hostile(p.add(1.7,0,0));shot=1;key(86);next();
   }
   else if(stage==7&&dt>=65){
    must(!melee.isEmpty()&&melee.stream().allMatch(v->Math.abs(v-20)<.04),"actual raw melee 20 not owner x1.5");
    must(guards().size()==2&&data().getInt("cdV")==vCD,"duplicate V no spawn no cooldown restart");
    near(king.getHealth(),savedHp,"guard damage grants no unintended lifesteal");near(a(s).getHealth(),1000,"unprovoked trial player not targeted");
    mob.discard();mob=hostile(center.add(0,0,19));shot=2;next();
   }
   else if(stage==8&&dt>=70){
    must(!ranged.isEmpty()&&ranged.stream().allMatch(v->Math.abs(v-10)<.04),"real traveling projectile deals 10");
    must(guards().stream().anyMatch(RoyalRetainer::isRanged),"ranged mode synchronized");
    mob.discard();configure(king,2,.60f);data().remove("cdG");at(king,center,0);at(a(s),center.add(0,0,12),0);at(b(s),center.add(0,0,33),0);
    for(double x:new double[]{3,12,24,31})ring.add(cow(x,0));ring.add(cow(0,5));
    pulses=0;pulseAmounts.clear();key(82);next();
   }
   else if(stage==9&&cas()!=null){
    Object c=cas();must(type(c)==11&&data().getInt("sun")==0,"actual R key costs exactly 8");must(data().getInt("cdG")-data().getInt("tick")>=1498,"R cooldown unchanged");
    must(data().getInt("cdV")==vCD&&domain()==null,"R not double-charge V");castAt=t;next();
   }
   else if(stage==10&&domain()!=null){
    must(t-castAt>=98&&age(domain())>=40&&age(domain())<=43,"domain opens on real impact at former active frame");
    near(ring.get(0).getHealth(),920,"inner 80");near(ring.get(1).getHealth(),940,"mid 60");near(ring.get(2).getHealth(),960,"outer 40");near(ring.get(3).getHealth(),1000,"outside 30 untouched");near(ring.get(4).getHealth(),920,"former refuge now 80");
    near(a(s).getHealth(),940,"actual server player R impact without safe wedge");
    must(type(domain())==12&&data().getInt("domain")-data().getInt("tick")>=258,"domain independent 260t");
    must(!Totality.safe(0,5,0),"all old angular wedges removed");shot=3;next();
   }
   else if(stage==11&&domain()==null){
    must(t-castAt>=358&&pulses==12&&pulseAmounts.stream().allMatch(v->Math.abs(v-4)<.04),"original 12 pulse x4 independent domain");near(a(s).getHealth(),892,"server player total 60+48 actual");
    must(data().getInt("domain")==0,"field removed after existing duration");ring.forEach(Entity::discard);ring.clear();shot=4;next();
   }
   else if(stage==12&&t-spawnAt<600){must(guards().size()==2,"both live retainers persist until expiry");stage=13;entry=t;}
   else if((stage==12||stage==13)&&guards().isEmpty()){
    must(t-spawnAt>=597,"guards despawn only at 30sec lifetime");
    must(s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),"eclipseking off "+king.getScoreboardName())>0,"trial revert");
    must(!EclipseKing.hasRoyalQinggong(king),"ordinary player no royal API");
    for(var p:List.of(a(s),b(s))){p.setHealth(1000);at(p,center.add(p.getUUID().equals(A)?8:12,0,0),0);}
    at(king,center,0);JudgmentWitness.prepareRaid(s);cmd=103;stage=14;entry=t;
   }
   else if(stage==14&&BattleManager.raidActive()&&active()){
    must(!BattleManager.isRespawnAllowed(),"real formal coronation permanent elimination");
    configure(king,1,1);key(86);next();
   }
   else if(stage==15&&guards().size()==2){
    must(RetainersView.count()==2,"formal 2 live hunters gives 2 guards");must((boolean)call(RET,"hunter",new Class[]{ServerPlayer.class,ServerPlayer.class},king,a(s)),"formal hunter valid");var g=guards().get(0);Vec3 corpse=g.position();g.invulnerableTime=0;must(g.hurt(a(s).damageSources().playerAttack(a(s)),100)&&!g.isAlive(),"formal hunter can kill actual 50 HP guard");must(king.serverLevel().getEntitiesOfClass(ItemEntity.class,new AABB(corpse,corpse).inflate(3)).stream().noneMatch(it->it.getItem().is(Items.NETHERITE_SWORD)),"guard drops no sword");shot=5;
    // Trigger only clock edge for duel cleanup; full authentic 60s tested by JudgmentWitness separately.
    f(J,"due").setLong(null,s.overworld().getGameTime()+1);next();
   }
   else if(stage==16&&f(J,"duel").get(null)!=null&&dt>=10){
    must(guards().isEmpty()&&king.getMaxHealth()==100,"real tribunal clears external guards, health stays true 100");
    must(!EclipseKing.hasRoyalQinggong(king),"duel ignores external royal Qinggong ability");
    configure(king,1,1);data().remove("cdV");int sun=data().getInt("sun");call(RS,"input",new Class[]{ServerPlayer.class,int.class},king,10);
    must(data().getInt("sun")==sun&&cas()==null,"V cannot summon or consume in duel");
    BattleManager.stopMatch(s,false,false);next();
   }
   else if(stage==17&&dt>=25){
    must(!BattleManager.raidActive()&&guards().isEmpty()&&!EclipseKing.hasRoyalQinggong(king),"normal reset cleanup");
    for(UUID id:List.copyOf(JudgmentWitness.guests.keySet()))JudgmentWitness.disconnect(s,id);
    System.out.println("KING REWORK WITNESS PASS "+checks);stop=true;
   }
   if(t>1900)throw new AssertionError("rework timeout stage="+stage);
  }catch(Throwable x){System.err.println("KING REWORK FAILED "+x);x.printStackTrace();try{if(BattleManager.isRunning())BattleManager.stopMatch(s,false,false);for(UUID id:List.copyOf(JudgmentWitness.guests.keySet()))JudgmentWitness.disconnect(s,id);}catch(Throwable q){q.printStackTrace();}stop=true;}
 }
 static class RetainersView{static int count(){return guards().size();}}
 static PlayerPatch<?> patch(net.minecraft.world.entity.player.Player p){return EpicFightCapabilities.getEntityPatch(p,PlayerPatch.class);}
 static void press(Minecraft mc,int k,int a){mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),k,0,a,0);}
 static void mouse(Minecraft mc,int btn,int action)throws Exception{if(mouse==null){for(var f:MouseHandler.class.getDeclaredMethods())if(Arrays.equals(f.getParameterTypes(),new Class<?>[]{long.class,int.class,int.class,int.class})){mouse=f;break;}mouse.setAccessible(true);}mouse.invoke(mc.mouseHandler,mc.getWindow().getWindow(),btn,action,0);}
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent event){
  if(!ON||event.phase!=TickEvent.Phase.END)return;Minecraft mc=Minecraft.getInstance();if(stop){mc.stop();return;}if(mc.player==null||mc.level==null)return;
  try{
   if(release){mouse(mc,1,0);release=false;}
   int x=cmd;if(x!=0){cmd=0;mc.setWindowActive(true);
    if(x==101){patch(mc.player).toEpicFightMode(true);mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);press(mc,87,1);press(mc,341,1);}
    else if(x==102){press(mc,87,0);press(mc,341,0);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);}
    else if(x==103){mouse(mc,1,1);release=true;}
    else{press(mc,x,1);press(mc,x,0);}
   }
   if(runMotion&&!motionOK)motionOK=MotionStatsProbe.sprint(mc);
   if(runInventory&&!inventoryOK)inventoryOK=MotionStatsProbe.inventory(mc);
   if(shot!=0){captureId=shot;shot=0;captureDelay=16;}
   if(captureDelay>0&&--captureDelay==0)Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),"rework_"+captureId+".png",mc.getMainRenderTarget(),v->{});
  }catch(Throwable x){System.err.println("KING REWORK FAILED CLIENT "+x);x.printStackTrace();stop=true;}
 }
}
