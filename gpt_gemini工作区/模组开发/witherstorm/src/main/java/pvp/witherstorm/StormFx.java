package pvp.witherstorm;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.UUID;

record StormFx(UUID owner,int type,Vec3 a,Vec3 b) {
    static final int FIELD=0,PULSE=1,BEAM=2,BLAST=3,BURST=4,CLEAR=5;
    private static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath("witherstorm","fx"),()->"1","1"::equals,"1"::equals);

    static void register() {
        NET.messageBuilder(StormFx.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,buf)->{
                buf.writeUUID(m.owner).writeByte(m.type);
                put(buf,m.a);
                put(buf,m.b);
            }).decoder(buf->new StormFx(buf.readUUID(),buf.readByte(),get(buf),get(buf)))
            .consumerMainThread((m,ctx)->StormClient.receive(m)).add();
    }
    private static void put(FriendlyByteBuf buf,Vec3 v) { buf.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z); }
    private static Vec3 get(FriendlyByteBuf buf) { return new Vec3(buf.readDouble(),buf.readDouble(),buf.readDouble()); }
    static void send(ServerPlayer p,int type,Vec3 a,Vec3 b) {
        var packet=new StormFx(p.getUUID(),type,a,b);
        if (type==CLEAR) NET.send(PacketDistributor.ALL.noArg(),packet);
        else NET.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(
            a.x,a.y,a.z,96,p.level().dimension())),packet);
    }
}
