package abyss;

import net.minecraft.network.FriendlyByteBuf;

record PressurePacket(int progress,boolean pressured,boolean verdict){
    void encode(FriendlyByteBuf b){b.writeByte(progress).writeBoolean(pressured).writeBoolean(verdict);}
    static PressurePacket decode(FriendlyByteBuf b){return new PressurePacket(b.readUnsignedByte(),b.readBoolean(),b.readBoolean());}
}
