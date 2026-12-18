package pvp.lumenstaff;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import pvp.lumenstaff.client.LightRenderer;

public final class StaffNet {
    static final String VERSION="2";
    public static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(new ResourceLocation("lumenstaff","spells"),
        ()->VERSION,VERSION::equals,VERSION::equals);
    /** Intentionally carries no origin, target UUID, aim, damage or timing. */
    public record Key(int slot) {}
    public record Hold(boolean down){}
    public record Hud(int one,int two,int three,int totalOne,int totalTwo,int totalThree){
        public Hud{for(int n:new int[]{one,two,three,totalOne,totalTwo,totalThree})
            if(n<0||n>2400)throw new IllegalArgumentException("Invalid skill cooldown");}
        static void encode(Hud h,FriendlyByteBuf b){for(int n:new int[]{h.one,h.two,h.three,h.totalOne,h.totalTwo,h.totalThree})b.writeVarInt(n);}
        static Hud decode(FriendlyByteBuf b){return new Hud(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt());}
    }
    record Frame(List<FxPacket> updates) {
        Frame { updates=List.copyOf(updates);if(updates.size()>64)throw new IllegalArgumentException("Oversized light frame"); }
        static void encode(Frame f,FriendlyByteBuf b){b.writeByte(f.updates.size());for(var v:f.updates)FxPacket.encode(v,b);}
        static Frame decode(FriendlyByteBuf b){
            int n=b.readUnsignedByte();if(n>64)throw new IllegalArgumentException("Oversized light frame");
            var out=new ArrayList<FxPacket>(n);for(int i=0;i<n;i++)out.add(FxPacket.decode(b));return new Frame(out);
        }
    }
    record Outbox(ResourceKey<Level> dim,ArrayList<FxPacket> updates){}
    private static final Map<ServerPlayer,Outbox> pending=new IdentityHashMap<>();
    static void queue(ServerPlayer p,FxPacket update){
        var out=pending.compute(p,(k,previous)->previous!=null&&previous.dim.equals(p.level().dimension())?
            previous:new Outbox(p.level().dimension(),new ArrayList<>()));
        out.updates.add(update);
    }
    static void flush(MinecraftServer server){
        if(pending.isEmpty())return;
        for(var entry:pending.entrySet()){
            var p=entry.getKey();var out=entry.getValue();
            if(server.getPlayerList().getPlayer(p.getUUID())!=p||!out.dim.equals(p.level().dimension()))continue;
            for(int i=0;i<out.updates.size();i+=64){
                var part=out.updates.subList(i,Math.min(i+64,out.updates.size()));
                NET.send(PacketDistributor.PLAYER.with(()->p),new Frame(part));
            }
        }
        pending.clear();
    }
    static void reset(){pending.clear();}
    static void register(){
        NET.registerMessage(0,Key.class,(key,b)->b.writeByte(key.slot),b->new Key(b.readUnsignedByte()),(key,s)->{
            var ctx=s.get();var p=ctx.getSender();
            if(p!=null && key.slot>=1 && key.slot<=3)ctx.enqueueWork(()->Spells.cast(p,key.slot));
            ctx.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(1,Frame.class,Frame::encode,Frame::decode,(frame,s)->{
            var ctx=s.get();
            ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->frame.updates.forEach(LightRenderer::receive)));
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(2,Hold.class,(v,b)->b.writeBoolean(v.down()),b->new Hold(b.readBoolean()),(v,s)->{
            var ctx=s.get();var p=ctx.getSender();if(p!=null)ctx.enqueueWork(()->Spells.hold(p,v.down()));ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(3,Hud.class,Hud::encode,Hud::decode,(v,s)->{
            var ctx=s.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->pvp.lumenstaff.client.StaffHud.receive(v)));ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private StaffNet(){}
}
