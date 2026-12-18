package arcane;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

public record S2CCablePacket(int owner,int hook,State state,Vec3 point,Vec3 direction,boolean off) {
    public enum State {IDLE,EXTENDING,LATCHED,PULLING}
    void encode(FriendlyByteBuf b){
        b.writeVarInt(owner).writeVarInt(hook);
        b.writeEnum(state);
        b.writeDouble(point.x).writeDouble(point.y).writeDouble(point.z)
            .writeFloat((float)direction.x).writeFloat((float)direction.y).writeFloat((float)direction.z).writeBoolean(off);
    }
    static S2CCablePacket decode(FriendlyByteBuf b){
        return new S2CCablePacket(b.readVarInt(),b.readVarInt(),b.readEnum(State.class),
            new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),new Vec3(b.readFloat(),b.readFloat(),b.readFloat()),b.readBoolean());
    }
}