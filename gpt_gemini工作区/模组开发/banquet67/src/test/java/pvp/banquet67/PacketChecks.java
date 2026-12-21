package pvp.banquet67;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import pvp.banquet67.network.*;
import java.util.UUID;

public final class PacketChecks {
    public static void main(String[] args) {
        var a = new PlayerStatePacket(true, true, 0.2F);
        var b = new PlayerStatePacket(true, false, 0.9F);
        var expected = new PlayerStatePacket(true, true, 0.9F);
        if (!expected.equals(a.merge(b)) || !expected.equals(b.merge(a))
                || !b.equals(PlayerStatePacket.OUTSIDE.merge(b))) throw new AssertionError("overlap");
        var id = UUID.randomUUID();
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (var msg : new DomainSyncPacket[]{
                    DomainSyncPacket.sync(id, 1, 64, -2, 18, 560, 0.7F, a, new ServiceStatus(1,true,4,2,3,2,1,-4.5f,2.5f)),
                    DomainSyncPacket.remove(id), DomainSyncPacket.clearAll()}) {
                msg.encode(buf);
                if (!msg.equals(DomainSyncPacket.decode(buf)) || buf.isReadable()) throw new AssertionError(msg);
            }
            var cue = new DomainCuePacket(id, DomainCuePacket.KIND_FINISHER, 1, 64, -2);
            cue.encode(buf);
            if (!cue.equals(DomainCuePacket.decode(buf)) || buf.isReadable()) throw new AssertionError(cue);
        } finally {
            buf.release();
        }
        System.out.println("Banquet67 packet round trips and overlap checks PASSED");
    }
}
