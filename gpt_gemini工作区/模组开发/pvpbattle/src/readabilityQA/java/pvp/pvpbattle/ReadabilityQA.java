package pvp.pvpbattle;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

/** Opt-in only, private disposable central-gate world. Does not boot or touch a formal save. */
@Mod.EventBusSubscriber(modid="pvpbattle",value=Dist.CLIENT)
public final class ReadabilityQA {
 static final String OUT=System.getProperty("taotie.vfx.capture","");
 static int tick,checks;static boolean guardQAStarted;static volatile boolean done,visual,deathScreen,respawn,replayOk;static volatile int renderArm;
 static volatile int popupTarget=-1;static volatile boolean popupVerified;static volatile UUID dukeId; static Mob boss; static int y;static double radius;static float baseHp;
 static Object blast,rest;static Method begin,advance,cast,member;static UUID victim;
 static Field field(Class<?> c,String n)throws Exception{var f=c.getDeclaredField(n);f.setAccessible(true);return f;}
 static Method method(Class<?> c,String n,Class<?>...params)throws Exception{var m=c.getDeclaredMethod(n,params);m.setAccessible(true);return m;}
 static Map map(Class<?> c,String n)throws Exception{return (Map)field(c,n).get(null);}
 static void ck(boolean ok,String key){if(!ok)throw new AssertionError(key);System.out.println("[READ_PASS] "+(++checks)+" "+key);}
 static void finish(Throwable ex){if(done)return;done=true;if(ex!=null){System.out.println("[READ_FAIL] "+ex);ex.printStackTrace();}else System.out.println("[READ_COMPLETE] "+checks);Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
 static void start(ServerPlayer p)throws Exception{field(BattleManager.class,"mode").setInt(null,BattleManager.MODE_GRACE);map(BattleManager.class,"SCROLL_ROSTER").put(p.getUUID(),"t1");}
 static void idle()throws Exception{field(BattleManager.class,"mode").setInt(null,BattleManager.MODE_IDLE);}
 static boolean guardReady(ServerPlayer p){if(!Boolean.getBoolean("aurelia.guard.qa"))return true;try{return field(ServerPlayer.class,"f_8921_").getInt(p)<=0;}catch(Exception ignored){return true;}}
 static void move(ServerPlayer p,double z){p.teleportTo(p.serverLevel(),.5,y,.5+z,180,8);}
 static void snap(String file){Minecraft m=Minecraft.getInstance();Screenshot.grab(new java.io.File(OUT),file,m.getMainRenderTarget(),msg->{});}
 static void spell(Object a,ServerPlayer p)throws Exception{begin.invoke(boss,a,p);}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void veto(LivingDeathEvent e){
    if(!OUT.isBlank()&&e.getEntity() instanceof ServerPlayer p&&p.getTags().contains("qa_recap_veto")){e.setCanceled(true);p.setHealth(9);}
 }
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void server(TickEvent.ServerTickEvent e){
    if(done||OUT.isBlank()||e.phase!=TickEvent.Phase.END||e.getServer().getPlayerCount()==0)return;
    var s=e.getServer();var p=s.getPlayerList().getPlayers().get(0);var w=s.overworld();try{tick++;
      if(tick==5){
        ck(FMLPaths.GAMEDIR.get().toString().contains(".work"),"central disposable runtime");
        w.setDayTime(1000);w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);
        w.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,s);w.getGameRules().getRule(GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(false,s);
        y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,0,0);p.setGameMode(GameType.SURVIVAL);p.addTag("al_t1");victim=p.getUUID();move(p,12);
      }
      if(tick==85){
        var key=new ResourceLocation("qa_external","new_spell");var skill=new CombatReadability.Skill(key,"虚拟扩展技能",0x80cfff);
        ck(CombatReadability.API_VERSION==1&&CombatReadability.capabilities().contains("settlement-v1"),"external API version and capability");
        ck(CombatReadability.register(skill)&&CombatReadability.register(skill)&&!CombatReadability.register(new CombatReadability.Skill(key,"不同标签",0)),"new namespace registration idempotent / conflict rejected");
        var temp=EntityType.ZOMBIE.create(w);temp.setNoAi(true);temp.moveTo(p.getX(),y,p.getZ()-4.0,0,0);w.addFreshEntity(temp);popupTarget=temp.getId();
        var circle=new DangerSpec(DangerSpec.Shape.CIRCLE,temp.getX(),y,temp.getZ(),3,0,0);
        var first=CombatReadability.begin(temp,key,circle,w.getGameTime()+20,v->v==p,v->true);
        var second=CombatReadability.beginNotice(temp,key,w.getGameTime()+20,v->v==p);
        ck(first!=null&&second!=null&&first.seq!=second.seq&&first.audience.get(p.getUUID())&&Boolean.FALSE.equals(second.audience.get(p.getUUID())),"two parallel cues, separate friendly / hostile classification");
        first.close();second.close();ck(!first.active()&&!second.active(),"independent explicit cancellation");
        ck(CombatReadability.begin(temp,key,circle,w.getGameTime()+201,v->true,null)==null,"unbounded warnings rejected");
        temp.setHealth(6);temp.setAbsorptionAmount(3);temp.invulnerableTime=0;var source=w.damageSources().playerAttack(p);
        ck(CombatReadability.damageLabel(source,temp)==null,"unknown source falls back, not caller held item");
        final int[] count={0};final float[] recorded={0,0};final String[] matched={null};
        ck(CombatReadability.subscribeSettled(new ResourceLocation("qa_external","listener"),v->{if(v.target()==temp){count[0]++;recorded[0]+=v.health();recorded[1]+=v.absorption();matched[0]=v.skill();}}),"third party settlement listener");
        try(var scope=CombatReadability.hit(p,temp,key)){temp.hurt(source,100);}
        ck(count[0]==1&&Math.abs(recorded[0]-6)<.1&&Math.abs(recorded[1]-3)<.1&&"虚拟扩展技能".equals(matched[0]),"mob actual HP+absorption, one settlement, explicit skill scope");
        ck(CombatReadability.damageLabel(source,temp)==null,"hit scope closed and no stale attribution");
        ck(CombatReadability.settlementActive(new ResourceLocation("damagepop","display")),"actual DamagePop optional bridge installed");
      }
      if(tick==105)ck(popupVerified,"live client original DamagePop shows exact health and absorption, no duplicate");
      if(tick==20)BossReadabilityQA.run(p);
      if(tick==40)MagicReadabilityQA.run(p);
      if(tick==45)DefenseReadabilityQA.run(p);
      if(tick==55){
        var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("malga","ashen_grand_duke"));boss=(Mob)Objects.requireNonNull(type.create(w));
        boss.moveTo(.5,y,.5,0,0);boss.setNoAi(true);ck(w.addFreshEntity(boss),"formal Malga entity");dukeId=boss.getUUID();
        var cls=boss.getClass();Class art=Class.forName("pvp.malga.Art");blast=Enum.valueOf(art,"BLAST");rest=Enum.valueOf(art,"REST");begin=method(cls,"begin",art,ServerPlayer.class);advance=method(cls,"advance",int.class);cast=method(cls,"cast");member=method(cls,"member",ServerPlayer.class);
        boss.hurt(p.damageSources().playerAttack(p),5);ck((boolean)member.invoke(boss,p),"actual threat table admission");
        spell(blast,p);var t=(CompoundTag)cast.invoke(boss);radius=t.getDouble("r");ck(radius>0&&t.getDouble("ox")==.5,"formal BLAST radius and origin");spell(rest,p);
        move(p,radius+3.0);
      }
      if(tick==110||tick==150){renderArm=1;spell(blast,p);}
      if(tick==117||tick==157){ // interrupt from native REST before hit; player is just outside
        spell(rest,p);renderArm=0;
      }
      if(tick==178){ck(visual,"live client received/drew casting geometry and captured frame");ck(map(DangerClient.class,"slots").isEmpty(),"interrupted native cast clears outline");}
      if(tick==179){p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));}
      if(tick==185){
        start(p);ck(Recap.active(p),"ordinary match participant");p.setGameMode(GameType.SPECTATOR);ck(!Recap.active(p),"spectators excluded");p.setGameMode(GameType.SURVIVAL);
        p.setHealth(p.getMaxHealth());p.setAbsorptionAmount(100);baseHp=p.getAbsorptionAmount();p.invulnerableTime=0;
        move(p,radius+.125);spell(blast,p);advance.invoke(boss,field(blast.getClass(),"hit").getInt(blast));ck(p.getAbsorptionAmount()==baseHp,"radius + 0.125 not hit");
        move(p,radius-.125);spell(blast,p);p.invulnerableTime=0;advance.invoke(boss,field(blast.getClass(),"hit").getInt(blast));ck(p.getAbsorptionAmount()<baseHp&&p.getHealth()==p.getMaxHealth(),"radius - 0.125 hit actual shield");
        var b=(RecapBook)map(Recap.class,"books").get(victim);ck(b!=null,"actual Player.actuallyHurt recorded");var rep=b.finish(w.getGameTime());
        ck(Math.abs(rep.shield()-(baseHp-p.getAbsorptionAmount()))<.01&&rep.hp()==0,"post-settlement gold exact, not raw");
        ck(rep.rows().get(0).label().contains("熔炉爆发"),"actual hit attribution for BLAST");
        spell(rest,p);boss.discard();Recap.leave(victim);p.setAbsorptionAmount(0);p.setHealth(20);
        ck(p.getArmorValue()>0,"armor applied on previous game tick");p.invulnerableTime=0;p.hurt(w.damageSources().cactus(),5);
        float lost=20-p.getHealth();var armor=((RecapBook)map(Recap.class,"books").get(victim)).finish(w.getGameTime());ck(lost>0&&lost<5&&Math.abs(armor.hp()-lost)<.01,"equipped armor actual HP="+lost+" ledger="+armor.hp());p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        var arrow=new Arrow(w,p);var ds=w.damageSources().arrow(arrow,p);ck(Recap.label(p,ds).startsWith("自己 · 投射物"),"indirect owned arrow");ck(Recap.label(p,w.damageSources().fall()).equals("坠落"),"environment with no invented player");
        p.addTag("qa_recap_veto");p.invulnerableTime=0;p.hurt(w.damageSources().genericKill(),Float.MAX_VALUE);ck(p.isAlive()&&p.getHealth()==9&&!map(Recap.class,"history").containsKey(victim),"vetoed same-event training style death is not published");p.removeTag("qa_recap_veto");ck(!map(Recap.class,"books").containsKey(victim),"cancelled life data not carried forward");
        p.setHealth(20);p.setAbsorptionAmount(4);p.invulnerableTime=0;p.hurt(w.damageSources().magic(),8);
        p.invulnerableTime=0;p.hurt(w.damageSources().fall(),200);ck(p.isDeadOrDying()&&map(Recap.class,"history").containsKey(victim),"accepted real death publishes one private report");
        var entry=map(Recap.class,"history").get(victim);var rpt=(RecapBook.Report)method(entry.getClass(),"report").invoke(entry);ck(Math.abs(rpt.hp()-20)<.01&&Math.abs(rpt.shield()-4)<.01,"lethal overkill clamped to remaining health, same-tick sources");
        ck(method(entry.getClass(),"cause").invoke(entry).equals("坠落"),"last actual environmental hit not stale attacker");ck(map(Recap.class,"history").size()==1,"only victim retains private recap");idle();
      }
      if(tick>=210&&deathScreen&&!respawn){respawn=true;Minecraft.getInstance().execute(()->{var m=Minecraft.getInstance();if(m.player!=null){m.player.respawn();m.setScreen(null);}});}
      if(tick>=295&&respawn&&p.isAlive()&&!guardQAStarted&&guardReady(p)){ck(Recap.replay(p)==1,"actual respawn private /recap remains");ck(!map(Recap.class,"books").containsKey(victim),"new life ledger cleared");Recap.leave(victim);ck(Recap.replay(p)==0,"departure clears history");MagicReadabilityQA.verifyRender();if(Boolean.getBoolean("aurelia.guard.qa")){Class.forName("battleblockguard.GuardQA").getMethod("begin",ServerPlayer.class).invoke(null,p);guardQAStarted=true;}else finish(null);}
      if(guardQAStarted&&(Boolean)Class.forName("battleblockguard.GuardQA").getMethod("tick",ServerPlayer.class).invoke(null,p))finish(null);
      if(tick>750)throw new AssertionError("live client capture or respawn timed out: "+visual+"/"+deathScreen);
    }catch(Throwable ex){finish(ex);}
 }
 @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){if(done||OUT.isBlank()||e.phase!=TickEvent.Phase.END)return;try{
    var m=Minecraft.getInstance();if(m.level==null||m.player==null)return;
    if(!visual&&renderArm==1&&dukeId!=null){Object slot=map(DangerClient.class,"slots").values().stream().filter(v->{try{return ((Danger.Cue)method(v.getClass(),"cue").invoke(v)).caster().equals(dukeId);}catch(Exception ex){return false;}}).findFirst().orElse(null);if(slot!=null){
        var cue=(Danger.Cue)method(slot.getClass(),"cue").invoke(slot);var path=(List)method(slot.getClass(),"path").invoke(slot);if(path.stream().filter(Objects::nonNull).count()>12&&Math.abs(cue.area().radius()-radius)<.001){
          snap("01-furnace-warning.png");visual=true;} }}
    if(!popupVerified&&popupTarget!=-1&&m.screen==null){try{
        Class<?> dp=Class.forName("pvp.damagepop.DamagePopRenderer");var list=(List)field(dp,"ACTIVE").get(null);
        int hp=0,gold=0,total=0;for(Object a:list){if(field(a.getClass(),"targetEntityId").getInt(a)!=popupTarget)continue;total++;float value=field(a.getClass(),"amount").getFloat(a);String kind=field(a.getClass(),"kind").get(a).toString();
            if("ABSORPTION".equals(kind)&&Math.abs(value-3)<.1)gold++;else if(Math.abs(value-6)<.1)hp++;}
        if(hp==1&&gold==1&&total==2){popupVerified=true;snap("00-actual-damage-feedback.png");}
    }catch(ClassNotFoundException ignored){}}
    if(!deathScreen&&m.screen instanceof DeathScreen&&field(RecapScreen.class,"rows").get(null)!=null){snap("02-private-death-recap.png");deathScreen=true;}
 }catch(Throwable ex){finish(ex);}}
}









