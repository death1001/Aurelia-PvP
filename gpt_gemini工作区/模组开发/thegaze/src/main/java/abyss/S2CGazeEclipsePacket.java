package abyss;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

public record S2CGazeEclipsePacket(int casterId,Vec3 centerPos,int durationTicks,boolean isHostileTarget) {
    static final int START=-1,CANCEL=0,IMPACT=-2,ABORT=-3;
    void encode(FriendlyByteBuf buf){
        buf.writeVarInt(casterId).writeDouble(centerPos.x).writeDouble(centerPos.y).writeDouble(centerPos.z).writeInt(durationTicks).writeBoolean(isHostileTarget);
    }
    static S2CGazeEclipsePacket decode(FriendlyByteBuf buf){
        return new S2CGazeEclipsePacket(buf.readVarInt(),new Vec3(buf.readDouble(),buf.readDouble(),buf.readDouble()),buf.readInt(),buf.readBoolean());
    }
}