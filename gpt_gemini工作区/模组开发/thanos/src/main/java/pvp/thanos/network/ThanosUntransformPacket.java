package pvp.thanos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import pvp.thanos.item.ThanosMorphStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import pvp.thanos.ability.ThanosAbilities;

import java.util.function.Supplier;

/** 使用键上升沿。显式区分进入与解除，不把迟到的数据包解释成反向操作。 */
public record ThanosUntransformPacket(InteractionHand hand, boolean exit) {
    public static void encode(ThanosUntransformPacket p, FriendlyByteBuf buf) { buf.writeEnum(p.hand()); buf.writeBoolean(p.exit()); }

    public static ThanosUntransformPacket decode(FriendlyByteBuf buf) {
        return new ThanosUntransformPacket(buf.readEnum(InteractionHand.class), buf.readBoolean());
    }

    public static void handle(ThanosUntransformPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer sp = ctx.get().getSender();
            if (sp != null && sp.isAlive() && !sp.isSpectator() && sp.containerMenu == sp.inventoryMenu) {
                if (msg.exit() && msg.hand() == InteractionHand.MAIN_HAND) ThanosAbilities.requestUntransform(sp);
                else if (!msg.exit() && !ThanosAbilities.isWeaponLocked(sp))
                    ThanosMorphStorage.activateFromMorpher(sp, sp.getItemInHand(msg.hand()));
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
