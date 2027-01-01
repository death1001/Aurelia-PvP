package pvp.ironman.ability;
import net.minecraft.server.level.ServerPlayer;
/** Independent optional adapters; a changed optional mod never permanently disables every pilot. */
final class MotionInterlock {
    private static java.lang.reflect.Method lookup(String mod, String type, String name) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded(mod)) return null;
        try { return Class.forName(type).getMethod(name, ServerPlayer.class); }
        catch (ReflectiveOperationException | LinkageError e) {
            com.mojang.logging.LogUtils.getLogger().warn("Optional movement hook unavailable: {}.{}", type, name);
            return null;
        }
    }
    private static Boolean invoke(java.lang.reflect.Method method, ServerPlayer p) {
        if (method == null) return null;
        try { return (Boolean)method.invoke(null, p); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError e) { return null; }
    }

    private static final java.lang.reflect.Method JUMP=lookup("qinggong","pvp.Qinggong","canUseEnhancedJump");
    private static final java.lang.reflect.Method ODM=lookup("arcanegrapple","arcane.Grapples","isSwinging");
    private static final java.lang.reflect.Method LEGACY=lookup("arcanegrapple","arcane.legacy.Grapples","active");
    static boolean blocked(ServerPlayer p){
        return Boolean.FALSE.equals(invoke(JUMP,p)) || Boolean.TRUE.equals(invoke(ODM,p)) || Boolean.TRUE.equals(invoke(LEGACY,p));
    }
}
