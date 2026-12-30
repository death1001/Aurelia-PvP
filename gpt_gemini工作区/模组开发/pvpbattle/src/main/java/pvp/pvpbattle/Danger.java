package pvp.pvpbattle;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.PacketDistributor;

/** Server-to-client only. Versioned by PvPBattle's login handshake. No client input or gameplay mutations. */
public final class Danger {
    private Danger(){}
    public record Cue(String dimension,UUID caster,int seq,long start,long hit,DangerSpec area,boolean friendly,String skill,int color){
        static void write(Cue m,FriendlyByteBuf b){
            b.writeUtf(m.dimension,128);b.writeUUID(m.caster);b.writeVarInt(m.seq);b.writeLong(m.start);b.writeLong(m.hit);b.writeBoolean(m.area!=null);
            if(m.area!=null){var a=m.area;b.writeEnum(a.shape());b.writeDouble(a.x());b.writeDouble(a.y());b.writeDouble(a.z());b.writeDouble(a.radius());b.writeDouble(a.yaw());b.writeDouble(a.width());b.writeBoolean(m.friendly);b.writeUtf(m.skill,48);b.writeInt(m.color);}
        }
        static Cue read(FriendlyByteBuf b){String dim=b.readUtf(128);UUID id=b.readUUID();int seq=b.readVarInt();long start=b.readLong(),hit=b.readLong();
            if(!b.readBoolean())return new Cue(dim,id,seq,start,hit,null,false,"",0);
            return new Cue(dim,id,seq,start,hit,new DangerSpec(b.readEnum(DangerSpec.Shape.class),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble()),b.readBoolean(),b.readUtf(48),b.readInt());}
        public static Cue blast(Entity e,int seq,long start,long hit,DangerSpec area){return new Cue(e.level().dimension().location().toString(),e.getUUID(),seq,start,hit,area,false,"",0xffd668);}
        static Cue skill(Entity e,int seq,long start,long hit,DangerSpec area,boolean friendly,net.minecraft.resources.ResourceLocation id){return new Cue(e.level().dimension().location().toString(),e.getUUID(),seq,start,hit,area,friendly,CombatReadability.label(id),CombatReadability.color(id));}
        public Cue off(){return new Cue(dimension,caster,seq,start,hit,null,false,"",0);}
    }
    public static void send(ServerPlayer p,Cue c){PvpBattleMod.NET.send(PacketDistributor.PLAYER.with(()->p),c);}
}
