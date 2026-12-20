package pvp.starbolt.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.starbolt.StarboltMod;
import pvp.starbolt.StarboltNet.S2CVfxPacket;
import static pvp.starbolt.StarboltNet.*;
import static pvp.starbolt.client.StarboltDraw.*;

@Mod.EventBusSubscriber(modid=StarboltMod.ID,value=Dist.CLIENT)
public final class StarboltVfxRenderer {
    private static final List<Effect> active=new ArrayList<>();

    static final java.util.function.BooleanSupplier SHADERS=shaderCheck();
    private static java.util.function.BooleanSupplier shaderCheck(){
        try {
            Class<?> api=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object iris=api.getMethod("getInstance").invoke(null);
            var enabled=api.getMethod("isShaderPackInUse");
            return ()->{try{return (boolean)enabled.invoke(iris);}catch(ReflectiveOperationException ignored){return false;}};
        } catch(ReflectiveOperationException | LinkageError absent){ return ()->false; }
    }
    private static final class Effect {
        final S2CVfxPacket packet;
        final Vec3 origin,axis;
        final Path path=new Path();
        final int ammoBefore=StarboltHud.rounds();
        int age;
        Effect(S2CVfxPacket p){
            packet=p;
            origin=new Vec3(p.x(),p.y(),p.z());
            Vec3 dir=new Vec3(p.tx(),p.ty(),p.tz()).normalize();
            axis=dir.lengthSqr()<.9?UP:dir;
        }
        Entity caster(){ return Minecraft.getInstance().level.getEntity(packet.casterId()); }
    }
    public static void onPacket(S2CVfxPacket p){
        Motion.event(p);
        if(p.type()==VFX_SKILL_TETHER)
            active.removeIf(e->e.packet.type()==p.type() && e.packet.casterId()==p.casterId());
        if(active.size()>=96) active.remove(0);
        active.add(new Effect(p));
    }
    public static void tick(){
        Motion.tick();
        StarboltArrowRenderer.tick();
        active.removeIf(e->++e.age>=e.packet.durationTicks());
        for(Effect e:active){
            if(e.packet.type()==VFX_SKILL_SLIDE && e.caster()!=null)
                e.path.sample(e.caster().getPosition(0));
        }
    }
    public static void clear(){
        Motion.clear();
        active.clear();
        StarboltArrowRenderer.clear();
    }

    @SubscribeEvent
    public static void onRenderWorld(RenderLevelStageEvent event){
        boolean shaderPass=event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES;
        if(!shaderPass && event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if(shaderPass!=SHADERS.getAsBoolean())return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null) return;
        float pt=event.getPartialTick();
        var cam=event.getCamera();
        var view=event.getPoseStack();
        StarboltDraw d=new StarboltDraw(view,cam.getPosition(),new Vec3(cam.getLookVector()));
        StarboltArrowRenderer.draw(d,pt);
        Stardust.begin();
        for(Effect e:active){
            S2CVfxPacket v=e.packet;
            double age=e.age+pt, p=Math.min(1,age/Math.max(1,v.durationTicks()));
            double fade=1-p, r=v.radius(), spin=age*.075;
            Vec3 o=e.origin;
            boolean moving=v.type()==VFX_SKILL_OVERDRIVE || v.type()==VFX_SKILL_SLIDE;
            Vec3 center=moving && e.caster()!=null ? e.caster().getPosition(pt) : o;
            if(center.distanceToSqr(d.eye)>192*192) continue;
            d.opacity=d.first && (v.casterId()==mc.player.getId() || center.distanceToSqr(d.eye)<3.24 ||
                o.distanceToSqr(d.eye)<3.24) ? .2 : 1;
            if(v.type()==VFX_MUZZLE_LIGHT || v.type()==VFX_MUZZLE_HEAVY){
                Vec3 tip=Rig.muzzle(v.casterId());
                if(tip!=null && tip.distanceToSqr(o)<1.44 && !(d.first && e.caster()==mc.player)){
                    Vec3 emission=tip.lerp(o,Math.min(1,age/3));
                    d.beam(emission,o,.052,Motion.anchor(v)?LILAC:WHITE,.74*fade,0);
                    o=emission;
                }
            }
            Stardust.draw(d,v,o,center,e.axis,e.caster(),age,p,r);
            switch(v.type()){
                case VFX_MUZZLE_LIGHT -> {
                    d.disc(Layer.RING,o,e.axis,r*(.15+.52*fade),spin,JADE,fade);
                    d.disc(Layer.BURST,o,e.axis,r*fade,.15,JADE,fade);
                }
                case VFX_MUZZLE_HEAVY -> {
                    for(int i=0;i<2;i++)
                        d.disc(Layer.RING,o.add(e.axis.scale(.5*i+p)),e.axis,r*(.28+.55*p-.16*i),spin*(1-2*i),Motion.anchor(v)?(i==0?LILAC:JADE):GOLD,fade);
                    d.disc(Layer.BURST,o,e.axis,r*.8,spin,WHITE,fade*fade);
                }
                case VFX_HIT_LIGHT,VFX_HIT_HEAVY -> {
                    boolean heavy=v.type()==VFX_HIT_HEAVY;
                    int color=heavy?GOLD:JADE;
                    Vec3 front=o.subtract(d.look.scale(.025));
                    d.disc(Layer.BURST,front,d.look,r*(.55+.55*p),.22+spin*.38,color,fade);
                    if(heavy){
                        d.disc(Layer.RING,front,d.look,r*Math.sqrt(p),spin,GOLD,fade);
                        d.disc(Layer.RING,front,d.look,r*.68*Math.sqrt(p),-spin,WHITE,fade);
                    }
                    for(int i=0;i<(heavy?12:7);i++){
                        Vec3 dir=radial(d.look,i*2.4).add(d.look.scale(-.18-.15*(i%3))).normalize();
                        Vec3 piece=front.add(dir.scale(r*Math.sqrt(p)*(.62+i%4*.14))).add(0,-.4*p*p,0);
                        if(heavy) d.gem(piece,dir,.22*fade,.075*fade,spin+i,GOLD,fade);
                        else d.disc(Layer.SHARD,piece,d.look,.12*fade,i*2.4,JADE,fade);
                    }
                }
                case VFX_HIT_OVERDRIVE -> {
                    d.floor(Layer.RING,o,0,r,spin,GOLD,Math.min(1,fade*3));
                    d.floor(Layer.RING,o,1,r*Math.sqrt(p),-spin,JADE,fade);
                    d.disc(Layer.BURST,o,d.look,r*.72,spin,WHITE,fade*fade);
                }
                case VFX_SKILL_SLIDE -> {
                    Vec3 start=o.add(0,.68,0);
                    d.disc(Layer.WING,start,e.axis,r,.18,JADE,fade*fade);
                    d.disc(Layer.RING,start,e.axis,r*(.28+.48*p),spin,JADE,fade*fade);
                    if(e.caster()==mc.player){
                        int count=Math.max(0,StarboltHud.rounds()-e.ammoBefore);
                        for(int i=0;i<count;i++){
                            double u=Math.min(1,Math.max(0,(age-3-i)/8));
                            Vec3 spark=o.add(radial(UP,i*2.1).scale(.7)).lerp(center.add(0,1.25,0).add(mc.player.getLookAngle().scale(.47)),u);
                            d.disc(Layer.BURST,spark.add(0,.5*Math.sin(u*Math.PI),0),d.look,.22,u,JADE,Math.sin(u*Math.PI));
                        }
                    }
                    for(int s:new int[]{-1,1}){
                        Vec3 offset=side(e.axis).scale(.34*s).add(0,.18,0);
                        e.path.render(d,center,offset,.23,JADE,fade,pt);
                        e.path.render(d,center,offset.add(0,.32,0),.075,WHITE,.68*fade,pt);
                    }
                }
                case VFX_SKILL_TETHER -> {
                    double end=Math.min(1,(v.durationTicks()-age)/10);
                    double pulse=1-(age%21)/21;
                    d.floor(Layer.RING,o,0,r,spin*.26,LILAC,end);
                    d.floor(Layer.TETHER,o,1,r*.83*end,-spin,JADE,end*.9);
                    d.floor(Layer.RING,o,2,r*.68*pulse*end,spin,LILAC,end*Math.sin(pulse*Math.PI));
                    Vec3 core=o.add(0,.91+.1*Math.sin(spin*3),0);
                    d.gem(core,UP,.73*end,.32*end,spin,LILAC,end);
                    d.disc(Layer.RING,core,UP,.45*end,-spin,GOLD,end);
                    d.disc(Layer.BURST,core,d.look,.49,spin,GOLD,end*.8);
                    for(int i=0;i<10;i++){
                        double t=(age/25+i*.31)%1;
                        Vec3 a=o.add(radial(UP,spin+i*2.4).scale((1-t)*1.1)).add(0,t*1.8,0);
                        Vec3 b=a.add(radial(UP,spin+i*2.4+1.6).scale(.18)).add(0,.11,0);
                        d.beam(a,b,.058,LILAC,0,end);
                        d.beam(b,a.add(0,.32,0),.05,JADE,end,0);
                    }
                }
                case VFX_SKILL_OVERDRIVE -> {
                    double end=Math.min(1,fade*9);
                    if(age<12) d.floor(Layer.TETHER,o,2,r*Math.sqrt(age/12),spin,GOLD,1-age/12);
                    d.floor(Layer.RING,center,0,r*.64,spin,GOLD,.82*end);
                    d.floor(Layer.RING,center,1,r*.46,-spin,JADE,.68*end);
                    for(int s:new int[]{-1,1}){
                        Vec3 tilt=UP.add(radial(UP,spin).scale(.46*s)).normalize();
                        d.disc(Layer.RING,center.add(0,.86+.17*s,0),tilt,.83,spin*s,s>0?GOLD:JADE,.46*end);
                    }
                }
            }
        }
        d.finish();
    }
}








