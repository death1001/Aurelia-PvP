package pvp.spiderman.ability;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
/** Read-only compatibility bridge for ODM; never cancels the other controller. */
final class SpiderMotionGate {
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
    private static final java.lang.reflect.Method ODM=lookup("arcanegrapple","arcane.Grapples","isSwinging");
    private static final java.lang.reflect.Method LEGACY=lookup("arcanegrapple","arcane.legacy.Grapples","active");
    static boolean hasRig(ServerPlayer p){ return Boolean.TRUE.equals(invoke(ODM,p)) || Boolean.TRUE.equals(invoke(LEGACY,p)); }
    static boolean allowed(ServerPlayer p){
        if(!pvp.Qinggong.canUseEnhancedJump(p) || p.isCrouching() || p.getTags().contains("aureliadodge.disabled"))return false;
        var d=p.getPersistentData();if(d.getBoolean("aureliadodge.disabled"))return false;
        if(d.contains("AureliaAfterstepLastCastTick")){
            long age=p.server.overworld().getGameTime()-d.getLong("AureliaAfterstepLastCastTick");
            if(age>=0 && age<6)return false;
        }
        return !hasRig(p);
    }
    private SpiderMotionGate(){}
}
