package pvp.spiderman.client;

import java.util.*;
import net.minecraft.client.Minecraft;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.spiderman.network.FxPacket;
import static pvp.spiderman.network.FxPacket.*;
import static pvp.spiderman.client.Silk.*;
import static java.lang.Math.*;

@Mod.EventBusSubscriber(modid="spiderman", value=Dist.CLIENT)
public final class ClientDomainHandler {
    private record Dome(float radius,long end) {}
    private record Burst(Entity actor,Vec3 origin,FxPacket fx,long start,int duration) {}
    private static final Map<Integer,Dome> domes=new HashMap<>();
    private static final List<Burst> bursts=new ArrayList<>();

    @SubscribeEvent
    public static void reset(ClientPlayerNetworkEvent.LoggingOut e) { clear(); }

    @SubscribeEvent
    public static void unload(net.minecraftforge.event.level.LevelEvent.Unload e) {
        if(e.getLevel().isClientSide()) clear();
    }

    private static void clear() {
        domes.clear();
        bursts.clear();
    }

    public static void onSync(int id,float radius,int ticks) {
        var level=Minecraft.getInstance().level;
        if(id<0) domes.clear();
        else if(ticks<=0) domes.remove(id);
        else if(level!=null) domes.put(id,new Dome(radius,level.getGameTime()+ticks));
    }

    static boolean active(int id) { return domes.containsKey(id); }

    public static void play(FxPacket fx) {
        var level=Minecraft.getInstance().level;
        if(level==null) return;
        Entity e=level.getEntity(fx.id());
        if(e==null) return;
        if(fx.kind()==JUMP && e==Minecraft.getInstance().player) AbilityHud.jump(level.getGameTime());
        int life=switch(fx.kind()) {
            case WEAVE, RELEASE -> 28;
            case SLOW -> 60;
            default -> 12;
        };
        if(bursts.size()>=96) bursts.remove(0);
        if (fx.kind()==PULL || fx.kind()==SLOW || fx.kind()==WEAVE || fx.kind()==RELEASE)
            level.playLocalSound(e.getX(),e.getY(),e.getZ(),switch(fx.kind()) {
                case PULL -> net.minecraft.sounds.SoundEvents.FISHING_BOBBER_RETRIEVE;
                case SLOW -> net.minecraft.sounds.SoundEvents.SLIME_BLOCK_PLACE;
                default -> net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME;
            },net.minecraft.sounds.SoundSource.PLAYERS,.6f,fx.kind()==RELEASE?.65f:1.35f,false);
        bursts.add(new Burst(e,e.position(),fx,level.getGameTime(),life));
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || (domes.isEmpty() && bursts.isEmpty())) return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if(level==null) return;
        float pt=event.getPartialTick();
        double now=level.getGameTime()+pt;
        Vec3 eye=event.getCamera().getPosition();
        var poses=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        var type=SilkLayer.TYPE;
        poses.pushPose();
        try {
            // Translate each point before float conversion for distant worlds.
            Silk s=new Silk(buffers.getBuffer(type),poses.last().pose(),Vec3.ZERO);
            domes.values().removeIf(d->d.end<=now);
            domes.forEach((id,d)->{
                Entity e=level.getEntity(id);
                if(e!=null && e.position().distanceToSqr(eye)<96*96)
                    dome(s,e.getPosition(pt).subtract(eye).add(0,.055,0),d.radius,d.end-now);
            });
            bursts.removeIf(b->b.actor.isRemoved() || now-b.start>=b.duration);
            for(Burst b:bursts) if(b.actor.position().distanceToSqr(eye)<64*64)
                animate(s,b,eye,pt,max(0,now-b.start));
            buffers.endBatch(type);
        } finally { poses.popPose(); }
    }

    static void dome(Silk s,Vec3 c,double r,double left) {
        double age=pvp.spiderman.domain.DomainManager.DURATION_TICKS-left;
        double reach=min(1,max(.001,age/10));
        double height=min(min(1,max(0,(age-10)/18)),left/16);
        int glow=left<60?(int)(168+75*sin(left*.7)):175;
        int n=c.lengthSqr()>1600?6:12;
        s.web(c,reach*r,GOLD,108);
        s.ring(c.add(0,.13,0),r*reach*.978,64,.024,GOLD,220);
        // Broken orbit of rising fire, with eight pointed gate motifs.
        for(int i=0;i<64;i++) {
            double angle=i*TAU/64;
            double heat=.5+.5*sin(angle*8-age*.18);
            double h=reach*(.14+.45*heat+(i%8==0?1.15:0))*min(1,left/12);
            Vec3 foot=c.add(radial(angle,r*reach,.04));
            Vec3 tip=c.add(radial(angle+.02,r*reach,h));
            s.line(foot,tip,.045,RED,168);
            if(i%8==0) {
                for(int sign:new int[]{-1,1}) {
                    Vec3 shoulder=c.add(radial(angle+sign*.045,r*reach,h*.43));
                    s.line(foot,shoulder,.032,GOLD,210);
                    s.line(shoulder,tip,.032,GOLD,225);
                }
            }
            if(i%2==0) {
                double f=(age*.021+i*.618)%1;
                Vec3 spark=tip.add(radial(angle+.8,.34*f,f*2.6));
                s.line(spark,spark.add(.02,.16,0),.037,GOLD,(int)(235*(1-f)));
            }
        }
        s.ring(c,r*reach,48,.055,RED,glow);
        if(age<34) s.ring(c,r*(age%17)/17,32,.07,GOLD,165);
        if(height<=0) return;
        if(left<16) {
            for(int i=0;i<48;i++) {
                double a=TAU*i/48;
                Vec3 q=c.add(radial(a,r+(1-height)*1.7,height*(1+i%6)));
                s.line(q,q.add(radial(a,.36,.42)),.041,i%2==0?GOLD:RED,(int)(230*height));
            }
        }
        for(int i=0;i<16;i++) {
            double a=i*TAU/16;
            Vec3 prev=c.add(radial(a,r,0));
            for(int k=1;k<=n;k++) {
                double theta=height*PI*.5*k/n;
                double radius=r*cos(theta), y=r*sin(theta);
                Vec3 p=c.add(radial(a,radius,y));
                int alpha=(int)(107+55*cos(age*.18-k*.75));
                s.line(prev,p,i%2==0?.046:.024,i%2==0?GOLD:RED,glow);
                if(i%2==0 && k==1+(int)(age*.42)%n)
                    s.line(prev,p,.061,0xfff6ab,230);
                if(k%2==0) {
                    Vec3 mid=c.add(radial(a+PI/16,radius*.94,y-.18*height));
                    s.line(p,mid,.022,GOLD,alpha);
                    s.line(mid,c.add(radial(a+PI/8,radius,y)),.022,RED,alpha);
                }
                prev=p;
            }
            double f=(age/44+i*.618)%1;
            Vec3 ember=c.add(radial(a+f*.12,r*.94,3*f));
            s.line(ember,ember.add(.04,.2,0),.036,GOLD,(int)(200*(1-f)));
        }
    }

    private static void animate(Silk s,Burst b,Vec3 eye,float pt,double t) {
        Vec3 p=b.actor.getPosition(pt).subtract(eye).add(0,.06,0);
        double f=t/b.duration;
        int fade=(int)(210*(1-f));
        int data=b.fx.data();
        switch(b.fx.kind()) {
            case SLOW -> {
                double size=min(1,t/4)*min(1,(60-t)/6);
                s.web(p,1.35*size,ICE,170);
                Vec3 center=p.add(0,b.actor.getBbHeight()*.47,0);
                if(t<13 && center.lengthSqr()>1.5)
                    s.bloom(center,min(1,t/4)*(1+t*.055),t*.025,ICE,(int)(245*(1-t/13)));
                for(int i=0;i<8;i++) {
                    double a=i*PI/4;
                    Vec3 anchor=p.add(radial(a,1.08*size,0));
                    Vec3 tip=p.add(radial(a+.6,size*(b.actor.getBbWidth()*.55+.1),.62+.29*(i%2)));
                    s.line(anchor,tip,.022,ICE,185);
                }
                Vec3 prev=p;
                for(int i=0;i<=48;i++) {
                    Vec3 q=p.add(radial(i*PI/6+t*.035,size*(b.actor.getBbWidth()*.55+.1),.08+i*.021));
                    s.line(prev,q,.018,i%3==0?ICE:WHITE,175);
                    prev=q;
                }
                if(t<8) s.ring(p.add(0,.8,0),t*.24,16,.04,ICE,(int)(200-24*t));
            }
            case PULL -> {
                Entity caster=b.actor.level().getEntity(data);
                if(caster==null) return;
                Vec3 hand=Silk.hand(caster,pt).subtract(eye);
                Vec3 chest=p.add(0,b.actor.getBbHeight()*.5,0);
                if(f>.8) chest=chest.lerp(hand,(f-.8)*5);
                s.cable(hand,chest,t,.5*pow(1-f,5),true);
                if(chest.lengthSqr()>1.2) {
                    s.bloom(chest,.52*(1-.6*f),.2,RED,fade);
                    Vec3 knot=chest.lerp(hand,min(1,t/10));
                    s.bloom(knot,.18,t*.25,GOLD,fade);
                }
                for(int i=0;i<8;i++) {
                    Vec3 tip=chest.add(radial(i*PI/4,.4,(i%3-1)*.35));
                    s.line(chest,tip,.022,WHITE,fade);
                    s.line(tip,tip.add(chest.subtract(hand).normalize().scale(1.3)),.014,RED,fade);
                }
            }
            case JUMP, LAND -> {
                Vec3 origin=b.origin.subtract(eye).add(0,.06,0);
                s.ring(origin,(.15+f)*(1.65+data*.14),24,.045,WHITE,fade);
                s.web(origin,1.2,ICE,fade);
                if(b.fx.kind()==JUMP) for(int i:new int[]{-1,1}) {
                    Vec3 foot=p.add(i*.18,0,0);
                    s.line(foot,foot.lerp(origin,.52),.041,i<0?RED:ICE,fade);
                }
            }
            case WEAVE, RELEASE -> {
                double u=b.fx.kind()==WEAVE?f:1-f;
                s.web(p,1.6,RED,fade);
                for(int i=0;i<12;i++) {
                    double a=i*PI/6+t*.16;
                    Vec3 prev=p.add(radial(a,.48,0));
                    for(int k=1;k<=12;k++) {
                        double h=k/12.*min(1,u*1.6);
                        Vec3 q=p.add(radial(a+h*PI,.46+.18*sin(h*PI)+max(0,u-.72)*6,h*2));
                        s.line(prev,q,.024,i%3==0?WHITE:i%2==0?RED:ICE,min(155,fade*2));
                        prev=q;
                    }
                }
            }
        }
    }
}
