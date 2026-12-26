package pvp.saiyan.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import pvp.saiyan.ability.SaiyanManager;

import java.util.List;

/**
 * 赛亚人变身器：
 *  - 模式 0「继续变身 / 进阶」：未变身时右键变身基础赛亚人；已变身且满怒时右键进阶下一档（超三→超四需背包持有「月光」）
 *  - 模式 1「解除变身」：已变身时手持右键进入解除变身（20 tick 前摇后退回普通形态）
 *  - Ctrl+右键 或 Shift+右键：切换模式（10 tick 防抖，不触发变身动作）
 *  - 变身期间主手锁定为此变身器，禁止切换外置武器或丢弃，左键触发赛亚人三连击
 */
public final class SaiyanMorpherItem extends Item {
    public static final String NBT_MODE = "saiyan_device_mode";
    public static final String NBT_LAST_SWITCH_TICK = "saiyan_mode_switch_tick";
    public static final int MODE_TRANSFORM = 0;
    public static final int MODE_UNTRANSFORM = 1;
    public static final int SWITCH_DEBOUNCE_TICKS = 10;

    public SaiyanMorpherItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    public static int getMode(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasTag()) return MODE_TRANSFORM;
        return stack.getTag().getInt(NBT_MODE) == MODE_UNTRANSFORM ? MODE_UNTRANSFORM : MODE_TRANSFORM;
    }

    public static void setMode(ItemStack stack, int mode) {
        stack.getOrCreateTag().putInt(NBT_MODE, mode == MODE_UNTRANSFORM ? MODE_UNTRANSFORM : MODE_TRANSFORM);
    }

    /** 服务端执行模式切换（带 10 tick 防抖）。 */
    public static boolean toggleMode(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof SaiyanMorpherItem)) return false;
        long now = player.level().getGameTime();
        long last = stack.getOrCreateTag().getLong(NBT_LAST_SWITCH_TICK);
        if (now - last < SWITCH_DEBOUNCE_TICKS) return false;

        int next = getMode(stack) == MODE_TRANSFORM ? MODE_UNTRANSFORM : MODE_TRANSFORM;
        setMode(stack, next);
        stack.getOrCreateTag().putLong(NBT_LAST_SWITCH_TICK, now);
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(),
                SoundSource.PLAYERS, 0.85F, next == MODE_TRANSFORM ? 1.25F : 0.80F);
        player.displayClientMessage(Component.literal(
                next == MODE_TRANSFORM
                        ? "§6变身器模式：§e继续变身 / 进阶 §7（右键执行）"
                        : "§b变身器模式：§c解除变身 §7（右键退回普通形态）"), true);
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return !SaiyanMorphStorage.locked(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int mode = getMode(stack);
        tooltip.add(Component.literal("§7当前模式：" + (mode == MODE_TRANSFORM ? "§e变身 / 进阶" : "§c解除变身")));
        tooltip.add(Component.literal("§6赛亚人变身器 — Ctrl/Shift+右键 切换「变身 / 解除」"));
        tooltip.add(Component.literal("§f手持右键：执行当前模式（满 100% 怒气可进阶下一档）"));
        tooltip.add(Component.literal("§e技能键位：§fV / B / R（职业栏）· Z / X / C（第二排）· 左键三连 · 双击空格飞行"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.pass(stack);
        }

        // Shift+右键作为 Ctrl+右键的原生服务端切换入口（Ctrl+右键由客户端发包直调 toggleMode）
        if (sp.isShiftKeyDown()) {
            toggleMode(sp, stack);
            return InteractionResultHolder.success(stack);
        }

        // 防止模式刚切换完 10 tick 内误触变身
        long now = sp.level().getGameTime();
        if (now - stack.getOrCreateTag().getLong(NBT_LAST_SWITCH_TICK) < SWITCH_DEBOUNCE_TICKS) {
            return InteractionResultHolder.consume(stack);
        }

        int mode = getMode(stack);
        if (mode == MODE_TRANSFORM) {
            SaiyanManager.requestTransformOrAscend(sp, hand);
        } else {
            SaiyanManager.requestUntransform(sp);
        }
        return InteractionResultHolder.success(stack);
    }
}
