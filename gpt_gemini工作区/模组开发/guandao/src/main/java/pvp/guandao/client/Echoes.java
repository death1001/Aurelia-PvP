package pvp.guandao.client;

import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import pvp.guandao.*;
import pvp.guandao.client.Dragon.V;
import static java.lang.Math.*;

/** Clocked presentation only. Every gameplay transition is authorized by a server packet. */
final class Echoes {
    static final Minecraft mc=Minecraft.getInstance();
    static final BooleanSupplier shader=shaderQuery();
    static BooleanSupplier shaderQuery(){
        try{
            Class<?> api=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance=api.getMethod("getInstance").invoke(null);
            var active=api.getMethod("isShaderPackInUse");
            return ()->{try{return (boolean)active.invoke(instance);}catch(ReflectiveOperationException ignored){return false;}};
        }catch(ReflectiveOperationException|LinkageError absent){return ()->false;}
    }
    static boolean stage(RenderLevelStageEvent e){
        boolean early=e.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES;
        return (early||e.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES)&&early==shader.getAsBoolean();
    }
    static long now(){return BladeEffects.clock;}
    static Vec3 world(Vec3 o,double yaw,V v){
        return o.add(v.x()*cos(yaw)+v.z()*sin(yaw),v.y(),v.z()*cos(yaw)-v.x()*sin(yaw));
    }
    static final class Scene {
        final Net.Flight msg;
        final long start;
        final Dragon dragon;
        final double[] heights=new double[24];
        final int life;
        Scene(Net.Flight m){
            msg=m;start=now()-(m.kind()==6?24:0);
            dragon=new Dragon(m.kind(),m.range(),m.empowered());
            Arrays.fill(heights,Double.POSITIVE_INFINITY);
            life=switch(m.kind()){
                case 2 -> 16;
                case 5 -> 10;
                case 4,10 -> 12;
                case 3 -> 30;
                default -> max(44,(int)dragon.end()+4);
            };
        }
        double floor(double z){
            int i=min(23,max(0,(int)z));
            if(heights[i]==Double.POSITIVE_INFINITY){
                Vec3 at=world(msg.origin(),msg.yaw(),new V(0,0,z));
                Vec3 p=ground(at);
                heights[i]=p==null?Double.NaN:p.y-msg.origin().y;
            }
            return heights[i];
        }
    }
    record Mark(int entity,Vec3 p,Vec3 tip,long tick,float yaw){}
    static final Map<Integer,Scene> scenes=new LinkedHashMap<>();
    static final Deque<Mark> prints=new ArrayDeque<>();
    static final List<Voice> voices=new ArrayList<>();
    static final Set<Integer> swinging=new HashSet<>();
    static final Map<Integer,Integer> power=new HashMap<>();
    static boolean active(int id){return scenes.containsKey(id);}
    static void clear(){
        scenes.clear();prints.clear();swinging.clear();power.clear();
        for(Voice v:voices)v.end();
        voices.clear();
    }
    static void cancel(int id){
        scenes.remove(id);prints.removeIf(x->x.entity==id);
        for(var v:voices)if(v.id==id&&v.moving)v.end();
    }
    static void depart(int id){cancel(id);swinging.remove(id);power.remove(id);}
    static Vec3 ground(Vec3 v){
        var result=mc.level.clip(new ClipContext(v.add(0,.89,0),v.add(0,-1.61,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
        return result.getType()==HitResult.Type.BLOCK?result.getLocation().add(0,.025,0):null;
    }
    static final class Voice extends AbstractTickableSoundInstance {
        final int id;
        final String key;
        final boolean moving;
        final long born=now();
        final Scene scene;
        final float gain;
        Voice(int owner,String name,Vec3 p,float strength,boolean follow){
            super(AudioBank.get(name),SoundSource.PLAYERS,RandomSource.create());
            id=owner;key=name;moving=follow;scene=scenes.get(owner);
            gain=(float)(strength*Saber.VOLUME.get());volume=gain;
            position(p);
        }
        void position(Vec3 p){
            x=p.x;y=p.y;z=p.z;
            double distance=mc.gameRenderer.getMainCamera().getPosition().distanceTo(p);
            volume=(float)(gain*(1-.45*Dragon.sat((distance-8)/27)));
        }
        void end(){stop();}
        @Override public void tick(){
            if(mc.level==null||now()-born>48){stop();return;}
            if(!moving)return;
            var entity=mc.level.getEntity(id);
            if(!(entity instanceof Player p)||!Saber.holding(p)){stop();return;}
            if(scene==null){position(p.position());return;}
            var f=scene.msg;
            double age=now()-scene.start;
            if(key.equals("grind")||key.equals("hooves")){
                if(scenes.get(id)!=scene){stop();return;}
                position(p.position());return;
            }
            if(key.equals("roar")||key.equals("fracture")){
                double t=min(age,scene.dragon.end()-.01);
                if(key.equals("fracture")){
                    double elapsed=max(0,t-24),travel=scene.dragon.travel;
                    double part=elapsed>travel&&f.empowered()?max(0,2*travel-elapsed):elapsed;
                    position(world(f.origin(),f.yaw(),new V(0,.25,min(f.range(),part*2))));
                }else position(world(f.origin(),f.yaw(),scene.dragon.path(t,false)));
            }else position(p.position().add(0,1,0));
        }
    }
    static void play(int id,String key,Vec3 p,float gain,boolean moving){
        if(mc.level==null||mc.player==null||Saber.VOLUME.get()==0||mc.player.position().distanceToSqr(p)>48*48)return;
        if(voices.size()>=36){
            if(id!=mc.player.getId())return;
            voices.remove(0).end();
        }
        for(var v:voices)if(v.id==id&&key.equals(v.key)&&now()-v.born<3)return;
        Voice v=new Voice(id,key,p,gain,moving);
        voices.add(v);mc.getSoundManager().play(v);
    }
    static void receive(Object packet){
        if(mc.level==null||mc.player==null)return;
        if(packet instanceof Net.Power p){
            Integer old=power.put(p.id(),p.stacks());
            var e=mc.level.getEntity(p.id());
            if(e==null)return;
            if(p.burst())play(p.id(),"awaken",e.position(),.84f,false);
            else if(p.stacks()>0&&(old!=null&&p.stacks()>old||p.id()==mc.player.getId()&&old==null))
                play(p.id(),p.stacks()==1?"rune":"gain",e.position(),.44f,false);
            return;
        }
        if(packet instanceof Net.Strike hit){
            play(hit.id(),hit.heavy()?"heavy":"slice",hit.center(),.8f,false);return;
        }
        if(!(packet instanceof Net.Flight f))return;
        int id=f.id(),k=f.kind();
        Vec3 p=f.origin();
        if(k==0){cancel(id);return;}
        if(k==11){
            BladeEffects.burst(new BladeEffects.Burst(id,-1,p,f.yaw(),true,now()));
            return;
        }
        if(k==1||k==2||k==3){
            cancel(id);
            if(f.empowered())play(id,"spend",p,.46f,false);
        }
        if(k!=1&&k!=8&&k!=9){
            if(!scenes.containsKey(id)&&scenes.size()>=32)cancel(scenes.keySet().iterator().next());
            scenes.put(id,new Scene(f));
        }
        switch(k){
            case 1 -> play(id,"whirl",p,.75f,true);
            case 8,9 -> {
                play(id,k==8?"circle":"reverse",p,.83f,false);
                if(k==9)play(id,"circle",p,.59f,false);
            }
            case 2 -> {
                play(id,"grind",p,.66f,true);
                if(f.empowered()){play(id,"hooves",p,.94f,true);play(id,"neigh",p,.68f,true);}
            }
            case 5 -> play(id,"launch",p,.85f,false);
            case 10 -> play(id,"return_cut",p,.83f,false);
            case 3 -> {play(id,"drums",p,.85f,true);play(id,"spirit",p,.68f,true);}
            case 6 -> {
                play(id,"roar",p,.92f,true);play(id,"sunder",p,1f,false);play(id,"fracture",p,.83f,true);
                double d=mc.player.position().distanceTo(p);
                if(d<14)BladeEffects.shake=max(BladeEffects.shake,(int)ceil(6*(1-d/14)));
            }
        }
    }
    static void tick(){
        if(mc.level==null){clear();return;}
        if(mc.isPaused())return;
        voices.removeIf(v->v.isStopped()||now()-v.born>49||now()-v.born>3&&!mc.getSoundManager().isActive(v));
        prints.removeIf(m->now()-m.tick>12);
        for(var p:mc.level.players()){
            if(!Saber.holding(p)||p.distanceToSqr(mc.player)>32*32){swinging.remove(p.getId());continue;}
            int id=p.getId();
            boolean swing=p.swinging||BladeEffects.epic&&pvp.guandao.compat.EpicRender.attacking(p);
            if(swing&&swinging.add(id)&&!active(id)&&now()-BladeEffects.state(id).sweep>18)play(id,"swing",p.position(),.6f,false);
            if(!swing)swinging.remove(id);
        }
        var it=scenes.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();
            Scene s=entry.getValue();
            var f=s.msg;
            long t=now()-s.start;
            if(t>=s.life||!(mc.level.getEntity(f.id()) instanceof Player p)||!Saber.holding(p)){
                it.remove();continue;
            }
            if(f.kind()==6&&f.empowered()&&t==24+s.dragon.travel)play(f.id(),"fracture",world(f.origin(),f.yaw(),new V(0,0,f.range())),.69f,true);
            if(f.kind()!=2||mc.player.distanceToSqr(p)>64*64)continue;
            var path=BladeEffects.state(f.id()).path;
            Vec3 tip=null;
            if(!path.isEmpty()&&now()-path.getLast().t()<1.5){
                V v=path.getLast().tip();
                Vec3 point=new Vec3(v.x(),v.y(),v.z());
                if(point.distanceToSqr(p.position())<16)tip=ground(point);
            }
            if(tip==null)tip=ground(world(p.position(),f.yaw(),new V(.29,0,-1.27)));
            if(prints.size()>=96)prints.removeFirst();
            prints.addLast(new Mark(f.id(),p.position(),tip,now(),f.yaw()));
        }
    }
    static void draw(Matrix4f view,Vec3 eye,double t,float partial){
        int rich=0,medium=0;
        for(Scene s:scenes.values()){
            var f=s.msg;
            double age=t-s.start;
            if(!(mc.level.getEntity(f.id()) instanceof Player p)||!Saber.holding(p)||p.isInvisibleTo(mc.player))continue;
            Vec3 origin=f.kind()==2?p.getPosition(partial):f.origin();
            Vec3 delta=origin.subtract(eye);
            int q=BladeEffects.quality(delta.length());
            if(q==0)continue;
            if(f.kind()==6&&p==mc.player&&mc.options.getCameraType().isFirstPerson())q=min(2,q);
            if(q==3&&rich++>=2)q=2;
            if(q==2&&medium++>=4)q=1;
            var c=BladeEffects.canvas(view,delta,f.yaw());
            switch(f.kind()){
                case 2 -> {
                    if(age<6)Ink.ring(c,0,2*PI,.3+.44*age,.23,.099,0,24,Ink.MINT,1-age/6,2);
                    for(int side:new int[]{-1,1})
                        c.line(new V(side*.36,.93,0),new V(side*.84,.71,-3.9),Dragon.UP.mul(.1),Ink.MINT,.74,2);
                }
                case 5 -> Finale.lift(c,age,q);
                case 4 -> General.echo(c,1,5,.23*(1-Dragon.sat(age/4)));
                case 10 -> Finale.cut(c,age+3,f.empowered(),q);
                case 3,6 -> {
                    Finale.charge(c,min(age,f.kind()==3?23.999:age),f.empowered(),q,f.kind()==3?58:s.life);
                    if(f.kind()==6)Finale.rift(c,age,f.range(),f.empowered(),q,s::floor);
                }
            }
        }
        Map<Integer,Vec3> previous=new HashMap<>();
        for(Mark m:prints){
            double age=t-m.tick;
            int q=BladeEffects.quality(m.p.distanceTo(eye));
            if(q==0||!(mc.level.getEntity(m.entity) instanceof Player p)||p.isInvisibleTo(mc.player))continue;
            if(q>=2&&age<6&&m.tick%2==0)General.echo(BladeEffects.canvas(view,m.p.subtract(eye),m.yaw),1,5,.23*(1-age/6));
            if(m.tip==null){previous.remove(m.entity);continue;}
            Vec3 last=previous.put(m.entity,m.tip);
            var c=BladeEffects.canvas(view,m.tip.subtract(eye),0);
            double fade=Dragon.sat(1-age/12);
            V o=new V(0,0,0);
            if(last!=null&&last.distanceToSqr(m.tip)<7){
                Vec3 v=last.subtract(m.tip);
                V end=new V(v.x,v.y,v.z),w=Ink.polar(m.yaw+PI/2,.093,0);
                c.line(o,end,w,Ink.BLACK,fade,11);
                c.line(o.add(Dragon.UP.mul(.014)),end.add(Dragon.UP.mul(.014)),w.mul(.49),Ink.GOLD,fade,2);
            }
            for(int i=0;i<q*3;i++){
                double k=Ink.seed(i+(int)m.tick);
                double u=Dragon.sat(age/8);
                V v=Ink.polar(m.yaw+2.1+k*2,1.68*u,2.7*k*u*(1-u)+.04);
                c.line(v,v.mul(1.3),Dragon.UP.mul(.032),i%2==0?Ink.GOLD:0xff7031,1-u,5);
                if(i==1)Dragon.rod(c.mesh(1-u),v,v.add(Dragon.X.mul(.1)),.055,.046,0x756453);
            }
        }
    }
}
