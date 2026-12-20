package sky;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.Optional;
class Net {
 static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation("skyportal","effects"),()->"1","1"::equals,"1"::equals);
 record Flash(BlockPos pos,boolean violet){}
 static void init(){
  CHANNEL.registerMessage(0,Flash.class,(m,b)->{b.writeBlockPos(m.pos);b.writeBoolean(m.violet);},
   b->new Flash(b.readBlockPos(),b.readBoolean()),(m,c)->{
    c.get().enqueueWork(()->Effects.flash(m));c.get().setPacketHandled(true);
   },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
 }
 static void burst(ServerLevel w,Node n,ServerPlayer p,boolean arrive){
  BlockPos q=n.getBlockPos();
  for(ServerPlayer a:w.players())if((arrive&&a==p)||q.distToCenterSqr(a.position())<96*96)
   CHANNEL.send(PacketDistributor.PLAYER.with(()->a),new Flash(q,n.violet));
  w.playSound(null,q,SoundEvents.ENDERMAN_TELEPORT,SoundSource.PLAYERS,.65f,1.35f);
  w.playSound(null,q,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1.8f,1.15f);
 }
}
