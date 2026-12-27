package abyss;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid="thegaze",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class Client {
    private static final Minecraft mc=Minecraft.getInstance();
    private static final Random rng=new Random();
    private static final Map<Integer,Integer> charging=new LinkedHashMap<>();
    private static final Map<Integer,Integer> eclipses=new LinkedHashMap<>();
    private record Shake(int start, int impact) {}
    private static final Map<Integer,Shake> hostileCasts=new HashMap<>();
    private static ClientLevel world;
    private static net.minecraft.client.player.LocalPlayer player;
    private static int gazeProgress,verdictAt=-100;
    private static boolean fear;
    private static int clock, hit=-100, cooldown=2400;
    private static final DustParticleOptions[] dust={
        new DustParticleOptions(new Vector3f(.86f,.016f,.05f),.85f),
        new DustParticleOptions(new Vector3f(.18f,.02f,.29f),1.15f),
        new DustParticleOptions(new Vector3f(.034f,.008f,.052f),1.3f)};
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        event.enqueueWork(()->{
            Gaze.receive=Client::packet;
            Gaze.pressureReceive=Client::pressure;
            var bus=MinecraftForge.EVENT_BUS;
            bus.addListener(Client::tick);
            bus.addListener(Client::camera);
            bus.addListener(Client::fog);
            bus.addListener(Client::hud);
            bus.addListener(Client::render);
        });
    }
    @SubscribeEvent public static void registerSky(RegisterShadersEvent event) throws java.io.IOException {Sky.register(event);}
    private static void reset(){
        if(world!=mc.level||player!=mc.player){
            player=mc.player;
            world=mc.level;
            charging.clear();
            eclipses.clear();
            hostileCasts.clear();
            hit=-100;gazeProgress=0;fear=false;verdictAt=-100;
            if(world==null)cooldown=2400;
        }
    }
    private static void pressure(PressurePacket p){
        reset();gazeProgress=p.progress();fear=p.pressured();if(p.verdict())verdictAt=clock;
    }
    private static void packet(S2CGazeEclipsePacket p){
        reset();
        if(world==null)return;
        int id=p.casterId(),d=p.durationTicks();
        if(d<=-100){cooldown=-100-d;return;}
        if(d==S2CGazeEclipsePacket.ABORT){charging.remove(id);eclipses.remove(id);hostileCasts.remove(id);return;}
        if(d==S2CGazeEclipsePacket.IMPACT){
            if(eclipses.containsKey(id)){
                eclipses.put(id,clock-Gaze.HIT);
                if(p.isHostileTarget())hostileCasts.put(id,new Shake(clock-Gaze.HIT,clock));
                else hostileCasts.remove(id);
            }
            if(hit!=clock) {
                sound(SoundEvents.WARDEN_SONIC_BOOM,.94f,.73f);
                sound(SoundEvents.WITHER_SPAWN,.53f,.59f);
            }
            hit=clock;
        } else if(d==S2CGazeEclipsePacket.START){
            charging.put(id,clock);
            if(mc.player!=null&&mc.player.distanceToSqr(p.centerPos())<1024)
                sound(SoundEvents.WARDEN_HEARTBEAT,.68f,.55f);
        } else {
            charging.remove(id);
            if(d==Gaze.DURATION){
                eclipses.put(id,clock);
                if(p.isHostileTarget())hostileCasts.put(id,new Shake(clock,-100));
                else hostileCasts.remove(id);
                if(mc.player!=null&&id==mc.player.getId())cooldown=2400;
                sound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),.65f,.52f);
            }
        }
    }
    private static void sound(SoundEvent event,float volume,float pitch){
        Vec3 v=mc.gameRenderer.getMainCamera().getPosition();
        world.playLocalSound(v.x,v.y,v.z,event,SoundSource.PLAYERS,volume,pitch,false);
    }
    private static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        reset();
        if(world==null||mc.player==null||mc.isPaused())return;
        clock++;
        if(!mc.player.isAlive()){gazeProgress=0;verdictAt=-100;fear=false;}
        if(fear && mc.player.isSprinting())mc.player.setSprinting(false);
        charging.values().removeIf(start->clock-start>32);
        eclipses.values().removeIf(start->clock-start>=Gaze.DURATION);
        hostileCasts.keySet().retainAll(eclipses.keySet());
        int budget=16;
        for(var entry:charging.entrySet()){
            if(budget<=0)break;
            if(!(world.getEntity(entry.getKey()) instanceof LivingEntity p)||p.distanceToSqr(mc.player)>1024)continue;
            if(clock-entry.getValue()==16)sound(SoundEvents.BEACON_AMBIENT,.52f,.55f);
            Vec3 dir=p.getLookAngle();
            Vec3 tip=p.getEyePosition().add(dir.scale(.74)).add(dir.yRot(-Mth.HALF_PI).scale(
                p.getMainArm()==HumanoidArm.RIGHT?.37:-.37)).add(0,.28,0);
            for(int i=0;i<4;i++,budget--){
                Vec3 start=tip.add(rng.nextGaussian()*.27,rng.nextGaussian()*.3,rng.nextGaussian()*.27);
                Vec3 speed=tip.subtract(start).scale(.125);
                world.addParticle(net.minecraft.core.particles.ParticleTypes.ENCHANT,
                    tip.x,tip.y,tip.z,-8*speed.x,-8*speed.y,-8*speed.z);
                Vec3 dot=tip.lerp(start,(30-(clock-entry.getValue()))/30.0);
                particle(dot);
            }
        }
        if(eclipses.isEmpty())return;
        for(int age:new HashSet<>(eclipses.values())) {
            switch(clock-age){
                case 15 -> sound(SoundEvents.WARDEN_ROAR,.83f,.55f);
                case 22 -> sound(SoundEvents.ELDER_GUARDIAN_CURSE,.65f,.6f);
                case 30 -> sound(SoundEvents.ENDERMAN_SCREAM,.52f,.45f);
                case 38 -> sound(SoundEvents.ENDERMAN_SCREAM,.47f,1.35f);
                case 72 -> sound(SoundEvents.WARDEN_HEARTBEAT,.55f,.56f);
            }
        }
        for(int i=0;i<6;i++)particle(mc.player.position().add(rng.nextDouble()*22-11,
            4+rng.nextDouble()*10,rng.nextDouble()*22-11));
    }
    private static void particle(Vec3 v){
        world.addParticle(dust[rng.nextInt(3)],v.x,v.y,v.z,0,-.08,0);
    }
    static float smooth(float t){t=Mth.clamp(t,0,1);return t*t*(3-2*t);}
    private static float age(float partial){
        float best=-1,weight=-1;
        for(int start:eclipses.values()){
            float t=clock-start+partial;
            float w=Math.min(smooth(t/15),smooth((115-t)/30));
            if(w>weight){best=t;weight=w;}
        }
        return best;
    }
    private static float dark(float t){
        float a=0;
        for(int start:charging.values())a=Math.max(a,.22f*smooth((clock-start)/30f));
        return Math.max(a,smooth(t/15)*smooth((115-t)/30));
    }
    private static void fog(ViewportEvent.ComputeFogColor e){
        float f=1-dark(age((float)e.getPartialTick()));
        e.setRed(e.getRed()*f);e.setGreen(e.getGreen()*f);e.setBlue(e.getBlue()*f);
    }
    private static void camera(ViewportEvent.ComputeCameraAngles e){
        if(world!=mc.level || hostileCasts.isEmpty() || mc.player==null
                || mc.player.isCreative() || mc.player.isSpectator())return;
        float a=0;
        for(Shake shake:hostileCasts.values()){
            float t=clock-shake.start+(float)e.getPartialTick();
            float shock=clock-shake.impact+(float)e.getPartialTick();
            float strength=.15f*smooth(t/10)+.75f*smooth((t-15)/25)*smooth((85-t)/45)
                +2.55f*smooth(1-shock/22);
            a=Math.max(a,strength*smooth((115-t)/30));
        }
        e.setPitch(e.getPitch()+a*(rng.nextFloat()*2-1));
        e.setYaw(e.getYaw()+a*(rng.nextFloat()*2-1));
        e.setRoll(e.getRoll()+a*(rng.nextFloat()*2-1)*.7f);
    }
    private static void render(RenderLevelStageEvent e){
        var stage=e.getStage();
        if(world!=mc.level || (stage!=RenderLevelStageEvent.Stage.AFTER_SKY && stage!=RenderLevelStageEvent.Stage.AFTER_LEVEL))return;
        float t=age(e.getPartialTick()),a=dark(t);
        if(a<=0)return;
        boolean late=ShaderPackSky.active();
        if((late && stage==RenderLevelStageEvent.Stage.AFTER_LEVEL) || (!late && stage==RenderLevelStageEvent.Stage.AFTER_SKY))
            Sky.draw(e,t,a,((world.getGameTime()%24000L)+e.getPartialTick())/20f,late);
    }
    private static void hud(RenderGuiEvent.Post e){
        var p=mc.player;
        if(p==null||mc.options.hideGui)return;
        var g0=e.getGuiGraphics();
        if(fear||gazeProgress>0||clock-verdictAt<30){
            int center=g0.guiWidth()/2,y0=16;
            if(gazeProgress>0||clock-verdictAt<30){
                g0.drawCenteredString(mc.font,Component.translatable(clock-verdictAt<30?"thegaze.verdict":"thegaze.judgment"),center,y0,0xffffb086);
                g0.fill(center-42,y0+12,center+42,y0+15,0xb020101d);
                int amount=clock-verdictAt<30?FearJudgment.REQUIRED:gazeProgress;
                g0.fill(center-41,y0+12,center-41+82*amount/FearJudgment.REQUIRED,y0+15,0xffff603d);
                y0+=22;
            }
            if(fear)g0.drawCenteredString(mc.font,Component.translatable("thegaze.dread"),center,y0,0xffe1abc1);
        }
        if(!p.getMainHandItem().is(Gaze.STAFF.get()))return;
        var g=e.getGuiGraphics();
        int x=g.guiWidth()/2,y=g.guiHeight()/2+15;
        if(p.isUsingItem()&&p.getUseItem().is(Gaze.STAFF.get())){
            g.fill(x-42,y-1,x+42,y+4,0xee100717);
            g.fill(x-40,y,x-40+80*p.getTicksUsingItem()/30,y+3,0xfffc2448);
        }
        float left=p.getCooldowns().getCooldownPercent(Gaze.STAFF.get(),0);
        if(left>0)g.drawCenteredString(mc.font,Component.translatable("thegaze.cooldown",
            Mth.ceil(left*cooldown/20f-.00001f)),x,y,0xffff998d);
    }
}
