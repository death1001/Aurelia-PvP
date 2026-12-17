package battleblockguard;

import java.lang.reflect.Method;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

public final class BattleMode {
    private BattleMode() {}
    private record Api(Class<?> patch, Method lookup, Method mode) {}
    private static class Cache {
        static final Api API = resolve();
        static Api resolve() {
            try {
                if (!ModList.get().isLoaded("epicfight")) return null;
                String root = "yesman.epicfight.world.capabilities.";
                Class<?> patch = Class.forName(root + "entitypatch.player.PlayerPatch");
                Class<?> caps = Class.forName(root + "EpicFightCapabilities");
                Method lookup = caps.getMethod("getEntityPatch", Entity.class, Class.class);
                Method mode;
                try {
                    mode = patch.getMethod("isBattleMode");
                } catch (NoSuchMethodException renamed) {
                    mode = patch.getMethod("isEpicFightMode");
                }
                return new Api(patch, lookup, mode);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                return null;
            }
        }
    }
    public static boolean isBattleMode(Player player) {
        if (player == null) return false;
        Api api = Cache.API;
        if (api == null) return false;
        try {
            Object patch = api.lookup.invoke(null, player, api.patch);
            return patch != null && Boolean.TRUE.equals(api.mode.invoke(patch));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }
}
