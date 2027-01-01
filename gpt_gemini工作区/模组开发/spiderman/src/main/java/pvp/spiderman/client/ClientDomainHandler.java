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
    private static long senseUntil;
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
        senseUntil=0;
    }

    public static void onSync(int id,float radius,int ticks) {
        var level=Minecraft.getInstance().level;
        if(id<0) domes.clear();
        else if(ticks<=0) domes.remove(id);
        else if(level!=null) domes.put(id,new Dome(radius,level.getGameTime()+ticks));
    }

    static boolean active(int id) { return domes.containsKey(id); }

    @SubscribeEvent
    public static void renderFeedback(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null || mc.options.hideGui || mc.player.isSpectator()) return;
        long now=mc.level.getGameTime();
        var g=event.getGuiGraphics();
        int x=g.guiWidth()/2, y=g.guiHeight()/2;
        long left=senseUntil-now;
        if(left>0 && left<=12) {
            // Two tiny, non-directional spider-sense ripples; leave reticle, aim and horizon clear.
            int alpha=(int)min(230,45+left*17), col=(alpha<<24)|0xe5ffff;
            for(int sign:new int[]{-1,1}) for(int layer=0;layer<2;layer++) {
                for(int k=0;k<6;k++) {
                    int dx=sign*(12+layer*4+k), dy=-13+(int)(k*k*.19)-layer*2;
                    g.fill(x+dx,y+dy,x+dx+2,y+dy+2,col);
                }
            }
        }
        Dome dome=domes.get(mc.player.getId());
        if(dome!=null && dome.end>now) {
            int seconds=(int)((dome.end-now+19)/20);
            var label=net.minecraft.network.chat.Component.translatable("hud.spiderman.domain_timer",seconds);
            int w=mc.font.width(label);
            // Below the upper HUD, left aligned, never hides the crosshair or six-slot action panel.
            g.fill(6,40,15+w,54,0x991f1516);
            g.fill(6,40,8,54,seconds<=3?0xfffc6240:0xffffac48);
            g.drawString(mc.font,label,11,43,seconds<=3?0xffff9977:0xffffd797,true);
        }
    }

    public static void play(FxPacket fx) {
        var level=Minecraft.getInstance().level;
        if(level==null) return;
        Entity e=level.getEntity(fx.id());
        if(e==null) return;
        if(fx.kind()==SENSE) {
            if(e!=Minecraft.getInstance().player || e.isSpectator()) return;
            senseUntil=level.getGameTime()+12;
            level.playLocalSound(e.getX(),e.getEyeY(),e.getZ(),net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                    net.minecraft.sounds.SoundSource.PLAYERS,.42f,1.9f,false);
            return;
        }
        if(fx.kind()==MARK || fx.kind()==PULL || fx.kind()==DASH)
            bursts.removeIf(b -> b.actor==e && b.fx.kind()==MARK);
        if(fx.kind()==JUMP && e==Minecraft.getInstance().player) AbilityHud.jump(level.getGameTime());
        int life=switch(fx.kind()) {
            case WEAVE, RELEASE -> 28;
            case SLOW -> 60;
            case MARK -> max(1,min(200,fx.data()));
            case DASH, PULL -> 12;
            case CLIMB -> 8;
            default -> 12;
        };
        if(bursts.size()>=96) bursts.remove(0);
        if (fx.kind()!=LAND && fx.kind()!=JUMP)
            level.playLocalSound(e.getX(),e.getY(),e.getZ(),switch(fx.kind()) {
                case DASH,PULL -> net.minecraft.sounds.SoundEvents.FISHING_BOBBER_RETRIEVE;
                case WALL_KICK -> net.minecraft.sounds.SoundEvents.WOOL_HIT;
                case CLIMB -> net.minecraft.sounds.SoundEvents.SPIDER_STEP;
                case SLOW, MARK -> net.minecraft.sounds.SoundEvents.SLIME_BLOCK_PLACE;
                default -> net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME;
            },net.minecraft.sounds.SoundSource.PLAYERS,fx.kind()==CLIMB?.23f:.52f,fx.kind()==RELEASE?.65f:1.35f,false);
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
                    dome(s,e.getPosition(pt).subtract(eye).add(0,.055,0),d.radius,d.end-now,
                        mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL);
            });
            bursts.removeIf(b->b.actor.isRemoved() || now-b.start>=b.duration);
            for(Burst b:bursts) if(b.actor.position().distanceToSqr(eye)<64*64)
                animate(s,b,eye,pt,max(0,now-b.start));
            buffers.endBatch(type);
        } finally { poses.popPose(); }
    }

    static void dome(Silk s,Vec3 c,double r,double left) {
        dome(s,c,r,left,false);
    }

    static void dome(Silk s,Vec3 c,double r,double left,boolean reduced) {
        if(!(r>0) || left<=0) return;
        double age=max(0,pvp.spiderman.domain.DomainManager.DURATION_TICKS-left);
        double open=min(1,age/10.), loom=min(1,max(0,(age-5)/15.));
        double fade=min(1,left/12.);
        boolean lite=reduced || c.lengthSqr()>42*42;
        // The red outer seam ALWAYS marks the server radius; the moving weave is decorative.
        int seam=left<60?(int)(170+54*cos(left*.55)):195;
        s.ring(c,r,lite?32:64,.052,RED,(int)(seam*fade));
        if(open<1) s.ring(c,r*max(.01,open),32,.05,WHITE,190);
        int sectors=lite?8:12, ribs=lite?4:8;
        for(int i=0;i<sectors;i++) {
            double a=TAU*i/sectors, step=TAU/sectors;
            Vec3 foot=c.add(radial(a,r,.035));
            // Separately legible red threshold, scalloped gold stitching, and one hanging chili-like pennant.
            Vec3 mid=c.add(radial(a+step*.5,r*.96,.19));
            s.line(foot,mid,.026,GOLD,(int)(190*fade));
            s.line(mid,c.add(radial(a+step,r,.035)),.026,GOLD,(int)(190*fade));
            if(i%2==0){
                Vec3 top=foot.add(0,1.7*loom,0), bend=c.add(radial(a+.029,r,1.02*loom));
                Vec3 tip=c.add(radial(a-.018,r,.58*loom));
                s.line(top,bend,.070,RED,(int)(200*fade));
                s.line(bend,tip,.041,GOLD,(int)(215*fade));
                s.line(top,top.add(radial(a+.7,.28,.17)),.032,0x95d282,(int)(190*fade));
            }
            Vec3 prev=foot;
            for(int k=1;k<=ribs;k++) {
                double phi=.5*PI*(k/(double)ribs)*loom;
                double rad=r*cos(phi), h=r*sin(phi);
                Vec3 end=c.add(radial(a,rad,h));
                boolean pulse=!lite && k==(int)(age*.24)%ribs+1;
                s.line(prev,end,pulse?.038:.024,pulse?WHITE:i%2==0?GOLD:RED,(int)((pulse?190:114)*fade));
                // Sparse open web; no translucent sphere/screen wash.
                if(k%2==0 && k<ribs){
                    Vec3 knot=c.add(radial(a+.5*step,rad*.965,h-.25*loom));
                    s.line(end,knot,.018,GOLD,(int)(97*fade));
                    s.line(knot,c.add(radial(a+step,rad,h)),.018,GOLD,(int)(97*fade));
                }
                prev=end;
            }
        }
    }

    private static void animate(Silk s,Burst b,Vec3 eye,float pt,double t) {
        Vec3 p=b.actor.getPosition(pt).subtract(eye).add(0,.06,0);
        double f=t/b.duration;
        int fade=(int)(210*(1-f));
        int data=b.fx.data();
        switch(b.fx.kind()) {
            case MARK -> {
                double h=b.actor.getBbHeight(), size=min(1,(t+1)/4)*min(1,(b.duration-t)/5);
                Vec3 chest=p.add(0,h*.54,0);
                if(t<9 && chest.lengthSqr()>1.5) s.bloom(chest,.32+t*.07,t*.035,ICE,(int)(220*(1-t/10)));
                // Four stationary silk clasps and crossed figure-eight ties follow only the marked target.
                for(int i=0;i<4;i++){
                    double a=i*PI/2;
                    double rad=(b.actor.getBbWidth()*.6+.09)*size;
                    Vec3 hi=p.add(radial(a,rad,h*.76)), lo=p.add(radial(a+.6,rad,h*.21));
                    s.line(hi,lo,.026,ICE,(int)(200*size));
                    s.line(lo,p.add(radial(a+PI/2,rad,h*.76)),.019,WHITE,(int)(175*size));
                }
                if(chest.lengthSqr()>1.6) {
                    Vec3 glyph=p.add(0,h+.19,0);
                    s.badge(glyph,.135*size,ICE,(int)((172+37*cos(t*.18))*size));
                }
            }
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
            case DASH, PULL -> {
                boolean dash=b.fx.kind()==DASH;
                Entity caster=b.actor.level().getEntity(data);
                if(caster==null) return;
                Vec3 hand=Silk.hand(caster,pt).subtract(eye);
                Vec3 chest=p.add(0,b.actor.getBbHeight()*.5,0);
                if(!dash && f>.8) chest=chest.lerp(hand,(f-.8)*5);
                if(dash) s.cable(chest,hand,t,.16*pow(1-f,4),true);
                else s.cable(hand,chest,t,.5*pow(1-f,5),true);
                if(chest.lengthSqr()>1.2) {
                    s.bloom(chest,.52*(1-.6*f),.2,RED,fade);
                    Vec3 from=dash?hand:chest, to=dash?chest:hand;
                    Vec3 knot=from.lerp(to,min(1,t/9));
                    s.tug(knot,to.subtract(from),dash?ICE:GOLD,fade);
                }
                for(int i=0;i<8;i++) {
                    Vec3 tip=chest.add(radial(i*PI/4,.4,(i%3-1)*.35));
                    s.line(chest,tip,.022,WHITE,fade);
                    s.line(tip,tip.add(chest.subtract(hand).normalize().scale(1.3)),.014,RED,fade);
                }
            }
            case CLIMB, WALL_KICK -> {
                Vec3 origin=b.origin.subtract(eye).add(0,.2,0);
                boolean kicked=b.fx.kind()==WALL_KICK;
                if(origin.lengthSqr()<.48) break;
                s.badge(origin,(kicked?.3:.13)*(1+f),kicked?WHITE:ICE,fade);
                if(kicked) for(int i=-1;i<=1;i++) {
                    Vec3 q=p.add(i*.1,.12,0);
                    s.line(q,q.lerp(origin,.62),.025,i==0?RED:ICE,fade);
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
