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
 static final SimpleChannel CH=NetworkRegistry.newSimpleChannel(new ResourceLocation(Dodge.ID,"v2"),()->"2","2"::equals,"2"::equals);
 record Intent(int f,int l,long sequence){}
 record State(boolean enabled){}
 record Trail(int id,double x,double y,double z,float yaw,int pose){}
 record Impulse(double dx,double dz,double dist,boolean air){}
 static void init(){
 CH.registerMessage(0,Intent.class,(v,b)->{b.writeByte(v.f);b.writeByte(v.l);b.writeVarLong(v.sequence);},b->new Intent(b.readByte(),b.readByte(),b.readVarLong()),(v,c)->run(c,()->{var p=c.get().getSender();if(p!=null)Server.intent(p,v.f,v.l,v.sequence);}),Optional.of(NetworkDirection.PLAY_TO_SERVER));
 CH.registerMessage(1,State.class,(v,b)->b.writeBoolean(v.enabled),b->new State(b.readBoolean()),(v,c)->run(c,()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->Client.update(v))),Optional.of(NetworkDirection.PLAY_TO_CLIENT));
 CH.registerMessage(2,Trail.class,(v,b)->{b.writeVarInt(v.id);b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);b.writeFloat(v.yaw);b.writeByte(v.pose);},b->new Trail(b.readVarInt(),b.readDouble(),b.readDouble(),b.readDouble(),b.readFloat(),b.readByte()),(v,c)->run(c,()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->Echo.spawn(v))),Optional.of(NetworkDirection.PLAY_TO_CLIENT));
 CH.registerMessage(3,Impulse.class,(v,b)->{b.writeDouble(v.dx);b.writeDouble(v.dz);b.writeDouble(v.dist);b.writeBoolean(v.air);},b->new Impulse(b.readDouble(),b.readDouble(),b.readDouble(),b.readBoolean()),(v,c)->run(c,()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->Client.impulse(v))),Optional.of(NetworkDirection.PLAY_TO_CLIENT));}
 static void run(Supplier<NetworkEvent.Context> c,Runnable r){c.get().enqueueWork(r);c.get().setPacketHandled(true);}
 static void state(ServerPlayer p,boolean enabled){CH.send(PacketDistributor.PLAYER.with(()->p),new State(enabled));}
 static void trail(ServerPlayer p,int pose){CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),new Trail(p.getId(),p.getX(),p.getY(),p.getZ(),p.yBodyRot,pose));}
 static void impulse(ServerPlayer p,double dx,double dz,double dist,boolean air){CH.send(PacketDistributor.PLAYER.with(()->p),new Impulse(dx,dz,dist,air));}
}