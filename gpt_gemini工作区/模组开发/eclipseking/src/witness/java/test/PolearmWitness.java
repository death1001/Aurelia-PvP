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

@Mod.EventBusSubscriber(modid="crownwitness", value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class PolearmWitness {
    static final boolean ENABLED=Boolean.getBoolean("king.polearm.verify");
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
        if(!ENABLED||done||e.getEntity()!=dummy||e.getSource().getEntity()!=king)return;
        must(e.getSource() instanceof EpicFightDamageSource && ((EpicFightDamageSource)e.getSource()).isBasicAttack(),"non-native damage while testing polearm: "+e.getSource());
        baseHurt=e.getAmount();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void post(LivingHurtEvent e){
        if(!ENABLED||done||e.getEntity()!=dummy||e.getSource().getEntity()!=king)return;
        boostedHurt=e.getAmount();
        near(baseHurt,20f,"unchanged 20 raw");near(boostedHurt,baseHurt*1.5f,"one physical modifier");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent e){
        if(!ENABLED||done||e.getEntity()!=dummy||e.getSource().getEntity()!=king)return;
        try{
            var nativeSource=(EpicFightDamageSource)e.getSource();
            String name=nativeSource.getAnimation().get().getRegistryName().toString();
            strikes.add(name);
            hitCount++;
            must(hitCount<=11,"more damage events than total input presses"); totalDamage+=e.getAmount();
            System.out.println("POLEARM HIT "+hitCount+" "+name+" raw="+baseHurt+" boosted="+boostedHurt+" actual="+e.getAmount()+" before="+e.getEntity().getHealth());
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
                    dummy.discard();sprintStart=king.getZ();sprintTick=tick;command=5;phase=4;
                } else if(phase==4){
                    if(king.isSprinting())sprintSeen=true;
                    if(tick-sprintTick>=40){sprintDistance=king.getZ()-sprintStart;command=6;phase=5;idleTick=tick;System.out.println("POLEARM SPRINT distance="+sprintDistance+" isSprintingSeen="+sprintSeen);}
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
                }else if(phase==13&&tick-idleTick>=18){
                    p.toEpicFightMode(true);command=11;phase=14;idleTick=tick;
                }else if(phase==14&&tick-idleTick>=12&&command==0){
                    must(p.isEpicFightMode(),"battle restored");
                    must(king.getDimensions(Pose.CROUCHING).height==1.5f && king.getDimensions(Pose.SWIMMING).height==.6f,"vanilla crouch and swim dimensions");
                    king.teleportTo(king.serverLevel(),.5,121,30.5,0,0);
                    var commands=e.getServer().getCommands();var source=e.getServer().createCommandSourceStack();
                    commands.performPrefixedCommand(source,"fill 0 123 31 0 123 35 minecraft:quartz_block");
                    commands.performPrefixedCommand(source,"fill -1 121 31 -1 123 35 minecraft:quartz_block");
                    commands.performPrefixedCommand(source,"fill 1 121 31 1 123 35 minecraft:quartz_block");
                    phase=15;idleTick=tick;command=12;
                }else if(phase==15&&tick-idleTick>=10&&command==0){
                    must(king.getPose()==Pose.CROUCHING && king.getBbHeight()==1.5f && king.getEyeHeight()==1.27f,"actual crouch pose");
                    command=13;phase=16;idleTick=tick;
                }else if(phase==16&&tick-idleTick>=65&&command==0){
                    must(king.getZ()>35.7&&king.getBbHeight()==1.8f,"walk through narrow 2-high door "+king.position());
                    command=14;phase=17;idleTick=tick;System.out.println("POLEARM NORMAL SIZE PASS: crouch + eye + 1x2 doorway + swim dimension");
                }else if(phase==17&&tick-idleTick>=8&&command==0){
                    cleanup=tick+8;e.getServer().getCommands().performPrefixedCommand(e.getServer().createCommandSourceStack(),"eclipseking off "+king.getScoreboardName());phase=9;
                }
                if(tick>800)throw new AssertionError("combo timeout "+chain+" clicks="+clicks+" hits="+strikes);
            }
            if(cleanup>0&&tick>=cleanup){must(king.getBbHeight()==1.8f&&king.getBbWidth()==.6f&&king.getEyeHeight()==1.62f,"normal height preserved on revert");System.out.println("POLEARM LIFECYCLE PASS");done=true;}
        }catch(Throwable t){fail(t);}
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
            ++clientTick; if(mouseHeld&&clientTick>=heldUntil){button(mc,0);mouseHeld=false;}
            if(command==1){
                must(mc.player.getBbHeight()==1.8f && mc.player.getEyeHeight()==1.62f,"client geometry");mc.setWindowActive(true);mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.player.setYRot(0);mc.player.setXRot(0);patch(mc.player).toEpicFightMode(true);command=0;
            }else if(command==2){
                if(clicks==2)mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);if(clicks==3)mc.options.setCameraType(CameraType.FIRST_PERSON);
                button(mc,1);mouseHeld=true;heldUntil=clientTick+1;command=0;
                System.out.println("POLEARM CLIENT native GLFW callback LMB click "+clicks);
            }
            if(command==3){button(mc,1);mouseHeld=true;heldUntil=clientTick+5;command=0;}
            else if(command==4){for(int n=0;n<3;n++){button(mc,1);button(mc,0);}command=0;}
            else if(command==5){mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),87,0,1,0);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),341,0,1,0);command=0;}
            else if(command==6){mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),87,0,0,0);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),341,0,0,0);command=0;capture(mc,"sprint_stop.png"); System.out.println("POLEARM PELVIS LIFT RANGE "+pelvisMin+".."+pelvisMax);}
            else if(command==7){button(mc,1,1);command=0;}
            else if(command==8){button(mc,1,0);command=0;}else if(command==9){patch(mc.player).toVanillaMode(true);command=0;}else if(command==10){button(mc,1);mouseHeld=true;heldUntil=clientTick+1;command=0;}else if(command==11){patch(mc.player).toEpicFightMode(true);command=0;}else if(command==12){mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),340,0,1,0);command=0;}else if(command==13){capture(mc,"crouch.png");mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),340,0,0,0);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),87,0,1,0);command=0;}else if(command==14){mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),87,0,0,0);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);capture(mc,"doorway.png");command=0;}
            if(phase==4){
                var a=(yesman.epicfight.api.client.animation.ClientAnimator)patch(mc.player).getAnimator();
                String motion=a.currentMotion().toString();
                if(!motion.equals(motionLast)){motionLast=motion;System.out.println("POLEARM SPRINT CLIENT motion="+motion+" pose joints="+a.getPose(1).getJointTransformData().keySet());}
                if(mc.player.isSprinting()&&a.getPose(1).getJointTransformData().size()>6 && motion.toUpperCase(Locale.ROOT).contains("RUN")){runPoseSeen=true; samplePelvis(mc); if(seen.add("sprint_active"))capture(mc,"sprint_active.png");}
            }
            if(frame>0 && phase<=3 && frame<=3){ var clip=patch(mc.player).getAnimator().getPlayerFor(null); var real=clip.getRealAnimation(); if(real!=null&&real.get().getRegistryName().toString().contains("longsword_auto")){int sample=(int)(clip.getElapsedTime()*20);if(sample>=4){String id="swing_"+frame+"_"+sample;if(seen.add(id)&&sample>=6&&sample<=12&&sample%4==0)capture(mc,id+".png");}} }
        }catch(Throwable t){fail(t);}
    }
}










