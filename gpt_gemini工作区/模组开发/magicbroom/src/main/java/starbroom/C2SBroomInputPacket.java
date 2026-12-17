package starbroom;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public record C2SBroomInputPacket(int vehicle,byte forward,byte side,byte lift) {
    void encode(FriendlyByteBuf b){b.writeVarInt(vehicle).writeByte(forward).writeByte(side).writeByte(lift);}
    static C2SBroomInputPacket decode(FriendlyByteBuf b){
        return new C2SBroomInputPacket(b.readVarInt(),b.readByte(),b.readByte(),b.readByte());
    }
    void handle(ServerPlayer p){
        if(p==null||!(p.getVehicle() instanceof MagicBroomEntity b)||b.getId()!=vehicle
            ||b.getControllingPassenger()!=p||!p.getUUID().equals(b.owner)
            ||Math.abs(forward)>1||Math.abs(side)>1||Math.abs(lift)>1)return;
        b.acceptInput(forward,side,lift);
    }
}