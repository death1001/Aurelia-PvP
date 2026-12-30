package pvp.lumenstaff;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/** Clientbound only; coordinates are server-derived. Life includes a small interpolation margin. */
public record FxPacket(int kind,int id,List<Vec3> points,int life,int owner,long born) {
    public FxPacket { points=List.copyOf(points); if(kind<1||kind>12||kind==11||points.size()>16||life<0||life>200) throw new IllegalArgumentException("Invalid light effect"); }
    static void encode(FxPacket v,FriendlyByteBuf b){
        b.writeVarInt(v.owner);b.writeVarLong(v.born);b.writeByte(v.kind); b.writeVarInt(v.id); b.writeVarInt(v.life); b.writeByte(v.points.size());
        for(Vec3 p:v.points){b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);}
    }
    static FxPacket decode(FriendlyByteBuf b){
        int owner=b.readVarInt();long born=b.readVarLong();
        int k=b.readUnsignedByte(),id=b.readVarInt(),life=b.readVarInt(),size=b.readUnsignedByte();
        if(size>16)throw new IllegalArgumentException("Too many light effect points");
        var points=new ArrayList<Vec3>(size);
        for(int i=0;i<size;i++) points.add(new Vec3(b.readDouble(),b.readDouble(),b.readDouble()));
        return new FxPacket(k,id,points,life,owner,born);
    }
}
