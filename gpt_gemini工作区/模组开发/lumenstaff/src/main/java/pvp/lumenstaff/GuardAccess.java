package pvp.lumenstaff;

import java.lang.reflect.Method;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import com.mojang.logging.LogUtils;

/** Optional bridge to the common guard, with no server reference to client-only game classes. */
public final class GuardAccess {
    private GuardAccess(){}
    private static final class Link {
        static final Method guarding=find("isGuarding",Player.class), input=find("inputHeld",Player.class), cancel=find("cancel",ServerPlayer.class);
        static Method find(String name,Class<?> type){
            try{return Class.forName("battleblockguard.GuardApi").getMethod(name,type);}
            catch(ClassNotFoundException absent){return null;}
            catch(ReflectiveOperationException|LinkageError failure){
                LogUtils.getLogger().warn("Piercer guard bridge unavailable: {}",name,failure);return null;
            }
        }
    }
    private static boolean failed;
    public static boolean guarding(Player p){
        if(p==null||Link.guarding==null)return false;
        if(failed)return true;
        try{return Boolean.TRUE.equals(Link.guarding.invoke(null,p));}
        catch(ReflectiveOperationException|RuntimeException|LinkageError failure){
            failed=true;LogUtils.getLogger().warn("Piercer guard bridge failed; beam blocked",failure);return true;
        }
    }
    public static boolean blocksBeam(Player p){
        if(guarding(p))return true;
        if(p==null||Link.input==null)return false;
        try{return Boolean.TRUE.equals(Link.input.invoke(null,p));}
        catch(ReflectiveOperationException|RuntimeException|LinkageError failure){
            failed=true;LogUtils.getLogger().warn("Piercer guard input bridge failed; beam blocked",failure);return true;
        }
    }
    public static void cancel(ServerPlayer p){
        if(Link.cancel==null||failed)return;
        try{Link.cancel.invoke(null,p);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError failure){
            failed=true;LogUtils.getLogger().warn("Piercer failed to cancel guard",failure);
        }
    }
}
