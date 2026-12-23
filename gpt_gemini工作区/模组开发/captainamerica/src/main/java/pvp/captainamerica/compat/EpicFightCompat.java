package pvp.captainamerica.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import pvp.captainamerica.CaptainAmericaMod;

import java.lang.reflect.Method;

/**
 * EpicFight 可选兼容（纯反射，不在编译期硬依赖）：
 *  - 振金盾牌继承 SwordItem，EpicFight 的 CapabilityItem 会将其识别为单手武器；
 *  - 运行时可查询 EpicFight 武器类别，用于确认盾牌已被史诗战斗武器系统识别。
 * Z/X/C 技能输入与冷却由本模组独立实现，避免与 EpicFight 技能槽冲突。
 */
public final class EpicFightCompat {
    private static boolean resolved;
    private static Method getCapability;
    private static Method getCategory;
    private static Method isEmpty;

    private EpicFightCompat() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded("epicfight");
    }

    /** 查询盾牌在 EpicFight 中的武器类别名；不可用时返回 null。 */
    public static String weaponCategory(ItemStack stack) {
        if (!isLoaded() || stack == null) return null;
        try {
            if (!resolved) {
                Class<?> caps = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
                getCapability = caps.getMethod("getItemStackCapability", ItemStack.class);
                Class<?> itemCap = Class.forName("yesman.epicfight.world.capabilities.item.CapabilityItem");
                getCategory = itemCap.getMethod("getWeaponCategory");
                isEmpty = itemCap.getMethod("isEmpty");
                resolved = true;
            }
            Object cap = getCapability.invoke(null, stack);
            if (cap == null || Boolean.TRUE.equals(isEmpty.invoke(cap))) return null;
            Object cat = getCategory.invoke(cap);
            return cat == null ? null : cat.toString();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LogUtils.getLogger().warn("[{}] EpicFight weapon capability unavailable", CaptainAmericaMod.MODID, e);
            return null;
        }
    }
}
