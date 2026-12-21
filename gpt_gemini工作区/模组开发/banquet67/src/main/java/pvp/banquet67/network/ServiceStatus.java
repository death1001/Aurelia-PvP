package pvp.banquet67.network;

import net.minecraft.network.FriendlyByteBuf;

// Role 0 spectator, 1 guest, 2 host, 3 ally. Shell 0 waiting, 1 dropped, 2 carried, 3 unavailable.
public record ServiceStatus(int role, boolean fed, int guests, int served, int clones, int hosts,
                            int shell, float dx, float dz) {
    public static final ServiceStatus EMPTY = new ServiceStatus(0,false,0,0,0,0,0,0,0);

    public void encode(FriendlyByteBuf b) {
        b.writeByte(role); b.writeBoolean(fed); b.writeVarInt(guests); b.writeVarInt(served);
        b.writeVarInt(clones); b.writeByte(hosts); b.writeByte(shell);
        if (shell == 1) { b.writeFloat(dx); b.writeFloat(dz); }
    }

    public static ServiceStatus decode(FriendlyByteBuf b) {
        int role = b.readByte();
        boolean fed = b.readBoolean();
        int guests = b.readVarInt(), served = b.readVarInt(), clones = b.readVarInt();
        int hosts = b.readByte(), shell = b.readByte();
        return new ServiceStatus(role, fed, guests, served, clones, hosts, shell,
                shell == 1 ? b.readFloat() : 0, shell == 1 ? b.readFloat() : 0);
    }
}
