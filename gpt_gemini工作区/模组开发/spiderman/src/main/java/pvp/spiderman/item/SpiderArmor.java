package pvp.spiderman.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import pvp.spiderman.SpidermanMod;

/**
 * 蜘蛛侠变身 = 强制穿全套盔甲。
 *  - equipFull：把玩家原有的护甲退回背包/掉落，再换上 4 件蜘蛛侠战甲；
 *  - enforce：每 tick 检查，缺哪件补哪件（玩家无法脱下或替换）；
 *  - removeAll：解除变身时卸下 4 件战甲。
 */
public final class SpiderArmor {
    public static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private SpiderArmor() {}

    public static Item pieceFor(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> SpidermanMod.HELMET.get();
            case CHEST -> SpidermanMod.CHESTPLATE.get();
            case LEGS -> SpidermanMod.LEGGINGS.get();
            case FEET -> SpidermanMod.BOOTS.get();
            default -> null;
        };
    }

    /** 强制换上全套蜘蛛侠盔甲；原先穿着的其它护甲退回背包（满了则掉落）。 */
    public static void equipFull(ServerPlayer p) {
        for (EquipmentSlot slot : SLOTS) {
            Item want = pieceFor(slot);
            ItemStack cur = p.getItemBySlot(slot);
            if (cur.getItem() != want) {
                if (!cur.isEmpty()) giveBackOrDrop(p, cur);
                p.setItemSlot(slot, new ItemStack(want));
            }
        }
    }

    /** 每 tick 维持全套盔甲：被脱下/替换则立即收回并重新穿上。 */
    public static void enforce(ServerPlayer p) {
        for (EquipmentSlot slot : SLOTS) {
            if (p.getItemBySlot(slot).getItem() != pieceFor(slot)) {
                equipFull(p);
                return;
            }
        }
    }

    /** 卸下本套盔甲（只清自己的，不动其它装备）。 */
    public static void removeAll(ServerPlayer p) {
        for (EquipmentSlot slot : SLOTS) {
            if (p.getItemBySlot(slot).getItem() == pieceFor(slot)) {
                p.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
    }

    public static boolean isWearingFullSet(Player p) {
        for (EquipmentSlot slot : SLOTS) {
            if (p.getItemBySlot(slot).getItem() != pieceFor(slot)) return false;
        }
        return true;
    }

    private static void giveBackOrDrop(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) {
            p.drop(stack, false);
        }
    }
}
