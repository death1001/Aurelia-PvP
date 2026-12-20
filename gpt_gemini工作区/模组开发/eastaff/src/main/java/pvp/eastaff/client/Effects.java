package pvp.eastaff.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.*;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static pvp.eastaff.client.Fx.*;
import pvp.eastaff.*;

@Mod.EventBusSubscriber(modid=Ea.ID,value=Dist.CLIENT)
public final class Effects {
    static final RenderType LIGHT=RenderType.entityTranslucent(new ResourceLocation("eastaff","textures/effect/ivory.png"));
    static long last=Long.MIN_VALUE;
    private static final DustParticleOptions GOLD=new DustParticleOptions(new org.joml.Vector3f(1,.58f,.08f),.78f);
    private static final DustParticleOptions RED=new DustParticleOptions(new org.joml.Vector3f(.95f,.025f,.018f),1.18f);
    static void tick(ClientLevel w,long t){
        if(t==last)return;
        last=t;
        var mc=Minecraft.getInstance();
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        boolean low=mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL;
        int[] budget={low?8:64};
        for(var s:scenes.values())s.treasury.particles(t,eye,budget);
        for(var m:motions.values()){
            if(!(w.getEntity(m.caster()) instanceof Player p)||!Ea.holding(p)||p.distanceToSqr(eye)>3600)continue;
            double age=t-m.start(),end=m.slot()==1?14:m.slot()==2?17:52;
            if(age>end)continue;
            for(int i=0;i<(low?1:6)&&budget[0]-->0;i++){
                double a=w.random.nextDouble()*6.28,r=.4+w.random.nextDouble()*1.6;
                Vec3 v=new Vec3(Math.cos(a)*r,w.random.nextDouble()*2-1,Math.sin(a)*r);
                Vec3 pt=p.position().add(0,1,0).add(v);
                if(m.slot()==3)w.addParticle(ParticleTypes.END_ROD,pt.x,pt.y,pt.z,0,.14,0);
                else w.addParticle(ParticleTypes.ENCHANT,pt.x,pt.y,pt.z,-v.x,-v.y,-v.z);
                w.addParticle(m.slot()==1?RED:GOLD,pt.x,pt.y,pt.z,-v.x*.1,.06,-v.z*.1);
            }
        }
        for(var r:rifts){
            double dt=t-r.start();
            if(dt<0||dt>28)continue;
            for(int i=0;i<(low?2:12)&&budget[0]-->0;i++){
                var v=r.direction();double a=(w.random.nextFloat()-.5)*Math.toRadians(2*r.half());
                var pt=r.pos().add(v.yRot((float)a).scale(1+w.random.nextDouble()*14));
                w.addParticle(i%3==0?ParticleTypes.FIREWORK:RED,pt.x,pt.y,pt.z,v.x*.19,w.random.nextDouble()*.2,v.z*.19);
            }
        }
        for(var link:links.values()){
            if(budget[0]--<=0)break;
            double a=t*.46;var p=link.b().at().add(.64*Math.cos(a),.1+(t%18)*.1,.64*Math.sin(a));
            w.addParticle(GOLD,p.x,p.y,p.z,0,.052,0);
            if(t-link.start()==39)for(int k=0;k<12;k++)
                w.addParticle(ParticleTypes.FIREWORK,p.x,p.y,p.z,.15*Math.cos(k),.11,.15*Math.sin(k));
        }
    }
    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles e){
        var mc=Minecraft.getInstance();
        if(mc.player==null||world==null)return;
        var m=motions.get(mc.player.getId());if(m==null)return;
        double a=world.getGameTime()-m.start()+e.getPartialTick()-(m.slot()==1?14:m.slot()==2?22:49);
        if(a<0||a>6)return;
        float gain=(float)((1-a/6)*(m.slot()==2?.32:.68)*mc.options.screenEffectScale().get());
        e.setPitch(e.getPitch()+gain*(float)Math.sin(a*3));
        e.setRoll(e.getRoll()+gain*.58f*(float)Math.sin(a*4));
    }
    static void portals(Draw d,double t){
        for(var m:motions.values()){
            var p=world.getEntity(m.caster());if(p==null)continue;
            double age=t-m.start();
            if(m.slot()==3&&age>10&&age<56){
                var center=p.position().add(0,Config.gateHeight(),0);
                for(int i=0;i<4;i++)d.ring(center.add(0,-i*.45,0),(10+12*i)*Math.min(1,(age-10)/29),
                    age*(i%2==0?.025:-.033),0xffce64,(float)Math.min(.6,(56-age)/10));
                d.ring(p.position().add(0,.06,0),3,age*.073,0xffca65,.83f);
            }
            if(m.slot()==1&&age<15){
                Vec3 v=p.getLookAngle(),right=v.cross(Y).normalize(),up=right.cross(v);
                for(int k=1;k<4;k++){
                    double a=k*age*.18;
                    d.sprite(p.getEyePosition().add(v.scale(k*.72)),right.scale(Math.cos(a)).add(up.scale(Math.sin(a))),
                        up.scale(Math.cos(a)).subtract(right.scale(Math.sin(a))),0xff4521,.44f);
                }
            }
        }
    }
    static void render(Draw d,double t,boolean low){
        for(var l:links.values()){
            var target=world.getEntity(l.b().entity());
            double height=target==null?1.8:target.getBbHeight(),radius=target==null?.46:target.getBbWidth()*.55+.13;
            double age=t-l.start(),dist=d.eye().distanceToSqr(l.b().at());
            if(age<0||age>=40||dist>80*80)continue;
            float alpha=(float)Math.min(1,(40-age)/4);
            boolean detail=!low&&dist<28*28;
            var center=l.b().at().add(0,height*.48,0);
            for(int k=0;k<4;k++){
                double a=k*Math.PI/2+.4;
                var from=center.add(Math.cos(a)*(radius+1.7),height*(k%2==0?.57:-.39),Math.sin(a)*(radius+1.7));
                int count=detail?24:10;
                Vec3 prev=from;
                for(int i=1;i<=count;i++){
                    double f=Math.min(i/(double)count,age/6),angle=a+Math.max(0,f-.46)*5;
                    double size=radius+Math.max(0,1-age/8)*.41;
                    Vec3 goal=center.add(Math.cos(angle)*size,height*((k%2==0?1:-1)*.23+(f-.65)*.32),Math.sin(angle)*size);
                    Vec3 next=from.lerp(goal,Math.min(1,f/.46)).add(0,-Math.sin(Math.PI*f)*Math.max(0,.52-age*.057),0);
                    if(detail)link(d,prev,next,i,alpha);
                    else d.beam(prev,next,.052,0xffd051,alpha);
                    prev=next;
                    if(f>=age/6)break;
                }
            }
        }
        for(var r:rifts){
            double age=t-r.start();
            if(age<0||age>45)continue;
            float f=(float)Math.min(1,(45-age)/22);
            var v=r.direction();var side=v.cross(Y).normalize();var up=side.cross(v);
            Vec3 prev=null;
            for(int i=0;i<=36;i++){
                double a=(i-18)*Math.toRadians(r.half())/18;
                var next=r.pos().add(v.scale(11*Math.cos(a))).add(side.scale(11*Math.sin(a)))
                    .add(up.scale(.43*Math.sin(i*13.7)+.056*(i-18)));
                if(prev!=null){
                    d.beam(prev,next,.235*f,0xff1b22,.86f*f);
                    d.beam(prev.add(v.scale(-.06)),next.add(v.scale(-.06)),.138*f,0x22061b,f);
                    if(!low){
                        var branch=next.add(up.scale(f*Math.sin(i*64.1)*1.1)).add(side.scale(.26));
                        d.beam(next,branch,.024,0xffc46b,f);
                        d.beam(branch,branch.add(up.scale(.3*Math.cos(i+age*.24))).add(side.scale(-.14)),.013,0xff3326,f);
                    }
                }
                prev=next;
            }
        }
    }
    private static void link(Draw d,Vec3 a,Vec3 b,int index,float alpha){
        var dir=b.subtract(a).normalize();
        Vec3 perp=dir.cross(Math.abs(dir.y)>.94?X:Y).normalize();
        if(index%2==0)perp=dir.cross(perp);
        Vec3 center=a.lerp(b,.5),along=b.subtract(a).scale(.66);
        Vec3 last=center.add(along);
        for(int i=1;i<=8;i++){
            var p=center.add(along.scale(Math.cos(i*Math.PI/4))).add(perp.scale(.045*Math.sin(i*Math.PI/4)));
            d.beam(last,p,.016,i<4?0xfff2a5:0xea8f24,alpha);last=p;
        }
    }
}
