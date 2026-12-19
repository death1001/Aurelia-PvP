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
    private static final String V="2";
    public static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(new ResourceLocation(Saber.ID,"spells"),()->V,V::equals,V::equals);
    public record Press(int slot){}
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
        client(Hud.class,(p,b)->{for(int i:new int[]{p.z,p.x,p.c,p.za,p.xa,p.ca})b.writeVarInt(i);},b->new Hud(capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000),capped(b,12000)));
        client(Motion.class,(m,b)->{
            b.writeVarInt(m.entityId());b.writeFloat(m.yaw());b.writeFloat(m.pitch());b.writeByte(m.charge());b.writeByte(m.phase());
        },b->new Motion(b.readVarInt(),b.readFloat(),b.readFloat(),b.readUnsignedByte(),b.readUnsignedByte()));
        client(Shake.class,(p,b)->b.writeByte(p.ticks()),b->new Shake(b.readUnsignedByte()));
    }
    static void to(ServerPlayer p,Object msg){if(p.connection!=null)BUS.send(PacketDistributor.PLAYER.with(()->p),msg);}
    public static void tracking(ServerPlayer p,Object msg){
        if(p.connection!=null)BUS.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),msg);
    }
    static void near(ServerLevel w,Vec3 at,Object msg){
        BUS.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(at.x,at.y,at.z,192,w.dimension())),msg);
    }
    private Net(){}
}
