package pvp.hulk.ability;

import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.classskills.ClassSkillsClient;
import pvp.hulk.HulkMod;
import java.nio.file.*;
import java.util.*;

@Mod.EventBusSubscriber(modid="hulk",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public class GammaWitness {
    static final String out=System.getProperty("taotie.vfx.capture");
    static volatile int time;
    static volatile boolean ready;
    static volatile int request;
    static volatile int target;
    static volatile String shot;
    static final StringBuilder frames=new StringBuilder("tick,frame_ms\n");
    static long last;
    static Cow front,wall,back,ally;
    static double y;
    static ServerPlayer p;
    static void log(Object s){System.out.println("GAMMA "+time+" "+s);}
    static Cow cow(double x,double z){
        var t=EntityType.COW.create(p.serverLevel());
        t.moveTo(.5+x,y,.5+z,180,0);
        t.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        t.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        t.setHealth(100);
        p.serverLevel().addFreshEntity(t);
        return t;
    }
    static void reset(){
        p.teleportTo(p.serverLevel(),.5,y,.5,0,21);
        p.setDeltaMovement(0,0,0);
        p.hurtMarked=true;
    }
    static void toggle(){p.getMainHandItem().use(p.level(),p,InteractionHand.MAIN_HAND);}
    static void stats(){
        log("hp="+p.getHealth()+"/"+p.getMaxHealth()+" absorption="+p.getAbsorptionAmount()+" body="+p.getBbWidth()+"x"+p.getBbHeight()+" eye="+p.getEyeHeight()+" armor="+p.getArmorValue()+" tough="+p.getAttributeValue(Attributes.ARMOR_TOUGHNESS)+" kb="+p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)+" fury="+GammaCombat.fury(p)+" rage="+HulkAbilities.isEnraged(p)+" front="+(front==null?"-":front.getHealth()));
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e) throws Exception {
        if(out==null || e.phase!=TickEvent.Phase.END || !ready || !e.getServer().isSingleplayer() || e.getServer().getPlayerCount()!=1) return;
        p=e.getServer().getPlayerList().getPlayers().get(0);
        var l=p.serverLevel();
        int t=++time;
        if(t==1){
            p.setGameMode(GameType.SURVIVAL);
            l.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,l.getServer());
            l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
            l.setDayTime(6000);
            y=l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,0,0);
            log("ground="+y);
            reset();
            p.getInventory().selected=0;
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HulkMod.MORPHER.get()));
            p.setHealth(12);p.setAbsorptionAmount(3);
        }
        if(t==12) request=10;
        if(t==24){stats();for(int i=0;i<3;i++){toggle();stats();toggle();stats();}}
        if(t==29){
            stats();
            for(int z=1;z<4;z++)for(int x=-1;x<2;x++)for(int h=0;h<3;h++)
                if(x!=0||h==2)l.setBlockAndUpdate(new BlockPos(x,(int)y+h,z),Blocks.STONE.defaultBlockState());
            request=11;
        }
        if(t==51){request=12;log("door z="+p.getZ());}
        if(t==56){request=18;
            for(int z=1;z<4;z++)for(int x=-1;x<2;x++)for(int h=0;h<3;h++)
                if(x!=0||h==2)l.setBlockAndUpdate(new BlockPos(x,(int)y+h,z),Blocks.AIR.defaultBlockState());
            reset();front=cow(0,14);
        }
        if(t==76) request=1;
        if(t>=75&&t<=114) log("arc="+p.getZ()+","+(p.getY()-y)+","+p.onGround()+","+front.getHealth());
        if(t==81)shot="leap";
        if(t==104)shot="land";
        if(t==116){stats();front.discard();reset();front=cow(0,2);target=front.getId();request=13;}
        if(t==128||t==143||t==158||t==173||t==188){front.teleportTo(.5,y,2.5);front.setDeltaMovement(0,0,0);}
        if(t==132||t==147||t==162||t==177||t==192)request=14;
        if(t==136||t==151||t==166||t==181||t==196){stats();log("combo="+GammaCombat.combo(p));}
        if(t==170)request=15;
        if(t==180)shot="finisher";
        if(t==204){front.discard();front=cow(0,4);request=15;}
        if(t==214)request=2;
        if(t>=215&&t<=225)stats();
        if(t==225)shot="smash";
        if(t==240){
            front.discard();front=cow(0,11);wall=cow(6,10);back=cow(0,-1);ally=cow(-5,8);
            p.addTag("al_t1");ally.addTag("al_t1");
            for(int x=2;x<=4;x++)for(int h=0;h<4;h++)l.setBlockAndUpdate(new BlockPos(x,(int)y+h,5),Blocks.STONE.defaultBlockState());
            request=13;
        }
        if(t==252)request=3;
        if(t==258)shot="warning";
        if(t==266){shot="roar";}
        if(t==268)request=15;
        if(t==271)shot="roarBack";
        if(t>=254&&t<=289)log("R="+front.getHealth()+","+(front.getZ()-11.5)+" wall="+wall.getHealth()+" rear="+back.getHealth()+" ally="+ally.getHealth());
        if(t==292){HulkAbilities.resetCooldowns(p);front.discard();front=cow(0,4);request=15;}
        if(t==303)request=2;
        if(t==307){
            var cast=Class.forName("pvp.dodge.Server").getDeclaredMethod("cast",ServerPlayer.class,int.class,int.class);
            cast.setAccessible(true);
            log("pending="+(GammaCombat.cast(p)!=null)+" dodge="+cast.invoke(null,p,-1,0));
            float before=p.getHealth();
            boolean result=p.hurt(p.damageSources().mobAttack(front),10);
            log("protected="+(!result&&before==p.getHealth()));
        }
        if(t==320){stats();back.discard();front.discard();reset();p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("crescentbow","crescent_bow"))));}
        if(t==325){var inv=p.getInventory();inv.setItem(1,p.getOffhandItem());p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);request=16;}
        if(t==334)shot="weapon";
        if(t==338||t==355||t==374)request=t==338?20:t==355?21:22;
        if(t==388){
            var method=Class.forName("pvp.crescentbow.CrescentEngine").getDeclaredMethod("stateOf",ServerPlayer.class);
            method.setAccessible(true);var st=method.invoke(null,p);
            var field=st.getClass().getDeclaredField("skillReadyTick");field.setAccessible(true);
            log("weapon="+Arrays.toString((long[])field.get(st))+" transformed="+HulkAbilities.isTransformed(p));
            request=17;
        }
        if(t==397){stats();toggle();stats();toggle();stats();HulkAbilities.resetCooldowns(p);p.teleportTo(l,26.5,y,.5,0,20);front=cow(26,4);request=18;}
        if(t==404){stats();request=19;}
        if(t==411) request=2;
        if(t==421)shot="combat";
        if(t==422){stats();log("normal="+front.getHealth());}
        if(t==430){stats();p.setAbsorptionAmount(0);p.hurt(p.damageSources().mobAttack(front),12);}
        if(t==435){stats();toggle();stats();toggle();stats();front.discard();}
        if(t==446){
            front=cow(26,4);front.setNoAi(true);
            front.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SHIELD));
            front.startUsingItem(InteractionHand.MAIN_HAND);
            HulkAbilities.resetCooldowns(p);
        }
        if(t>=449 && t<=465) {
            if(t==449)log("originalFacing="+front.getViewVector(1));
            front.setYRot(180);front.setYHeadRot(180);front.setXRot(0);
        }
        if(t==454){request=2;log("guard="+front.isBlocking()+" view="+front.getViewVector(1));}
        if(t==466){stats();log("blocked="+front.isBlocking()+" velocity="+front.getDeltaMovement()+" cd="+p.getPersistentData().getLong("hulk_cd_rage_smash"));front.discard();}
        if(t==470){request=18;HulkAbilities.resetCooldowns(p);}
        if(t==480 || t==644 || (t>=800 && t<1100 && (t-800)%30==0)) {HulkAbilities.resetCooldowns(p);request=3;}
        if(t>=486 && GammaCombat.cast(p)!=null && GammaCombat.cast(p).due==l.getGameTime()+1)log("castConfirmed");
        if(t==1120){stats();HulkAbilities.resetCooldowns(p);p.teleportTo(l,26.5,y,.5,0,29);front=cow(26,4);request=18;}
        if(t==1132||t==1180)request=30;
        if(t==1145||t==1210)request=31;
        if(t==1155){log("mid="+front.getHealth());front.discard();toggle();toggle();HulkAbilities.resetCooldowns(p);front=cow(26,4);back=cow(26,8);request=18;}
        if(t==1203)shot="charge";
        if(t==1209)shot="heavy";
        if(t==1220){
            log("full="+front.getHealth()+" lane="+back.getHealth());front.discard();back.discard();
            toggle();toggle();HulkAbilities.resetCooldowns(p);p.teleportTo(l,26.5,y,.5,0,33);request=18;
            front=cow(27.3,8);back=cow(30.9,8);
        }
        if(t==1235)request=1;
        if(t==1245)request=32;
        if(t==1247)request=33;
        if(t>=1235 && t<=1267)log("dive="+(GammaCombat.cast(p)!=null&&GammaCombat.cast(p).plunge)+" z="+p.getZ()+" h="+(p.getY()-y)+" core="+front.getHealth()+" rim="+back.getHealth());
        if(t==1255)shot="plunge";
        if(t==1275){
            log("slam="+front.getHealth()+" outside="+back.getHealth());
            front.discard();back.discard();
            p.teleportTo(l,26.5,y,.5,0,20);front=cow(26,2);target=front.getId();
        }
        if(t>=1290 && t<=1470 && t%15==0){
            front.teleportTo(26.5,y,2.5);front.setDeltaMovement(0,0,0);request=14;
        }
        if(t>=1295 && t<=1480 && t%15==5)log("tier="+GammaCombat.fury(p)+" resist="+p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)+" step="+GammaCombat.combo(p));
        if(t==1477){p.setAbsorptionAmount(0);p.hurt(p.damageSources().mobAttack(front),12);}
        if(t==1480){stats();log("DONE");}
    }
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){
        if(out==null||e.phase!=TickEvent.Phase.END||time==0)return;
        long now=System.nanoTime();
        if(last!=0)frames.append(time+","+((now-last)/1e6)+"\n");
        last=now;
        if(shot!=null){
            if(!Set.of("land","smash","roar","heavy","charge","plunge","finisher").contains(shot)){shot=null;return;}
            String name=shot;shot=null;
            try(var image=Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())){
                image.writeToFile(Path.of(out,name+".png"));log("captured "+name);
            }catch(Exception ex){throw new RuntimeException(ex);}
        }
    }
    static int warm;
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e) throws Exception {
        if(out==null||e.phase!=TickEvent.Phase.START)return;
        var mc=Minecraft.getInstance();mc.options.pauseOnLostFocus=false;
        if(mc.player==null||mc.level==null||mc.screen!=null)return;
        mc.setWindowActive(true);
        if(!ready && ++warm>35){mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);ready=true;}
        var pl=mc.player;
        int a=request;request=0;
        if(a>=1&&a<=3){
            var key=(a==1?ClassSkillsClient.KEY_SLOT_1:a==2?ClassSkillsClient.KEY_SLOT_2:ClassSkillsClient.KEY_SLOT_3);
            KeyMapping.click(key.getKey()); log("key "+key.getName());
        }
        if(a==19){var ef=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(pl,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);ef.toEpicFightMode(true);}
        if(a==18)mc.gui.getChat().clearMessages(false);
        if(a==10)mc.gameMode.useItem(pl,InteractionHand.MAIN_HAND);
        if(a==11||a==12)mc.options.keyUp.setDown(a==11);
        if(a==13||a==15)mc.options.setCameraType(a==13?CameraType.FIRST_PERSON:CameraType.THIRD_PERSON_BACK);
        if(a==14){var t=mc.level.getEntity(target);if(t!=null){mc.gameMode.attack(pl,t);pl.swing(InteractionHand.MAIN_HAND);}}
        if(a==16||a==17)pl.getInventory().selected=a==16?1:0;
        if(a==30||a==31){
            var b=ClassSkillsClient.KEY_SLOT_2;b.setDown(a==30);
            if(a==30)KeyMapping.click(b.getKey());
        }
        if(a==32||a==33)ClassSkillsClient.KEY_SLOT_1.setDown(a==32);
        if(a>=20 && a<=22){
            var cls=Class.forName("pvp.crescentbow.client.CrescentKeys");
            var key=((KeyMapping[])cls.getField("KEYS").get(null))[a-20];
            var method=cls.getDeclaredMethod("dispatchSkill",com.mojang.blaze3d.platform.InputConstants.Key.class,int.class);
            method.setAccessible(true);method.invoke(null,key.getKey(),1);
        }
        if(time>=1485){Files.writeString(Path.of(out,"frames.csv"),frames.toString());mc.stop();}
    }
}
