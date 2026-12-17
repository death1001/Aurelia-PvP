package pvp.classskills;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static pvp.classskills.SupportDraw.*;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;


@Mod.EventBusSubscriber(modid = ClassSkillsMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SupportVfxRenderer {
    public static final class ActiveVfx {
        public final String vfxId;
        public final double x, y, z;
        public final double tx, ty, tz;
        public final float radius;
        public final int totalTicks;
        public final int casterEntityId;
        public final int primaryTargetId;
        public final int[] extraEntityIds;
        public int ageTicks;
        final List<Vec3> trail = new ArrayList<>();

        public ActiveVfx(ClassSkillsMod.S2CSkillVfxPacket p) {
            this.vfxId = p.vfxId();
            this.x = p.x();
            this.y = p.y();
            this.z = p.z();
            this.tx = p.tx();
            this.ty = p.ty();
            this.tz = p.tz();
            this.radius = p.radius();
            this.totalTicks = Math.max(1, p.durationTicks());
            this.casterEntityId = p.casterEntityId();
            this.primaryTargetId = p.primaryTargetId();
            this.extraEntityIds = p.extraEntityIds() == null ? new int[0] : p.extraEntityIds();
        }
    }


    private static final List<ActiveVfx> ACTIVE = new ArrayList<>();
    private static ClientLevel world;
    private static final int GOLD=0xffb635, WHITE=0xfff3bd, BLUE=0x4bdfff, JADE=0x55ffb5,
        PURPLE=0xb777ff, RED=0xff2345, WINE=0xa20d34;

    private static void sync(ClientLevel level) {
        if (world!=level) {
            ACTIVE.clear();
            world=level;
        }
    }

    public static void onVfxPacket(ClassSkillsMod.S2CSkillVfxPacket pkt) {
        sync(Minecraft.getInstance().level);
        if (world==null) return;
        if (ACTIVE.size()>=64) ACTIVE.remove(0);
        ACTIVE.add(new ActiveVfx(pkt));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getInstance();
        sync(mc.level);
        if (world==null || mc.isPaused()) return;
        Iterator<ActiveVfx> it=ACTIVE.iterator();
        while (it.hasNext()) {
            ActiveVfx v=it.next();
            int tail=SupportSkills.VFX_BLINK_RESCUE.equals(v.vfxId)?8:0;
            if (++v.ageTicks>=v.totalTicks+tail) {
                it.remove();
            } else if (SupportSkills.VFX_BERSERK.equals(v.vfxId)) {
                Entity e=world.getEntity(v.primaryTargetId);
                if (e==null || !e.isAlive()) {
                    v.trail.clear();
                    continue;
                }
                Vec3 last=e.getPosition(0);
                if (last.distanceToSqr(e.position())>16) {
                    v.trail.clear();
                    continue;
                }
                v.trail.add(0,last);
                if (v.trail.size()>7) v.trail.remove(7);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc=Minecraft.getInstance();
        sync(mc.level);
        if (ACTIVE.isEmpty()) return;
        SupportDraw d=new SupportDraw(event.getPoseStack(),event.getCamera(),mc.options.getCameraType().isFirstPerson());
        try {
            float partial=event.getPartialTick();
            for (ActiveVfx v:ACTIVE) {
                d.target(null);
                double t=v.ageTicks+partial;
                Vec3 start=new Vec3(v.x,v.y,v.z);
                Vec3 end=new Vec3(v.tx,v.ty,v.tz);
                switch (v.vfxId) {
                    case SupportSkills.VFX_SHIELD -> shield(d,v,start,t,partial);
                    case SupportSkills.VFX_BLINK_RESCUE -> rescue(d,v,start,end,t,partial);
                    case SupportSkills.VFX_BERSERK -> rage(d,v,start,t,partial);
                }
            }
        } finally {
            d.finish();
        }
    }

    private static double unit(double t) { return max(0,min(1,t)); }
    private static double ease(double t) { return 1-pow(1-unit(t),3); }

    // Procedural particles keep their phase across frames without spawning game entities.
    private static void dust(SupportDraw d,Vec3 p,double t,int count,double r,double h,int color,double alpha) {
        for (int i=0;i<count;i++) {
            double f=(t+i*.618034)%1;
            Vec3 q=p.add(radial(i*2.4+f*3,r*(.55+.45*sin(i*31.7)))).add(0,h*f,0);
            d.spark(STAR,q,.065+.055*(i%3),color,alpha*sin(PI*f));
        }
    }

    private static void shield(SupportDraw d,ActiveVfx v,Vec3 p,double t,float pt) {
        if (t<44 && d.near(p)) {
            double u=unit(t/7)-1;
            double r=v.radius*(1+2.15*u*u*u+1.15*u*u);
            double a=unit((44-t)/24);
            d.floor(SUN,p,1,r,t*.024,GOLD,a);
            d.floor(AEGIS,p,0,r*.65,-t*.042,WHITE,a*.95);
            d.floor(RING,p,2,v.radius*ease(t/14),0,WHITE,unit(1-t/16));
            dust(d,p,t/27,45,r,2.8,GOLD,a);
        }
        double fade=unit((v.totalTicks-t)/30);
        for (int id:v.extraEntityIds) {
            Entity e=world.getEntity(id);
            if (e==null || !e.isAlive()) continue;
            d.target(e);
            Vec3 q=e.getPosition(pt);
            if (!d.near(q)) continue;
            if (t<22) {
                d.floor(AEGIS,q,2,1.35*ease(t/5),t*.09,WHITE,1-t/22);
                d.column(q,1.19,2*ease(t/9),GOLD,.48*(1-t/22));
            }
            d.floor(HALO,q,1,.8,t*.032,GOLD,fade*(.54+.18*cos(t*.16)));
            for (int i=0;i<3;i++) {
                double angle=t*.072+TAU*i/3;
                Vec3 center=q.add(radial(angle,.83)).add(0,.86+.29*sin(angle),0);
                d.spark(GLOW,center,.43,GOLD,fade*.66);
                d.spark(GEM,center,.29,GOLD,fade);
                d.spark(GEM,center,.14,WHITE,fade);
            }
            dust(d,q,t/41,4,.98,1.55,WHITE,fade*.72);
        }
    }

    private static void pulse(SupportDraw d,Vec3 a,Vec3 b,double u,boolean arc) {
        a=a.add(0,1,0);
        b=b.add(0,1,0);
        double head=u*1.42;
        Vec3 prev=null;
        for (int i=0;i<=16;i++) {
            double f=unit(head-.42+i*.42/16);
            Vec3 q=a.lerp(b,f).add(0,arc?1.4*sin(f*PI):0,0);
            if (prev!=null && prev.distanceToSqr(q)>.000001) {
                double strength=i/16.0;
                d.strip(BEAM,prev,q,.38,arc?RED:BLUE,.84*strength);
                d.strip(BEAM,prev,q,.098,WHITE,strength);
            }
            prev=q;
        }
        d.spark(STAR,prev,.52,arc?GOLD:BLUE,unit((1-u)*4));
    }

    private static void rescue(SupportDraw d,ActiveVfx v,Vec3 start,Vec3 p,double t,float pt) {
        if (t<20 && d.near(start)) {
            d.floor(COMPASS,start,1,2.1*pow(1-unit(t/15),2),-.17*t,BLUE,1-t/20);
            dust(d,start,t/20,21,1.8,2,WHITE,1-t/20);
        }
        if (t<9 && start.distanceToSqr(p)<=48*48 && d.near(p)) pulse(d,start,p,t/9,false);
        if (t<v.totalTicks && d.near(p)) {
            double a=unit((v.totalTicks-t)/14), r=v.radius;
            d.floor(SKY,p,0,r,.021*t,BLUE,a);
            d.floor(COMPASS,p,1,r*.76*ease(t/6),-.041*t,WHITE,a*.87);
            d.floor(LIFE,p,2,r*.44*ease(t/7),.058*t,JADE,a);
            if (t<13) {
                double f=1-t/13;
                d.floor(RING,p,1,r*ease(t/13),0,JADE,sqrt(f));
                d.column(p,2.4*f,16,BLUE,.36*f);
                d.column(p,1.35*f,12,JADE,.53*f);
            }
        }
        Entity ally=world.getEntity(v.primaryTargetId);
        if (t<30 && ally!=null && ally.isAlive()) {
            d.target(ally);
            Vec3 q=ally.getPosition(pt);
            if (d.near(q)) {
                double fade=unit((30-t)/9);
                for (int i=0;i<2;i++) {
                    Vec3 prev=null;
                    for (int j=0;j<=30;j++) {
                        double s=j/30.0;
                        Vec3 next=q.add(radial(i*PI+t*.21+s*8,.71)).add(0,s*1.85+t*.019,0);
                        if (prev!=null) d.strip(BEAM,prev,next,.135,i==0?JADE:GOLD,fade*sin(PI*s));
                        prev=next;
                    }
                }
                d.spark(STAR,q.add(0,ally.getBbHeight()+.48,0),.53+.12*sin(t*.4),WHITE,fade);
                dust(d,q,t/23,18,1,2.65,JADE,fade);
            }
        }
        for (int id:v.extraEntityIds) {
            Entity e=world.getEntity(id);
            if (e==null || !e.isAlive()) continue;
            d.target(e);
            Vec3 q=e.getPosition(pt);
            if (!d.near(q)) continue;
            if (t>=v.totalTicks) {
                double u=(t-v.totalTicks)/8;
                for (int i=0;i<18;i++) {
                    Vec3 shard=q.add(radial(i*TAU/18,.7+1.1*ease(u))).add(0,.9+sin(i*4)*u,0);
                    d.spark(STAR,shard,.2,PURPLE,1-u);
                }
                continue;
            }
            d.floor(SEAL,q,0,1.1,t*.049,PURPLE,.98);
            d.floor(HALO,q,1,.81,-t*.073,BLUE,.91);
            for (int i=0;i<2;i++) {
                Vec3 prev=null;
                for (int j=0;j<=20;j++) {
                    double a=j*TAU/20+(i==0?1:-1)*t*.05;
                    Vec3 next=q.add(radial(a,.74)).add(0,.84+(i==0?1:-1)*.43*sin(a),0);
                    if (prev!=null) {
                        d.strip(BEAM,prev,next,.13,PURPLE,.73);
                        d.strip(LINK,prev,next,j%2==0?.126:.077,j%5==0?GOLD:PURPLE,1);
                    }
                    prev=next;
                }
            }
        }
    }

    private static void rage(SupportDraw d,ActiveVfx v,Vec3 start,double t,float pt) {
        Entity e=world.getEntity(v.primaryTargetId);
        if (e==null || !e.isAlive()) return;
        d.target(e);
        Vec3 q=e.getPosition(pt);
        if (!d.near(q)) return;
        if (v.primaryTargetId!=v.casterEntityId && t<8) pulse(d,start,q,t/8,true);
        if (t<24) {
            double a=1-t/24;
            d.floor(FANG,q,1,2.4*ease(t/5),t*.155,RED,sqrt(a));
            d.floor(RING,q,2,2.4*ease(t/13),0,GOLD,unit(1-t/15));
            d.column(q,1.22*a,4*a,RED,.64*unit(1-t/14));
            dust(d,q,t/19,22,2.1,2.2,RED,a);
        }
        double fade=unit((v.totalTicks-t)/30);
        if (fade<1) fade*=.74+.26*cos(t*1.12);
        d.floor(RAGE,q,0,1.15,-t*.056,RED,fade*(.8+.2*cos(t*.38)));
        d.floor(HALO,q,1,.54,t*.08,GOLD,fade*.81);
        dust(d,q,t/19,13,.9,2,RED,fade);
        dust(d,q,t/15,7,.82,1.66,GOLD,fade);
        Vec3 prev=q;
        for (int i=0;i+1<v.trail.size();i++) {
            Vec3 past=v.trail.get(i);
            if (i+1<v.trail.size()) past=v.trail.get(i+1).lerp(past,pt);
            double speed=past.distanceTo(prev);
            if (speed>.18 && speed<4) {
                double strength=fade*(1-(i+pt)/8);
                d.strip(BEAM,prev.add(0,.68,0),past.add(0,.68,0),.37,WINE,strength);
                d.strip(BEAM,prev.add(0,.52,0),past.add(0,.52,0),.09,RED,strength);
                d.spark(STAR,past.add(0,.48+i*.055,0),.14,GOLD,strength);
            }
            prev=past;
        }
    }
}
