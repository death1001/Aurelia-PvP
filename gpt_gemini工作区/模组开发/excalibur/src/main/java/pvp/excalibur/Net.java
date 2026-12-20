package pvp.excalibur;
import java.util.*;
import java.util.function.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.excalibur.client.Client;

public final class Net {
    private static final String V="6";
    public static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(new ResourceLocation(Saber.ID,"spells"),()->V,V::equals,V::equals);
    public record Press(int slot){}
    public record Release(int slot){}
    /** Local-only server time, for HUD correction even after switching items. */
    public record Hud(int z,int x,int c,int za,int xa,int ca){}
    public record Shake(int ticks){}
    public record Motion(int entityId,float yaw,float pitch,int charge,int phase){}
    static int capped(FriendlyByteBuf b,int cap){int n=b.readVarInt();if(n<0||n>cap)throw new IllegalArgumentException("invalid packet size");return n;}
    private static int next;
    private static <T> void client(Class<T> type,BiConsumer<T,FriendlyByteBuf> write,Function<FriendlyByteBuf,T> read){
        BUS.registerMessage(next++,type,write,read,(p,s)->{var ctx=s.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->Client.receive(p)));ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static void init(){
        BUS.registerMessage(next++,Press.class,(p,b)->b.writeByte(p.slot),b->new Press(b.readUnsignedByte()),(p,s)->{
            var ctx=s.get();var sender=ctx.getSender();if(sender!=null&&p.slot>=1&&p.slot<=3)ctx.enqueueWork(()->Magic.cast(sender,p.slot));
            ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(next++,Release.class,(p,b)->b.writeByte(p.slot),b->new Release(b.readUnsignedByte()),(p,s)->{
            var ctx=s.get();var sender=ctx.getSender();if(sender!=null&&p.slot==3)ctx.enqueueWork(()->Magic.releaseInput(sender));
            ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_SERVER));
        client(Hud.class,(p,b)->{for(int i:new int[]{p.z,p.x,p.c,p.za,p.xa,p.ca})b.writeVarInt(i);},b->new Hud(capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000)));
        client(Motion.class,(m,b)->{
            b.writeVarInt(m.entityId());b.writeFloat(m.yaw());b.writeFloat(m.pitch());b.writeByte(m.charge());b.writeByte(m.phase());
        },b->new Motion(b.readVarInt(),b.readFloat(),b.readFloat(),b.readUnsignedByte(),b.readUnsignedByte()));
        effects();
        client(Shake.class,(p,b)->b.writeByte(p.ticks()),b->new Shake(b.readUnsignedByte()));
    }
    static void to(ServerPlayer p,Object msg){if(p.connection!=null)BUS.send(PacketDistributor.PLAYER.with(()->p),msg);}
    public static void tracking(ServerPlayer p,Object msg){
        if(p.connection!=null)BUS.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),msg);
    }
    static void near(ServerLevel w,Vec3 at,Object msg){
        BUS.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(at.x,at.y,at.z,192,w.dimension())),msg);
    }
    public interface Fx { int casterId(); }
    public record FxWind(int casterId,Vec3 origin,float yaw,float angle,float[] radii) implements Fx {}
    public record FxGuard(int casterId,int windowTicks) implements Fx {}
    public record FxRiposte(int casterId,long eventId,Vec3 pos,float yaw,boolean countered) implements Fx {}
    public record FxHit(int casterId,Vec3 pos,int kind) implements Fx {}
    public record FxLightCharge(int casterId,long waveId,Vec3 origin,Vec3 aim,int baseRange,float baseRadius,int baseDuration,int maxChargeTicks) implements Fx {}
    public record Ground(Vec3 pos,Vec3 normal){}
    public record FxLightRelease(int casterId,long waveId,Vec3 origin,Vec3 aim,int range,float length,float radius,float speed,int duration,int stage,List<Ground> ground) implements Fx {}
    public record FxLightCancel(int casterId,long waveId) implements Fx {}

    private static float number(FriendlyByteBuf b,float min,float max){
        float f=b.readFloat();
        if(!Float.isFinite(f)||f<min||f>max) throw new IllegalArgumentException("FX scalar");
        return f;
    }
    private static long serial(FriendlyByteBuf b){
        long id=b.readVarLong();
        if(id<=0) throw new IllegalArgumentException("FX serial");
        return id;
    }
    private static Vec3 point(FriendlyByteBuf b){
        Vec3 v=new Vec3(b.readDouble(),b.readDouble(),b.readDouble());
        if(!(Math.abs(v.x)<=30000000 && Math.abs(v.z)<=30000000 && Math.abs(v.y)<=30000000))
            throw new IllegalArgumentException("FX position");
        return v;
    }
    private static Vec3 unit(FriendlyByteBuf b){
        var v=point(b);
        if(Math.abs(v.lengthSqr()-1)>.00001) throw new IllegalArgumentException("FX direction");
        return v.normalize();
    }
    private static void put(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z);}
    private static int range(FriendlyByteBuf b){
        int r=capped(b,256);
        if(r<6)throw new IllegalArgumentException("FX range");
        return r;
    }
    private static int caster(FriendlyByteBuf b){return capped(b,Integer.MAX_VALUE);}
    private static void effects(){
        client(FxWind.class,(p,b)->{
            b.writeVarInt(p.casterId);put(b,p.origin);b.writeFloat(p.yaw).writeFloat(p.angle);
            for(float r:p.radii)b.writeFloat(r);
        },b->{
            int c=caster(b);var o=point(b);float y=number(b,-180,180),a=number(b,5,180);
            float[] r=new float[25];
            for(int i=0;i<r.length;i++)r[i]=number(b,0,15);
            return new FxWind(c,o,y,a,r);
        });
        client(FxGuard.class,(p,b)->b.writeVarInt(p.casterId).writeByte(p.windowTicks),
            b->{int c=caster(b),t=b.readUnsignedByte();if(t<1||t>60)throw new IllegalArgumentException("guard duration");return new FxGuard(c,t);});
        client(FxRiposte.class,(p,b)->{
            b.writeVarInt(p.casterId).writeVarLong(p.eventId);put(b,p.pos);b.writeFloat(p.yaw).writeBoolean(p.countered);
        },b->new FxRiposte(caster(b),serial(b),point(b),number(b,-180,180),b.readBoolean()));
        client(FxHit.class,(p,b)->{b.writeVarInt(p.casterId);put(b,p.pos);b.writeByte(p.kind);},
            b->{int c=caster(b);var pos=point(b);int k=b.readUnsignedByte();if(k<1||k>2)throw new IllegalArgumentException("hit kind");return new FxHit(c,pos,k);});
        client(FxLightCharge.class,(p,b)->{
            b.writeVarInt(p.casterId).writeVarLong(p.waveId);put(b,p.origin);put(b,p.aim);
            b.writeVarInt(p.baseRange).writeFloat(p.baseRadius);b.writeVarInt(p.baseDuration).writeByte(p.maxChargeTicks);
        },b->{
            int c=caster(b);long id=serial(b);var o=point(b);var a=unit(b);int r=range(b);
            float rad=number(b,1,40);int dur=capped(b,400);int t=b.readUnsignedByte();
            if(dur<1||t<1||t>120)throw new IllegalArgumentException("charge params");
            return new FxLightCharge(c,id,o,a,r,rad,dur,t);
        });
        client(FxLightRelease.class,(p,b)->{
            b.writeVarInt(p.casterId).writeVarLong(p.waveId);put(b,p.origin);put(b,p.aim);
            b.writeVarInt(p.range).writeFloat(p.length).writeFloat(p.radius).writeFloat(p.speed);b.writeVarInt(p.duration).writeByte(p.stage);
            b.writeVarInt(p.ground.size());
            for(var g:p.ground){put(b,g.pos);put(b,g.normal);}
        },b->{
            int c=caster(b);long id=serial(b);var o=point(b);var a=unit(b);int r=range(b);
            float len=number(b,0,r),rad=number(b,1,48),speed=number(b,8,8);
            int dur=capped(b,800),st=b.readUnsignedByte();
            if(dur<1||st>3)throw new IllegalArgumentException("beam params");
            var hits=new ArrayList<Ground>();
            double r2Max=rad*rad+.001;
            for(int i=capped(b,3);i>0;i--){
                var v=point(b);var n=unit(b);var d=v.subtract(o);double z=d.dot(a);
                if(n.y<.999||z<-.001||z>len+.001||d.lengthSqr()-z*z>r2Max)throw new IllegalArgumentException("ground contact");
                hits.add(new Ground(v,n));
            }
            return new FxLightRelease(c,id,o,a,r,len,rad,speed,dur,st,hits);
        });
        client(FxLightCancel.class,(p,b)->b.writeVarInt(p.casterId).writeVarLong(p.waveId),
            b->new FxLightCancel(caster(b),serial(b)));
    }
    private Net(){}
}
