package pvp.ironman.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.ironman.network.ShowCue;
import static pvp.ironman.network.ShowCue.*;
import static pvp.ironman.client.Carnival.*;
import static java.lang.Math.*;

@Mod.EventBusSubscriber(modid="ironman",value=Dist.CLIENT)
public final class ClientDomainHandler {
    private record Stage(float radius,long end) {}
    private record Cue(ShowCue cue,long start,int duration) {}
    private static final Map<Integer,Stage> active=new HashMap<>();
    private static final List<Cue> cues=new ArrayList<>();

    public static void onSync(int id,float radius,int ticks) {
        var level=Minecraft.getInstance().level;
        if(id<0) active.clear();
        else if(ticks<=0) active.remove(id);
        else if(level!=null) active.put(id,new Stage(radius,level.getGameTime()+ticks));
    }

    public static void play(ShowCue fx) {
        var level=Minecraft.getInstance().level;
        if(level==null) return;
        if(fx.kind()==DANCE) cues.removeIf(c->c.cue.kind()==DANCE && c.cue.id()==fx.id());
        if(cues.size()>=160) cues.remove(0);
        int life=switch(fx.kind()) {
            case DANCE -> 200;
            case SHIELD -> 60;
            case DEAL -> 7;
            case MISS -> 17;
            default -> 12;
        };
        cues.add(new Cue(fx,level.getGameTime(),life));
    }

    @SubscribeEvent
    public static void unload(net.minecraftforge.event.level.LevelEvent.Unload e) {
        if(e.getLevel().isClientSide()) {
            active.clear();
            cues.clear();
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || (active.isEmpty() && cues.isEmpty())) return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if(level==null) return;
        float pt=event.getPartialTick();
        double now=level.getGameTime()+pt;
        Vec3 eye=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        Carnival art=new Carnival(buffers.getBuffer(ShowLayer.TYPE),event.getPoseStack().last().pose(),Vec3.ZERO);
        active.values().removeIf(d->d.end<=now);
        active.forEach((id,d)->{
            Entity owner=level.getEntity(id);
            if(owner!=null && owner.position().distanceToSqr(eye)<96*96)
                art.stage(owner.getPosition(pt).subtract(eye).add(0,.065,0),d.radius,600-(d.end-now),d.end-now);
        });
        cues.removeIf(c->now-c.start>=c.duration);
        for(Cue c:cues) {
            var fx=c.cue;
            Entity actor=level.getEntity(fx.id());
            boolean fixed=fx.kind()==HIT || fx.kind()==WALL;
            if(!fixed && (actor==null || !actor.isAlive())) continue;
            Vec3 p=(fixed?fx.position():actor.getPosition(pt)).subtract(eye);
            if(p.lengthSqr()>64*64) continue;
            double t=max(0,now-c.start), f=t/c.duration;
            int alpha=(int)(255*(1-f));
            boolean self=actor==mc.player && mc.options.getCameraType().isFirstPerson();
            switch(fx.kind()) {
                case DANCE -> art.dance(p.add(0,.045,0),t,(int)min(220,(200-t)*22));
                case DEAL -> {
                    Vec3 look=actor.getViewVector(pt);
                    Vec3 hand=actor.getEyePosition(pt).subtract(eye).add(look.scale(.9))
                            .add(look.cross(UP).normalize().scale(.38)).add(0,-.28,0);
                    for(int i=-1;i<=1;i++)
                        art.sprite((fx.suit()+i)&3,hand.add(look.cross(UP).scale(i*.12)),.11,.16,-i*.38,WHITE,alpha);
                }
                case MISS -> {
                    Vec3 q=p.add(0,1,0);
                    if(self) q=actor.getViewVector(pt).scale(1.9).add(0,-.43,0);
                    if(t<5) art.sprite(3,q,.37,.54,t*.18,WHITE,alpha);
                    art.confetti(q,f,1.5,22,false);
                    art.sprite(11,q.add(0,(self?0:.97)+f*.36,0),self?.41:.87,self?.41:.87,.14,WHITE,alpha);
                }
                case HIT, WALL -> {
                    art.sprite(9,p,1.18,1.18,0,LILAC,alpha);
                    for(int i:new int[]{-1,1})
                        art.sprite(8,p,.85*(.5+f),.041,i*.74,i>0?GOLD:LIME,alpha);
                    art.sprite(4+fx.suit(),p.add(0,f*.74,0),.35,.35,.18,fx.suit()<2?ROSE:LILAC,alpha);
                    art.confetti(p,f,1.27,18,false);
                }
                case SHIELD -> {
                    for(int i=0;i<6;i++)
                        art.sprite(14,p.add(polar(t*.095+i*TAU/6,.78,.78)),.15,.15,.2,WHITE,min(190,alpha*4));
                }
                case CRUMBS -> art.confetti(p.add(0,.85,0),f,.95,12,true);
            }
        }
        buffers.endBatch(ShowLayer.TYPE);
    }
}
