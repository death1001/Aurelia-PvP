package test;

import java.io.File;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

@Mod("crownwitness")
@Mod.EventBusSubscriber(modid="crownwitness", value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class SolarWitness {
    static final boolean ENABLED=Boolean.getBoolean("king.solar.verify");
    static volatile boolean done;
    static volatile int command,clicks,frame;
    static volatile boolean mouseHeld; static int heldUntil,clientTick,sprintTick,idleTick,guardTick,postSprintBefore,heldBefore,rapidBefore; static volatile int phase; static double sprintStart; static volatile double sprintDistance; static volatile boolean sprintSeen,runPoseSeen,guardSeen; static boolean heldInnate; static float totalDamage; static String motionLast=""; static float pelvisMin=Float.POSITIVE_INFINITY,pelvisMax=Float.NEGATIVE_INFINITY; static Method poseSample,poseRead; static java.lang.reflect.Field pelvisField; static Class<?> nativeClass;
    static int tick,start,lastClick,cleanup,hitCount;
    static Cow dummy; static ServerPlayer king;
    static float baseHurt, boostedHurt, ledgerBefore;
    static String recent = "";
    static final ArrayList<String> chain=new ArrayList<>();
    static final ArrayList<String> strikes=new ArrayList<>();
    static final HashSet<String> seen=new HashSet<>();
    static Method mouse;
    static void must(boolean v,String what){if(!v)throw new AssertionError(what);}
    static void near(float a,float b,String what){must(Math.abs(a-b)<.025f,what+" actual="+a+" expected="+b);}
    static PlayerPatch<?> patch(net.minecraft.world.entity.player.Player p){return EpicFightCapabilities.getEntityPatch(p,PlayerPatch.class);}
    static void fail(Throwable t){System.err.println("POLEARM WITNESS FAILED: "+t);t.printStackTrace();done=true;}
    static float hp(){return king.getHealth();}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void pre(LivingHurtEvent e){
        if(extended||!ENABLED||done||e.getEntity()!=dummy||e.getSource().getEntity()!=king)return;
        must(e.getSource() instanceof EpicFightDamageSource && ((EpicFightDamageSource)e.getSource()).isBasicAttack(),"non-native damage while testing polearm: "+e.getSource());
        baseHurt=e.getAmount();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void post(LivingHurtEvent e){
        if(extended||!ENABLED||done||e.getEntity()!=dummy||e.getSource().getEntity()!=king)return;
        boostedHurt=e.getAmount();
        near(baseHurt,20f,"unchanged 20 raw");near(boostedHurt,baseHurt*1.5f,"one physical modifier");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent e){
        if(extended||!ENABLED||done||e.getEntity()!=dummy||e.getSource().getEntity()!=king)return;
        try{
            var nativeSource=(EpicFightDamageSource)e.getSource();
            String name=nativeSource.getAnimation().get().getRegistryName().toString();
            strikes.add(name);
            hitCount++;
            must(hitCount<=11,"more damage events than total input presses"); totalDamage+=e.getAmount();
            System.out.println("COLLISION "+tick);System.out.println("POLEARM HIT "+hitCount+" "+name+" raw="+baseHurt+" boosted="+boostedHurt+" actual="+e.getAmount()+" before="+e.getEntity().getHealth());
        }catch(Throwable t){fail(t);}
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
        if(!ENABLED||done||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer()||e.getServer().getPlayerCount()!=1)return;
        king=e.getServer().getPlayerList().getPlayers().get(0);
        try {
            ++tick;
            if(tick==40){
                e.getServer().getCommands().performPrefixedCommand(e.getServer().createCommandSourceStack(),"fill -15 120 -15 15 120 80 minecraft:quartz_block"); king.teleportTo(king.serverLevel(),0.5,121,0.5,0,0); king.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                king.getInventory().clearContent();
                e.getServer().getCommands().performPrefixedCommand(e.getServer().createCommandSourceStack(),"eclipseking give "+king.getScoreboardName());
                var item=ForgeRegistries.ITEMS.getValue(new ResourceLocation("eclipseking","authority"));
                must(item!=null&&king.getInventory().contains(new ItemStack(item)),"authority item");
                king.getInventory().clearContent();king.setItemSlot(EquipmentSlot.HEAD,new ItemStack(item));
            }
            if(tick==140){
                must(king.getBbHeight()==1.8f&&king.getMainHandItem().is(ForgeRegistries.ITEMS.getValue(new ResourceLocation("eclipseking","halberd"))),"transformed king");
                must(king.getBbWidth()==.6f&&king.getEyeHeight()==1.62f,"vanilla stand box"); var p=patch(king);must(p!=null,"server EF patch");p.toEpicFightMode(true);
                king.setYRot(0);king.setYHeadRot(0);king.setYBodyRot(0);king.setXRot(0);
                float before=hp();king.invulnerableTime=0;king.hurt(king.damageSources().magic(),10f);near(before-hp(),8.5f,"magic damage reduction");
                near((float)(king.getAttributeValue(Attributes.MOVEMENT_SPEED)/king.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue()),1.4f,"movement");
                king.invulnerableTime=0;king.hurt(king.damageSources().magic(),90);ledgerBefore=hp();command=1;
                dummy=EntityType.COW.create(king.serverLevel());dummy.setNoAi(true);dummy.setNoGravity(true);dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);dummy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1f);dummy.setHealth(1000);
                dummy.moveTo(king.getX(),king.getY(),king.getZ()+2.0,180,0);king.serverLevel().addFreshEntity(dummy);
            }
            if(tick>=150&&cleanup==0){
                var p=patch(king);
                if(tick==150&&Boolean.getBoolean("king.solar.air")){extended=true;dummy.discard();phase=13;idleTick=tick-79;}
                if(tick==150){
                    must(p.isEpicFightMode(),"battle mode active");
                    var cap=p.getHoldingItemCapability(InteractionHand.MAIN_HAND);
                    System.out.println("POLEARM CAP "+cap.getClass()+" style="+cap.getStyle(p));
                    must(cap.getStyle(p).toString().toLowerCase(Locale.ROOT).contains("two_hand"),"two-hand spear capability");must(cap.getWeaponCategory().toString().toLowerCase(Locale.ROOT).contains("spear"),"native spear category");if(!Boolean.getBoolean("king.polearm.skiphold")){must(cap.getInnateSkill(p,king.getMainHandItem())==null,"additional innate unexpectedly equipped"); System.out.println("POLEARM CAPABILITY PASS native spear two-hand category, innate=null");}
                }
                var player=p.getAnimator().getPlayerFor(null);
                var real=player.getRealAnimation();
                String animation=real==null?"":real.get().getRegistryName().toString();
                if(!animation.equals(recent)){
                    if(real!=null && real.get() instanceof yesman.epicfight.api.animation.types.AttackAnimation attack)
                        for(var part:attack.phases)System.out.println("PHASE "+animation+" "+part.preDelay+" "+part.contact+" "+part.recovery);
                    recent=animation; if(phase==10&&animation.contains("/skill/"))heldInnate=true;
                    System.out.println("POLEARM SERVER t="+tick+" clip="+animation+" elapsed="+player.getElapsedTime()+" basic="+p.getEntityState().canBasicAttack()+" hp="+dummy.getHealth());
                    if(animation.contains("longsword_auto")){chain.add(animation);frame=chain.size();if(phase==3&&chain.size()>rapidBefore+1)positionTarget();}
                }
                if(phase==0){
                    if(clicks<6&&command==0&&(clicks==0||chain.size()>=clicks&&tick-lastClick>=4&&p.getEntityState().canBasicAttack())){
                        positionTarget();lastClick=tick;clicks++;command=2;
                    }
                    if(clicks==6&&chain.size()>=6&&p.getEntityState().canBasicAttack()&&tick-lastClick>30){
                        must(chain.size()==6&&hitCount==6,"six-click loop exact count "+chain+" hits="+strikes);
                        for(int n=0;n<6;n++)must(chain.get(n).endsWith("longsword_auto"+(1+n%3)),"alternating repeat "+chain);
                        must(strikes.equals(chain),"six matched clips and hits");
                        System.out.println("POLEARM SIX LOOP PASS A1-A2-A3-A1-A2-A3 actual="+totalDamage);
                        phase=1;idleTick=tick;
                    }
                } else if(phase==1&&tick-idleTick>=70&&command==0){
                    must(hitCount==6&&chain.size()==6,"idle must not free-attack");
                    positionTarget();lastClick=tick;clicks++;command=2;phase=2;
                } else if(phase==2&&tick-lastClick>42&&p.getEntityState().canBasicAttack()){
                    must(chain.size()==7&&hitCount==7,"idle short click must result in one native hit, actual "+chain+" "+strikes);
                    must(chain.get(6).endsWith("longsword_auto1"),"after idle restart native A1");
                    System.out.println("POLEARM IDLE RESTART PASS"); positionTarget(); lastClick=tick; if(Boolean.getBoolean("king.polearm.skiphold")){rapidBefore=chain.size();clicks+=3;command=4;phase=3;}else{heldBefore=chain.size();clicks++;command=3;phase=10;}
                } else if(phase==10&&tick-lastClick>50&&p.getEntityState().canBasicAttack()){ must(chain.size()<=heldBefore+1&&strikes.equals(chain),"held LMB may only trigger one regular hit"); must(!heldInnate,"unexpected innate grasping-spire ability"); System.out.println("POLEARM IDLE/HOLD PASS idle A1 + hold no repeat, held count="+(chain.size()-heldBefore)); positionTarget();lastClick=tick;rapidBefore=chain.size();clicks+=3;command=4;phase=3;
                } else if(phase==3&&tick-lastClick>60&&p.getEntityState().canBasicAttack()){
                    must(chain.size()>rapidBefore&&chain.size()<=rapidBefore+3&&strikes.equals(chain),"rapid clicks native hits match actual clips without double hit "+chain+" "+strikes);
                    near(hp()-ledgerBefore,totalDamage*.15f,"actual lifesteal");
                    System.out.println("POLEARM RAPID PASS accepted="+(chain.size()-rapidBefore)+" inputs=3; total="+totalDamage+" siphon="+(hp()-ledgerBefore));
                    extended=true;dummy.discard();sprintStart=king.getZ();sprintTick=tick;command=5;phase=4;
                } else if(phase==4){
                    if(king.isSprinting())sprintSeen=true;
                    if(tick-sprintTick==32)command=10; if(tick-sprintTick>=40){sprintDistance=king.getZ()-sprintStart;command=6;phase=5;idleTick=tick;System.out.println("POLEARM SPRINT distance="+sprintDistance+" isSprintingSeen="+sprintSeen);}
                } else if(phase==5&&tick-idleTick>=10&&command==0){
                    must(sprintSeen&&sprintDistance>6&&runPoseSeen&&Float.isFinite(pelvisMin)&&Float.isFinite(pelvisMax)&&pelvisMax-pelvisMin>.005f,"sprint motion/pose not proven "+sprintDistance+" "+sprintSeen+" "+runPoseSeen);
                    must(!king.isSprinting(),"stop sprint");
                    command=7;phase=6;guardTick=tick;
                } else if(phase==6){
                    var combat=king.getPersistentData().getCompound("eclipseking:trial_v1").getCompound("combat"); var guard=Class.forName("pvp.eclipseking.Halberd").getDeclaredMethod("guarding",ServerPlayer.class);guard.setAccessible(true);guardSeen|=(Boolean)guard.invoke(null,king);
                    if(tick-guardTick>=14&&command==0){
                        must(guardSeen,"actual guard must engage"); command=8;phase=7;idleTick=tick;
                        System.out.println("POLEARM GUARD TRANSITION compound="+combat);
                    }
                } else if(phase==7&&tick-idleTick>=12&&command==0){
                    postSprintBefore=chain.size();lastClick=tick;command=2;phase=8;
                } else if(phase==8&&tick-lastClick>32&&command==0){
                    must(chain.size()==postSprintBefore+1,"native one attack anim after sprint/guard");
                    System.out.println("POLEARM WITNESS PASS six uninterrupted clicks, hold & idle, rapid click no double native hits, sprint + stop + guard + attack");
                    p.toVanillaMode(true);command=9;phase=11;idleTick=tick;
                }
                                if(phase==11&&tick-idleTick>=15&&command==0){
                    must(!p.isEpicFightMode(),"vanilla mode active");
                    command=10;phase=12;idleTick=tick;
                }else if(phase==12&&tick-idleTick>=5){
                    var view=Class.forName("pvp.eclipseking.Halberd").getDeclaredMethod("view",ServerPlayer.class);view.setAccessible(true);
                    var move=view.invoke(null,king);must(move!=null,"vanilla attack received");
                    var type=move.getClass().getDeclaredField("type");type.setAccessible(true);must(type.getInt(move)==1,"vanilla fallback sweep");
                    System.out.println("POLEARM VANILLA PASS");phase=13;idleTick=tick;
                }
                if(phase==13) suite(tick-idleTick);
                if(tick>1700)throw new AssertionError("timeout");
            }
        }catch(Throwable t){fail(t);}
    }
    static boolean extended;
    static int lastMove=-1;
    static String prev="";
    static final java.util.Queue<Integer> keys=new java.util.concurrent.ConcurrentLinkedQueue<>();
    static void suite(int t) throws Exception {
        if(t==3||t==21||t==52||t==75){
            if(!dummy.isRemoved())dummy.discard();
            if(t!=75){
                dummy=EntityType.COW.create(king.serverLevel());dummy.setNoAi(true);dummy.setNoGravity(true);
                dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);dummy.setHealth(1000);
                if(t==3)dummy.setAbsorptionAmount(100);
                positionTarget();king.serverLevel().addFreshEntity(dummy);
            }
        }
        if(t==20||t==48||t==74)System.out.println("FALLBACK "+t+" hp="+dummy.getHealth()+" absorption="+dummy.getAbsorptionAmount());
        if(t==10||t==26||t==59||t==108)command=10;
        if(t==55)command=7; if(t==58){var cow=EntityType.COW.create(king.serverLevel());cow.moveTo(king.getX(),king.getY(),king.getZ()+1.7,180,0);float h=hp();king.hurt(king.damageSources().mobAttack(cow),10);near(h,hp(),"perfect parry");System.out.println("PARRY PASS");}
        if(t==63)command=8;
        if(t==80)command=11;
        if(t==88)keys.add((int)(65));if(t==89)keys.add((int)(87));if(t==97)keys.add((int)(-87));
        if(t==98)keys.add((int)(-65));
        if(t==107)keys.add((int)(32));if(t==110)keys.add((int)(-32));
        if(t>=107&&t<=128)System.out.println("AIR "+t+" "+king.onGround()+" "+king.getY());
        if(t==155){
            dummy=EntityType.COW.create(king.serverLevel());dummy.setNoAi(true);dummy.setNoGravity(true);
            dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);dummy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);dummy.setHealth(1000);
            positionTarget();king.serverLevel().addFreshEntity(dummy);
        }
        var d=king.getPersistentData().getCompound("eclipseking:trial_v1").getCompound("combat");
        if(t==145&&Boolean.getBoolean("king.solar.air")){done=true;return;}
        if(t>=155){
            int i=(t-155)/100,j=(t-155)%100;
            if(i<6&&j==0){d.putInt("sun",8);d.putInt("form",2);king.setHealth(king.getMaxHealth()*.55f);positionTarget();}
            if(i<6&&j==10)keys.add((int)("ZXCBVR".charAt(i)));
            if(i<6&&j==11)keys.add((int)(-"ZXCBVR".charAt(i)));
            if(d.getString("move").equals("V")&&d.getInt("commitEnd")-d.getInt("tick")==2)keys.add((int)(90));if(t==608)keys.add((int)(-90));if(t==200)keys.add((int)(90));if(t==201)keys.add((int)(-90));
            int now=d.getInt("tick");
            String state=d.getString("move")+" action="+(d.getInt("action")>now)+" commit="+(d.getInt("commitEnd")>now)+" sun="+d.getInt("sun")+" hp="+dummy.getHealth()+" guards="+king.level().getEntities(king,king.getBoundingBox().inflate(45),x->x.getType().toString().contains("royal_retainer")).size();
            if(!state.equals(prev)){System.out.println("STATE "+t+" "+state);prev=state;}
        }
        if(t>=825){System.out.println("SOLAR END");done=true;}
    }
    static Object receipt,hit;
    static java.lang.reflect.Field active;
    static Object read(Object x,String name)throws Exception{
        var f=x.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(x);
    }
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){
        if(!ENABLED||done||!Boolean.getBoolean("king.solar.final")||e.phase!=TickEvent.Phase.END||tick<146)return;
        try{
            var mc=Minecraft.getInstance();
            if(active==null){var c=Class.forName("pvp.eclipseking.client.SolarEdge");active=c.getDeclaredField("active");active.setAccessible(true);}
            Object trail=((Map<?,?>)active.get(null)).get(mc.player);
            if(trail==null||mc.options.getCameraType().isFirstPerson())return;
            var points=(Deque<?>)read(trail,"history");var point=points.peekLast();if(point==null)return;
            var tip=(org.joml.Vector3f)read(point,"tip");var axis=(org.joml.Vector3f)read(point,"shaft");
            must(points.size()<=28&&tip.isFinite()&&Math.abs(axis.length()-1)<.002,"blade geometry");
            System.out.printf(Locale.ROOT,"EDGE %d %d %.3f %d %.4f %.4f %.4f %.4f %.4f %.4f%n",tick,read(trail,"move"),read(point,"time"),points.size(),tip.x,tip.y,tip.z,axis.x,axis.y,axis.z);
        }catch(Throwable ex){fail(ex);}
    }
    static void sample(Minecraft mc) throws Exception {
        for(Integer k;(k=keys.poll())!=null;){System.out.println("KEY "+(tick-idleTick)+" "+k);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),Math.abs(k),0,k>0?1:0,0);}
        var sync=pvp.eclipseking.KingSync.get(mc.player.getUUID());
        if(sync!=null&&sync.melee()!=lastMove){lastMove=sync.melee();System.out.println("MELEE "+(tick-idleTick)+" "+lastMove);}
        int t=tick-idleTick;
        if(Boolean.getBoolean("king.solar.final")){
            var r=pvp.eclipseking.KingSync.receipt;var h=pvp.eclipseking.KingSync.latest(mc.player.getUUID());
            if(receipt!=r){receipt=r;System.out.println("RECEIPT "+t+" "+r);}
            if(hit!=h){hit=h;System.out.println("IMPACT "+tick+" "+h);}
        }
        if(phase==13)for(int slot:new int[]{3,18,41,59,66,94,172,203,272,372,472,572,760})
            if(t>=slot&&t<slot+4&&seen.add("mode"+slot))capture(mc,"mode"+slot+".png");
        var p=patch(mc.player);var a=p.getAnimator().getPlayerFor(null);var real=a.getRealAnimation();if(real==null)return;
        String id=real.get().getRegistryName().getPath();if(!id.contains("auto")&&!id.contains("dash")&&!id.contains("airslash"))return;
        yesman.epicfight.api.model.Armature arm=p.getArmature();var pose=p.getAnimator().getPose(1);
        var tool=arm.getBoundTransformFor(pose,arm.searchJointByName("Tool_R"));
        var hand=arm.getBoundTransformFor(pose,arm.searchJointByName("Hand_L"));
        System.out.printf(Locale.ROOT,"TOOL %d %s %.3f %.4f %.4f %.4f %.4f %.4f %.4f %.4f %.4f %.4f%n",tick,id,a.getElapsedTime(),tool.m30,tool.m31,tool.m32,-tool.m20,-tool.m21,-tool.m22,hand.m30,hand.m31,hand.m32);
        int n=(int)(a.getElapsedTime()*20);if(clicks==6&&phase==0&&id.endsWith("auto3")&&n>=6&&seen.add("first"))capture(mc,"first.png");
        if(n>=5&&n<=8&&seen.add(id+n))capture(mc,id.substring(id.lastIndexOf('/')+1)+"_"+n+".png");
    }
    static void positionTarget(){ var look=king.getLookAngle(); dummy.moveTo(king.getX()+look.x*2,king.getY(),king.getZ()+look.z*2,180,0);dummy.setDeltaMovement(0,0,0);System.out.println("FIXTURE click "+(clicks+1)+" "+king.position()+" target="+dummy.position()); } static void button(Minecraft mc,int action)throws Exception{button(mc,0,action);} static void button(Minecraft mc,int btn,int action)throws Exception{
        if(mouse==null){for(Method m:MouseHandler.class.getDeclaredMethods())if(Arrays.equals(m.getParameterTypes(),new Class<?>[]{long.class,int.class,int.class,int.class})){mouse=m;break;}must(mouse!=null,"actual GLFW mouse callback");mouse.setAccessible(true);}
        mouse.invoke(mc.mouseHandler,mc.getWindow().getWindow(),btn,action,0);
    }
    static void samplePelvis(Minecraft mc) throws Exception{
        if(nativeClass==null){
            Class<?> pose=Class.forName("pvp.eclipseking.client.KingPose");
            nativeClass=Class.forName("pvp.eclipseking.client.NativeSpearPose");
            poseSample=pose.getDeclaredMethod("sample",net.minecraft.client.player.AbstractClientPlayer.class,float.class,int.class);poseSample.setAccessible(true);
            poseRead=nativeClass.getDeclaredMethod("read",net.minecraft.client.player.AbstractClientPlayer.class,float.class,pose);poseRead.setAccessible(true);
            pelvisField=nativeClass.getDeclaredField("pelvisLift");pelvisField.setAccessible(true);
        }
        var p=poseSample.invoke(null,mc.player,1f,-100);
        var nativePose=poseRead.invoke(null,mc.player,1f,p);
        must(nativePose!=null,"native sprint pose adaptation not active");
        float y=pelvisField.getFloat(nativePose);must(Float.isFinite(y),"pelvic translation finite");
        pelvisMin=Math.min(pelvisMin,y);pelvisMax=Math.max(pelvisMax,y);
    }
    static void capture(Minecraft mc,String name){
        Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),name,mc.getMainRenderTarget(),message->{});
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(!ENABLED||e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(done){mc.stop();return;}
        if(mc.player==null||mc.level==null)return;
        try{
            ++clientTick; if(tick>145){mc.setWindowActive(true);mc.player.setYRot(0);mc.player.setXRot(0);sample(mc);} if(mouseHeld&&clientTick>=heldUntil){button(mc,0);mouseHeld=false;}
            if(command==1){mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),297,0,1,0);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),297,0,0,0);
                must(mc.player.getBbHeight()==1.8f && mc.player.getEyeHeight()==1.62f,"client geometry");mc.setWindowActive(true);mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.player.setYRot(0);mc.player.setXRot(0);patch(mc.player).toEpicFightMode(true);command=0;
            }else if(command==2){
                if(clicks==1)mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);if(clicks==6)mc.options.setCameraType(CameraType.FIRST_PERSON);
                button(mc,1);mouseHeld=true;heldUntil=clientTick+1;command=0;
                System.out.println("POLEARM CLIENT native GLFW callback LMB click "+clicks);
            }
            if(command==3){button(mc,1);mouseHeld=true;heldUntil=clientTick+5;command=0;}
            else if(command==4){for(int n=0;n<3;n++){button(mc,1);button(mc,0);}command=0;}
            else if(command==5){mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),87,0,1,0);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),341,0,1,0);command=0;}
            else if(command==6){mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),87,0,0,0);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),341,0,0,0);command=0;capture(mc,"sprint_stop.png"); System.out.println("POLEARM PELVIS LIFT RANGE "+pelvisMin+".."+pelvisMax);}
            else if(command==7){mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);button(mc,1,1);command=0;}
            else if(command==8){button(mc,1,0);command=0;}else if(command==9){patch(mc.player).toVanillaMode(true);command=0;}else if(command==10){button(mc,1);mouseHeld=true;heldUntil=clientTick+1;command=0;}else if(command==11){patch(mc.player).toEpicFightMode(true);command=0;}
            if(phase==4){
                var a=(yesman.epicfight.api.client.animation.ClientAnimator)patch(mc.player).getAnimator();
                String motion=a.currentMotion().toString();
                if(!motion.equals(motionLast)){motionLast=motion;System.out.println("POLEARM SPRINT CLIENT motion="+motion+" pose joints="+a.getPose(1).getJointTransformData().keySet());}
                if(mc.player.isSprinting()&&a.getPose(1).getJointTransformData().size()>6 && motion.toUpperCase(Locale.ROOT).contains("RUN")){runPoseSeen=true; samplePelvis(mc); if(seen.add("sprint_active"))capture(mc,"sprint_active.png");}
            }

        }catch(Throwable t){fail(t);}
    }
}
