package pvp.eastaff;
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
import pvp.eastaff.client.Client;

public final class Net {
    private static final String V="2";
    public static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(new ResourceLocation(Ea.ID,"spells"),()->V,V::equals,V::equals);
    public record Motion(int caster,int slot,long start){}
    public record Press(int slot){}
    /** Local-only server time, for HUD correction even after switching items. */
    public record Hud(int z,int x,int c,int za,int xa,int ca){}
    public record Rift(int caster,Vec3 pos,Vec3 direction,float half,long start){}
    public record Bind(int entity,Vec3 at){}
    public record Chains(long start,List<Bind> list){}
    public record Crown(long id,long start,Vec3 pos,long seed,int count,int waves,int period,int warning,int height,int radius,int limit,float blade){}
    public record Pillar(int i,double y){}
    public record Wave(long id,int n,boolean impact,List<Pillar> cols){}
    public record End(long id){}
    static Vec3 vec(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    static void vec(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    static int capped(FriendlyByteBuf b,int cap){int n=b.readVarInt();if(n<0||n>cap)throw new IllegalArgumentException("invalid packet size");return n;}
    private static int next;
    private static <T> void client(Class<T> type,BiConsumer<T,FriendlyByteBuf> write,Function<FriendlyByteBuf,T> read){
        BUS.registerMessage(next++,type,write,read,(p,s)->{var ctx=s.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->Client.receive(p)));ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static void init(){
        BUS.registerMessage(next++,Press.class,(p,b)->b.writeByte(p.slot),b->new Press(b.readUnsignedByte()),(p,s)->{
            var ctx=s.get();var sender=ctx.getSender();if(sender!=null&&p.slot>=1&&p.slot<=3)ctx.enqueueWork(()->Magic.cast(sender,p.slot));
            ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_SERVER));
        client(Hud.class,(p,b)->{for(int i:new int[]{p.z,p.x,p.c,p.za,p.xa,p.ca})b.writeVarInt(i);},b->new Hud(capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000)));
        client(Rift.class,(p,b)->{b.writeVarInt(p.caster);vec(b,p.pos);vec(b,p.direction);b.writeFloat(p.half);b.writeLong(p.start);},b->new Rift(b.readVarInt(),vec(b),vec(b),b.readFloat(),b.readLong()));
        client(Chains.class,(p,b)->{b.writeLong(p.start);b.writeVarInt(p.list.size());for(var v:p.list){b.writeVarInt(v.entity);vec(b,v.at);}},
            b->{long t=b.readLong();int n=capped(b,64);var arr=new ArrayList<Bind>(n);for(int i=0;i<n;i++)arr.add(new Bind(b.readVarInt(),vec(b)));return new Chains(t,arr);});
        client(Crown.class,(p,b)->{b.writeLong(p.id);b.writeLong(p.start);vec(b,p.pos);b.writeLong(p.seed);for(int i:new int[]{p.count,p.waves,p.period,p.warning,p.height,p.radius})b.writeVarInt(i);b.writeInt(p.limit);b.writeFloat(p.blade);},
            b->new Crown(b.readLong(),b.readLong(),vec(b),b.readLong(),capped(b,4096),capped(b,100),capped(b,40),capped(b,20),capped(b,240),capped(b,48),b.readInt(),b.readFloat()));
        client(Wave.class,(p,b)->{b.writeLong(p.id);b.writeByte(p.n);b.writeBoolean(p.impact);b.writeVarInt(p.cols.size());for(var v:p.cols){b.writeVarInt(v.i);b.writeDouble(v.y);}},
            b->{long id=b.readLong();int k=b.readUnsignedByte();boolean impact=b.readBoolean();int n=capped(b,4096);var arr=new ArrayList<Pillar>(n);for(int i=0;i<n;i++)arr.add(new Pillar(capped(b,4095),b.readDouble()));return new Wave(id,k,impact,arr);});
        client(Motion.class,(p,b)->{b.writeVarInt(p.caster);b.writeByte(p.slot);b.writeLong(p.start);},
            b->new Motion(b.readVarInt(),b.readUnsignedByte(),b.readLong()));
        client(End.class,(p,b)->b.writeLong(p.id),b->new End(b.readLong()));
    }
    static void to(ServerPlayer p,Object msg){if(p.connection!=null)BUS.send(PacketDistributor.PLAYER.with(()->p),msg);}
    static void near(ServerLevel w,Vec3 at,Object msg){
        BUS.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(at.x,at.y,at.z,192,w.dimension())),msg);
    }
    private Net(){}
}
