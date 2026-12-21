package pvp.guandao;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.guandao.client.Client;

public final class Net {
    private static final String V="4";
    public static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(new ResourceLocation(Saber.ID,"spells"),()->V,V::equals,V::equals);
    public record Flight(int id,int kind,Vec3 origin,float yaw,float range,boolean empowered){}
    static void flight(ServerPlayer p,int kind,Magic.State state,Vec3 origin,double range){
        if(p.connection==null)return;
        float yaw=(float)Math.atan2(state.dir.x,state.dir.z);
        var msg=new Flight(p.getId(),kind,origin,yaw,(float)range,state.empowered);
        BUS.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),msg);
    }
    public record Power(int id,int stacks,boolean burst){}
    public record Strike(int id,Vec3 center,float yaw,boolean heavy){}
    static void nearby(ServerPlayer p,Object msg){
        if(p.connection!=null)BUS.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),msg);
    }
    public record Press(int slot){}
    public record Hud(int z,int x,int c,int stacks,int follow,int charge){}
    static int capped(FriendlyByteBuf b,int cap){int n=b.readVarInt();if(n<0||n>cap)throw new IllegalArgumentException("invalid packet size");return n;}
    private static int next;
    private static <T> void client(Class<T> type,BiConsumer<T,FriendlyByteBuf> write,Function<FriendlyByteBuf,T> read){
        BUS.registerMessage(next++,type,write,read,(p,s)->{var ctx=s.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->Client.receive(p)));ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static void init(){
        BUS.registerMessage(next++,Press.class,(p,b)->b.writeByte(p.slot),b->new Press(b.readUnsignedByte()),(p,s)->{
            var ctx=s.get();var sender=ctx.getSender();if(sender!=null&&p.slot>=1&&p.slot<=3)ctx.enqueueWork(()->Magic.cast(sender,p.slot));
            ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_SERVER));
        client(Power.class,(m,b)->b.writeVarInt(m.id).writeByte(m.stacks).writeBoolean(m.burst),
            b->new Power(b.readVarInt(),b.readUnsignedByte(),b.readBoolean()));
        client(Strike.class,(m,b)->b.writeVarInt(m.id).writeDouble(m.center.x).writeDouble(m.center.y)
            .writeDouble(m.center.z).writeFloat(m.yaw).writeBoolean(m.heavy),
            b->new Strike(b.readVarInt(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readFloat(),b.readBoolean()));
        client(Flight.class,(m,b)->{
            b.writeVarInt(m.id).writeByte(m.kind).writeDouble(m.origin.x).writeDouble(m.origin.y).writeDouble(m.origin.z)
             .writeFloat(m.yaw).writeFloat(m.range).writeBoolean(m.empowered);
        },b->new Flight(b.readVarInt(),b.readUnsignedByte(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),
            b.readFloat(),b.readFloat(),b.readBoolean()));
        client(Hud.class,(p,b)->{for(int i:new int[]{p.z,p.x,p.c,p.stacks,p.follow,p.charge})b.writeVarInt(i);},b->new Hud(capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000)));
    }
    static void to(ServerPlayer p,Object msg){if(p.connection!=null)BUS.send(PacketDistributor.PLAYER.with(()->p),msg);}
}

