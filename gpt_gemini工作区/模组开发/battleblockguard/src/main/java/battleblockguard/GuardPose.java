package battleblockguard;

import java.lang.reflect.Method;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

/** Presentation contract: guard poses are native upper-body living motions on all clients.
 * The server never starts a MainFrameAnimation or activates Epic Fight's guard skill.
 */
public final class GuardPose {
    private GuardPose() {}

    public static String motionName(GuardApi.Stance stance) {
        if (stance == null) return "SWORD_GUARD";
        return switch (stance) {
            case ONE_HAND, DAGGER -> "SWORD_GUARD";
            case TWO_HAND -> "LONGSWORD_GUARD";
            case GREATSWORD, AXE -> "GREATSWORD_GUARD";
            case POLEARM, STAFF -> "SPEAR_GUARD";
            case KATANA -> "UCHIGATANA_GUARD";
            case DUAL_CLAW, DUAL_SWORD -> "SWORD_DUAL_GUARD";
        };
    }

    private record Api(Class<?> patch, Method lookup, Method state, Method inaction,
                       Method attacking, Method hurt, Method knockdown, Method skill) {}
    private static final class Cache {
        static final Api API = load();
        private static Api load() {
            try {
                if (!ModList.get().isLoaded("epicfight")) return null;
                Class<?> patch=Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
                Class<?> caps=Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
                Method state=patch.getMethod("getEntityState");
                Class<?> st=state.getReturnType();
                return new Api(patch,caps.getMethod("getEntityPatch",Entity.class,Class.class),state,
                        st.getMethod("inaction"),st.getMethod("attacking"),st.getMethod("hurt"),st.getMethod("knockDown"),patch.getMethod("getHoldingSkill"));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                return null;
            }
        }
    }

    /** Reject beginning a guard over a native attack, skill or knockdown. Pure query, no game mutation. */
    public static boolean canHold(Player player) {
        Api a=Cache.API;
        if (player==null||a==null||!BattleMode.isBattleMode(player)) return false;
        try {
            Object patch=a.lookup.invoke(null,player,a.patch);
            if (patch==null) return false;
            Object state=a.state.invoke(patch);
            return state!=null && !Boolean.TRUE.equals(a.inaction.invoke(state)) &&
                    !Boolean.TRUE.equals(a.attacking.invoke(state)) &&
                    !Boolean.TRUE.equals(a.hurt.invoke(state)) && a.skill.invoke(patch)==null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }
    /** A normal hurt animation does not itself release a paid sustained stance. */
    public static boolean canMaintain(Player player) {
        Api a=Cache.API;if(player==null||a==null||!BattleMode.isBattleMode(player))return false;
        try{Object patch=a.lookup.invoke(null,player,a.patch);if(patch==null)return false;Object state=a.state.invoke(patch);
            return state!=null && !Boolean.TRUE.equals(a.attacking.invoke(state)) && !Boolean.TRUE.equals(a.knockdown.invoke(state))
                && (!Boolean.TRUE.equals(a.inaction.invoke(state)) || Boolean.TRUE.equals(a.hurt.invoke(state))) && a.skill.invoke(patch)==null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
}
