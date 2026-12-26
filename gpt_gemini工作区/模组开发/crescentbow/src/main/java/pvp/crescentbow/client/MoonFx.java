package pvp.crescentbow.client;

import java.util.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.crescentbow.CrescentNet.Fx;
import static java.lang.Math.*;

@Mod.EventBusSubscriber(modid="crescentbow",value=Dist.CLIENT)
public final class MoonFx {
    private static final int ICE=0x78faff,GOLD=0xffcf61,VIOLET=0xbf84ff;
    private static final Map<Integer,Pose> poses=new HashMap<>();
    private static final List<Effect> effects=new ArrayList<>();
    private static final Map<Integer,Effect> shots=new HashMap<>();
    private static int clock, impacts;
    private static long impactTick;
    private record Pose(int phase,double from,double target,double start,double duration) {
        double pull(double t){
            return LunarMotion.pull(phase,from,target,t-start,duration);
        }
    }
    private static final Pose REST=new Pose(0,0,0,-100,1);
    private record Effect(Fx fx,int start){}
    static double time(){return clock+Minecraft.getInstance().getFrameTime();}
    static PoseView state(ItemStack stack){
        var mc=Minecraft.getInstance();
        if(mc.level!=null)for(var player:mc.level.players()){
            if(player.getMainHandItem()!=stack)continue;
            Pose pose=poses.getOrDefault(player.getId(),REST);
            double t=time();
            if(player==mc.player && CrescentHud.releasing())return new PoseView(0,0,0);
            if(player==mc.player && CrescentHud.windup()>0)return new PoseView(1,CrescentHud.windup(),0);
            if(player==mc.player && CrescentHud.phase()!=0)
                return new PoseView(CrescentHud.phase(),CrescentHud.pull(),0);
            return new PoseView(pose.phase(),pose.pull(t),pose.phase()==0 && action(player.getId(),14)>0 ? LunarMotion.kick(t-pose.start(),pose.from()) : 0);
        }
        return new PoseView(0,0,0);
    }
    record PoseView(int phase,double pull,double kick){}
    static float action(int owner,int kind){
        if(kind>=12){
            Effect shot=shots.get(owner);
            return shot==null || shot.fx.kind()!=kind ? 0 :
                LunarMotion.sample(kind,(time()-shot.start)/shot.fx.life());
        }
        for(Effect e:effects)if(e.fx.owner()==owner && e.fx.kind()==kind){
            double q=min(1,(time()-e.start)/e.fx.life());
            return LunarMotion.sample(kind,q);
        }
        return 0;
    }
    public static boolean drawing(int id){
        if (poses.containsKey(id) && poses.get(id).phase()!=0) return true;
        for (Effect e:effects) if (e.fx.kind()==1 && e.fx.owner()==id) return true;
        return false;
    }
    static void clear(){shots.clear();poses.clear();effects.clear();clock=0;}
    static void tick(){
        clock++;
        var level=Minecraft.getInstance().level;
        shots.values().removeIf(e->clock-e.start>=e.fx.life() || level==null ||
            !(level.getEntity(e.fx.owner()) instanceof net.minecraft.world.entity.player.Player p)
            || !pvp.crescentbow.BowHand.active(p));
        poses.values().removeIf(v->clock-v.start>12);
        effects.removeIf(e->clock-e.start>=e.fx.life());
    }

    public static void receive(Fx f){
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        String sound=null;
        if(f.kind()==16){
            CrescentHud.feedback(f.stage());
            if(f.stage()==4)return;
            sound=f.stage()==2?"shatter":f.stage()==3?"reject":"confirm";
        }else if(f.kind()==0){
            Pose old=poses.get(f.owner());
            double now=time();
            double from=old==null ? 0 : old.pull(now);
            if(f.stage()==0 && Minecraft.getInstance().player!=null && f.owner()==Minecraft.getInstance().player.getId())
                from=Math.max(from,CrescentHud.pull());
            poses.put(f.owner(),new Pose(f.stage(),from,f.stage()==3?1:f.radius(),now,f.stage()==3?1:3));
            if(f.stage()==1 && (old==null || old.phase()==0))sound="draw";
            if(f.stage()==3 && (old==null || old.phase()!=3))sound="resonance";
        }else{
            if(f.kind()>=12 && f.kind()<=14){
                shots.put(f.owner(),new Effect(f,clock));
                if(f.kind()==14 && f.stage()==3)return; // perfect already has a release burst
            }
            if (f.kind()==1) {
                if (AaaBridge.available()) {
                    AaaBridge.spawn(level, "leap_burst", f.pos(), Vec3.ZERO, 1.0f);
                } else {
                    effects.add(new Effect(new Fx(8,f.owner(),f.pos(),f.axis(),1,8,0),clock));
                }
            }
            if (AaaBridge.available()) {
                var client=Minecraft.getInstance();
                boolean local=client.options.getCameraType().isFirstPerson() && client.player!=null && client.player.getId()==f.owner();
                switch (f.kind()) {
                    case 9 -> AaaBridge.spawn(level, "perfect_release", local?f.pos().add(f.axis().scale(1.7)):f.pos(), f.axis(), local?.49f:.95f);
                    case 10 -> AaaBridge.spawn(level, "perfect_impact", f.pos(), f.axis(), 1.0f);
                    case 12 -> AaaBridge.spawn(level, "fan_slash", local?f.pos().add(f.axis().scale(1.1)):f.pos(), f.axis(), local?.72f:1.15f);
                    case 2, 3 -> {
                        Vec3 normal = f.stage() > 0
                            ? Vec3.atLowerCornerOf(net.minecraft.core.Direction.from3DDataValue(f.stage() - 1).getNormal())
                            : f.axis();
                        AaaBridge.spawn(level, "ricochet_mirror", f.pos(), normal, f.kind() == 3 ? 1.15f : 0.95f);
                    }
                    case 15 -> {
                        if(level.getGameTime()!=impactTick){impactTick=level.getGameTime(); impacts=0;}
                        if(impacts++<6 && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(f.pos())<48*48)
                            AaaBridge.spawn(level,"starfall_impact",f.pos(),Vec3.ZERO,.85f);
                    }
                    case 7 -> {
                        if (f.stage() == 5) {
                            AaaBridge.spawn(level, "starfall_eclipse", f.pos(), Vec3.ZERO, Math.min(1.35f, Math.max(0.85f, f.radius() / 8f)));
                        }
                    }
                    default -> {}
                }
            }
            if(f.kind()==7)effects.removeIf(e->e.fx.owner()==f.owner() && e.fx.kind()==11);
            if(f.kind()==6 || f.kind()==1 || f.kind()==7 || f.kind()==11)
                effects.removeIf(e->e.fx.owner()==f.owner() && e.fx.kind()==f.kind());
            while(effects.size()>=96){
                int i=0;
                while(i<effects.size() && effects.get(i).fx.kind()==6)i++;
                if(i==effects.size())return;
                effects.remove(i);
            }
            effects.add(new Effect(f,clock));
            sound=switch(f.kind()){
                case 9,12,13,14 -> "release";
                case 10 -> "impact";
                case 11 -> "summon";
                case 1 -> "leap";
                case 2,3 -> "mirror";
                case 4 -> "shatter";
                case 7 -> f.stage()==5 ? "eclipse" : "rain";
                default -> null;
            };
        }
        if(sound!=null){
            Vec3 p=f.pos();
            if((f.kind()==11 || f.kind()==7) && Minecraft.getInstance().player!=null && Minecraft.getInstance().player.getId()==f.owner())
                p=Minecraft.getInstance().player.position().add(f.pos().subtract(Minecraft.getInstance().player.position()).normalize().scale(5));
            level.playLocalSound(p.x,p.y,p.z,SoundEvent.createVariableRangeEvent(new ResourceLocation("crescentbow",sound)),
                SoundSource.PLAYERS,f.kind()==7?.48f:.68f,f.kind()==3?1.32f:f.kind()==7?.86f+f.stage()*.055f:1f,false);
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || effects.isEmpty())return;
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        var buffers=mc.renderBuffers().bufferSource();
        var type=net.minecraftforge.client.ForgeRenderTypes.getUnlitTranslucent(MoonMesh.WHITE);
        var p=event.getPoseStack();
        var m=new MoonMesh(p,buffers.getBuffer(type));
        Vec3 camera=event.getCamera().getPosition();
        int particles=mc.options.particles().get().ordinal();
        int budget=48-16*particles;
        for(Effect e:effects){
            Fx f=e.fx;
            double age=clock-e.start+event.getPartialTick(), q=min(1,age/f.life());
            Vec3 pos=f.pos();
            if(f.kind()==1){
                var entity=mc.level.getEntity(f.owner());
                if(entity==null || !entity.isAlive() || entity.isInvisible())continue;
                pos=entity.getPosition(event.getPartialTick());
            }
            Vec3 rel=pos.subtract(camera);
            if(rel.lengthSqr()>96*96)continue;
            int lod=SkyArt.quality(particles,rel.lengthSqr(),effects.size());
            if(f.kind()!=6 && budget--<=0)continue;
            m.alpha=255;
            p.pushPose();
            p.translate(rel.x,rel.y,rel.z);
            double w=.042*(1-q)+.012;
            if(f.kind()==1){
                var owner=mc.level.getEntity(f.owner());
                if(owner!=null && lod>0){
                    Vec3 tail=owner.getDeltaMovement().scale(-1.6);
                    for(int side:new int[]{-1,1}){
                        Vec3 foot=new Vec3(side*.14,.12,0);
                        m.rod(foot,foot.add(tail).add(0,-.25,0),.032,ICE);
                    }
                }
                if(owner!=null && !(owner==mc.player && mc.options.getCameraType().isFirstPerson())){
                    Pose pose=poses.getOrDefault(f.owner(),REST);
                    double yaw=owner instanceof net.minecraft.world.entity.LivingEntity living
                        ? toRadians(living.yBodyRot):toRadians(owner.getYRot());
                    SkyArt.wings(m,q,time(),yaw,pose.pull(time()),pose.phase()==0?LunarMotion.kick(time()-pose.start(),pose.from()):0,lod);
                    m.alpha=255;
                }
            }
            if(f.kind()==11 && lod>0){
                var caster=mc.level.getEntity(f.owner());
                if(caster!=null && !caster.isInvisible() && !(caster==mc.player && mc.options.getCameraType().isFirstPerson())){
                    Vec3 origin=caster.getPosition(event.getPartialTick()).subtract(pos).add(0,2.1,0);
                    Vec3 tip=origin.add(0,1+q*q*12,0);
                    m.rod(tip,tip.add(0,-1.8,0),.064,GOLD);
                    for(int sign:new int[]{-1,1})m.rod(tip,tip.add(.22*sign,-.46,0),.067,SkyArt.WHITE);
                }
            }
            if(f.kind()==15){
                if(!AaaBridge.available()){
                    p.translate(0,.08,0);
                    p.mulPose(Axis.XP.rotationDegrees(90));
                    m.alpha=(int)(210*(1-q));
                    m.band(.18+q*.85,0,2*PI,18,.045*(1-q),ICE);
                    SkyArt.star(m,0,0,.16*(1-q),GOLD);
                }
            }else if(f.kind()>=12 && f.kind()<=14){
                if(f.kind()==12 && !AaaBridge.available()){
                    Vec3 forward=f.axis().normalize();
                    Vec3 side=forward.cross(new Vec3(0,1,0)).normalize();
                    if(side.lengthSqr()<.01)side=new Vec3(1,0,0);
                    Vec3 origin=forward.scale(1.25+3*q);
                    double reach=.55+1.8*sqrt(q);
                    for(int i=-14;i<14;i++){
                        double u=i/14.,v=(i+1)/14.;
                        double width=.24*(1-u*u);
                        Vec3 a=origin.add(side.scale(reach*u)).add(forward.scale(-.64*u*u));
                        Vec3 b=origin.add(side.scale(reach*v)).add(forward.scale(-.64*v*v));
                        m.alpha=(int)(220*(1-q));
                        m.point(a,ICE);m.point(b,ICE);
                        m.alpha=0;
                        m.point(b.add(forward.scale(-.24*(1-v*v))),0x316aff);
                        m.point(a.add(forward.scale(-width)),0x316aff);
                        m.alpha=(int)(235*(1-q));
                        m.rod(a,b,.012+.026*(1-u*u),0x88ffda);
                    }
                    p.translate(forward.x,forward.y,forward.z);
                    SkyArt.salvo(m,12,f.stage(),forward,q,lod);
                }else if(f.kind()!=12)SkyArt.salvo(m,f.kind(),f.stage(),f.axis(),q,lod);
            }else if(f.kind()==9 || f.kind()==10){
                if(f.kind()==9 && lod>0){
                    p.pushPose();
                    var dir=f.axis().normalize();
                    p.mulPose(new org.joml.Quaternionf().rotationTo(0,0,1,(float)dir.x,(float)dir.y,(float)dir.z));
                    m.alpha=(int)(205*(1-q));
                    p.translate(0,0,1.6+q*4);
                    m.band(.32+q,0,PI*2,32,.027,GOLD);
                    p.translate(0,0,.5+q);
                    m.band(.25+q*.7,0,PI*2,32,.019,ICE);
                    p.popPose();
                }
                if(!AaaBridge.available()){
                    Vec3 axis=f.axis().normalize();
                    if(axis.lengthSqr()>.5)p.mulPose(new org.joml.Quaternionf().rotationTo(0,0,1,(float)axis.x,(float)axis.y,(float)axis.z));
                    boolean hit=f.kind()==10;
                    if(!hit)p.translate(0,0,1.75+q*2);
                    double radius=(hit?.95:.55)*sqrt(q)+.06;
                    SkyArt.sparks(m,radius,q,GOLD,lod);
                    if(hit && lod>0)SkyArt.halo(m,0,0,radius*1.7,GOLD,(int)(224*(1-q)));
                    for(int i=0;i<4;i++){
                        double a=i*PI/2;
                        m.arc(radius,a+q,.95*(1-q),9,w,GOLD);
                        if(!hit)continue;
                        double len=radius*1.6;
                        m.line(len*cos(a),len*sin(a),len*q*cos(a),len*q*sin(a),w*.7,0xfffbe4);
                    }
                }
            }else if(f.kind()==2 || f.kind()==3 || f.kind()==5){
                {
                    Vec3 n=f.axis().normalize();
                    if((f.kind()==2 || f.kind()==3) && f.stage()>0){
                        var face=net.minecraft.core.Direction.from3DDataValue(f.stage()-1);
                        Vec3 normal=Vec3.atLowerCornerOf(face.getNormal());
                        Vec3 incoming=n.subtract(normal.scale(2*n.dot(normal)));
                        double len=(lod==0?1.5:4.5)*(1-q*q);
                        m.alpha=(int)(240*(1-q));
                        m.rod(incoming.scale(-len),Vec3.ZERO,w,VIOLET);
                        m.rod(Vec3.ZERO,n.scale(len),w,f.kind()==3?GOLD:SkyArt.WHITE);
                        n=normal;
                    }
                    if(n.lengthSqr()>.5)p.mulPose(new org.joml.Quaternionf().rotationTo(0,0,1,(float)n.x,(float)n.y,(float)n.z));
                    if(f.kind()==5){
                        for(int i=-1;i<=1;i++)m.rod(new Vec3(i*.26,0,0),new Vec3(i*.36,.15,1.6*q),w,0x7cffba);
                    }else{
                        if(!AaaBridge.available())SkyArt.mirror(m,q,f.kind()==3,lod);
                        else {
                            m.alpha=(int)(245*(1-q*q));
                            m.band(.72+.14*q,q*.4,PI*2,6,.05,f.kind()==3?GOLD:VIOLET);
                            for(int i=0;i<6;i++){
                                double a=i*PI/3+q*.4;
                                SkyArt.star(m,.8*cos(a),.8*sin(a),.06,ICE);
                            }
                        }
                    }
                }
            }else if(f.kind()==4){
                for(int i=0;i<4;i++){
                    double a=PI*.5*i+q*.9;
                    double r=.9*(1-q);
                    m.line(r*cos(a),r*sin(a),-r*cos(a),-r*sin(a),w*1.4,i%2==0?GOLD:VIOLET);
                }
                for(int i=0;i<14;i++){
                    Vec3 v=new Vec3(cos(i*2.4),i/7.-1,sin(i*2.4));
                    m.rod(v.scale(q),v.scale(q+.27),w*1.6,i%2==0?VIOLET:GOLD);
                }
            }else{
                p.translate(0,.12,0);
                p.mulPose(Axis.XP.rotationDegrees(90));
                if(f.kind()==1){
                    m.band(.78,age*.12,PI*1.6,24,w,ICE);
                    m.band(.63,age*.12+.25,PI*1.4,22,w,0xffffff);
                    for(int i=0;i<4+lod*2;i++){
                        double a=i*PI/(2+lod)+age*.06;
                        SkyArt.star(m,.82*cos(a),.82*sin(a),.046,GOLD);
                    }
                }else if(f.kind()==8){
                    SkyArt.sparks(m,.6+q,q,ICE,lod);
                    m.band(.4+age*.29,0,2*PI,32,w,ICE);
                    for(int i=0;i<8;i++){
                        double a=i*PI/4;
                        m.rod(new Vec3(.5*cos(a),.5*sin(a),0),new Vec3((.6+q)*cos(a),(.6+q)*sin(a),-q*1.24),w,SkyArt.WHITE);
                    }
                    m.band(.25+age*.24,0,2*PI,32,w,GOLD);
                }else if(f.kind()==6){
                    int c=f.stage()<0?0xff493c:ICE;
                    m.band(f.radius()-.17,0,PI*2,52+12*lod,.17,c);
                    // A narrow upright edge keeps the boundary legible from the ground.
                    for(int i=0;i<48;i++){
                        double a=PI*i/24,b=PI*(i+1)/24,r=f.radius();
                        m.alpha=220;
                        m.vertex(r*cos(a),r*sin(a),.05,c,0,0);
                        m.vertex(r*cos(b),r*sin(b),.05,c,1,0);
                        m.alpha=8;
                        m.vertex(r*cos(b),r*sin(b),-.34,c,1,1);
                        m.vertex(r*cos(a),r*sin(a),-.34,c,0,1);
                    }
                    m.alpha=255;
                    for(int i=0;i<8;i++){
                        double a=i*PI/4+time()*.027;
                        m.band(f.radius()*.89,a,.55,8,.075,c);
                        if(f.stage()<0)for(int sign:new int[]{-1,1})
                            m.line(f.radius()*.78*cos(a),f.radius()*.78*sin(a),f.radius()*.9*cos(a+.09*sign),f.radius()*.9*sin(a+.09*sign),.065,c);
                        m.line(f.radius()*cos(a),f.radius()*sin(a),f.radius()*.8*cos(a),f.radius()*.8*sin(a),.05,c);
                    }
                }else if(f.kind()==7 || f.kind()==11){
                    SkyArt.sky(m,f.stage(),f.radius(),q,time(),lod);
                }
            }
            p.popPose();
        }
        buffers.endBatch(type);
    }
}
