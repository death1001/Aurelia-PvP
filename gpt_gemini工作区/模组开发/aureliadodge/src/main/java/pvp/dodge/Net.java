package pvp.dodge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import java.util.Optional;
import java.util.function.Supplier;
final class Net{
 static final SimpleChannel CH=NetworkRegistry.newSimpleChannel(new ResourceLocation(Dodge.ID,"v1"),()->"1","1"::equals,"1"::equals);
 record Intent(int f,int l){}
 record State(int debt,boolean enabled){}
 record Trail(int id,double x,double y,double z,float yaw,int pose){}
 static void init(){
 CH.registerMessage(0,Intent.class,(v,b)->{b.writeByte(v.f);b.writeByte(v.l);},b->new Intent(b.readByte(),b.readByte()),(v,c)->run(c,()->{var p=c.get().getSender();if(p!=null)Server.cast(p,v.f,v.l);}),Optional.of(NetworkDirection.PLAY_TO_SERVER));
 CH.registerMessage(1,State.class,(v,b)->{b.writeVarInt(v.debt);b.writeBoolean(v.enabled);},b->new State(b.readVarInt(),b.readBoolean()),(v,c)->run(c,()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->Client.update(v))),Optional.of(NetworkDirection.PLAY_TO_CLIENT));
 CH.registerMessage(2,Trail.class,(v,b)->{b.writeVarInt(v.id);b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);b.writeFloat(v.yaw);b.writeByte(v.pose);},b->new Trail(b.readVarInt(),b.readDouble(),b.readDouble(),b.readDouble(),b.readFloat(),b.readByte()),(v,c)->run(c,()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->Echo.spawn(v))),Optional.of(NetworkDirection.PLAY_TO_CLIENT));}
 static void run(Supplier<NetworkEvent.Context> c,Runnable r){c.get().enqueueWork(r);c.get().setPacketHandled(true);}
 static void state(ServerPlayer p,int d,boolean enabled){CH.send(PacketDistributor.PLAYER.with(()->p),new State(d,enabled));}
 static void trail(ServerPlayer p,int pose){CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),new Trail(p.getId(),p.getX(),p.getY(),p.getZ(),p.yBodyRot,pose));}
}