package pvp.eclipseking;

import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

final class Bridges {
    static boolean match() {
        return ModList.get().isLoaded("pvpbattle") && pvp.pvpbattle.BattleManager.isRunning();
    }
    static void cancelSkills(ServerPlayer p) {
        if (ModList.get().isLoaded("classskills"))
            pvp.classskills.core.ClassSkillRegistry.get().clearPlayerStates(p);
    }
    static boolean curios() { return ModList.get().isLoaded("curios"); }
    static class Accessories {
        private static ICuriosItemHandler handler(ServerPlayer p) {
            return CuriosApi.getCuriosInventory(p).resolve().orElseThrow();
        }
        static Tag save(ServerPlayer p) {
            return CuriosApi.getCuriosInventory(p).resolve().map(h -> h.writeTag().copy()).orElse(null);
        }
        static void clear(ServerPlayer p) {
            for (var slot : handler(p).getCurios().values()) {
                for (var h : java.util.List.of(slot.getStacks(),slot.getCosmeticStacks()))
                    for (int i=0; i<h.getSlots(); ++i)
                        if (!h.getStackInSlot(i).isEmpty()) h.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        static void restore(ServerPlayer p, Tag data) { handler(p).readTag(data.copy()); }
    }
}
