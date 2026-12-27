package pvp.zulantitan.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import pvp.zulantitan.ZulanAllyUtil;
import pvp.zulantitan.ZulanTitanMod;
import pvp.zulantitan.config.ZulanConfig;
import pvp.zulantitan.entity.ZulanSatelliteEntity;
import pvp.zulantitan.network.ZulanNetwork;

import java.util.List;

/**
 * 祖蓝反应核（唯一掉落 ×1，2 次充能，用完即毁，内置冷却）：
 * 右键释放缩小版高饱和震地蓝环（半径 6 格、可跳跃规避、不伤队友）+ 召唤 2 枚友方祖蓝浮游单元（持续 60 秒自动锁敌射击）。
 */
public final class ZulanReactorCoreItem extends Item {
    public ZulanReactorCoreItem() {
        super(new Properties()
            .stacksTo(1)
            .durability(2)
            .rarity(Rarity.EPIC)
            .fireResistant());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && level instanceof ServerLevel sl) {
            Vec3 origin = player.position();
            Vec3 fwd = player.getLookAngle();
            Vec3 flatFwd = new Vec3(fwd.x, 0.0, fwd.z);
            if (flatFwd.lengthSqr() < 1e-4) flatFwd = new Vec3(0, 0, 1);
            flatFwd = flatFwd.normalize();

            // 1. 释放小型高饱和震地蓝环（半径 6 格，跳跃 >= 1.0 格可规避，严格免除友伤）
            double radius = ZulanConfig.REACTOR_CORE_WAVE_RADIUS.get();
            float dmg = ZulanConfig.REACTOR_CORE_WAVE_DAMAGE.get().floatValue();
            double jumpClear = ZulanConfig.GROUND_PUNCH_JUMP_CLEAR_HEIGHT.get();

            for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius))) {
                if (!ZulanAllyUtil.isValidFriendlyUnitTarget(player, target)) continue;
                double dx = target.getX() - origin.x;
                double dz = target.getZ() - origin.z;
                double hDist = Math.sqrt(dx * dx + dz * dz);
                double dy = target.getY() - origin.y;
                if (hDist <= radius && dy >= -1.5 && dy < jumpClear) {
                    target.hurt(sl.damageSources().indirectMagic(player, player), dmg);
                    Vec3 push = hDist > 1e-4 ? new Vec3(dx / hDist, 0, dz / hDist) : flatFwd;
                    target.setDeltaMovement(push.x * 0.85, 0.42, push.z * 0.85);
                    target.hurtMarked = true;
                }
            }

            sl.playSound(null, origin.x, origin.y + 1.0, origin.z,
                ZulanTitanMod.SFX_GROUND_PUNCH.get(), player.getSoundSource(), 0.90F, 1.18F);
            sl.playSound(null, origin.x, origin.y + 1.0, origin.z,
                ZulanTitanMod.SFX_DEPLOY_ORBS.get(), player.getSoundSource(), 0.85F, 1.10F);
            ZulanNetwork.sendVfxBurst(sl, "ground_punch_wave", origin, flatFwd, 0.65F, 0.75F, 10);

            // 2. 召唤 2 枚友方祖蓝浮游单元（持续 60 秒 = 1200 ticks）
            int orbDuration = ZulanConfig.REACTOR_CORE_ORB_DURATION_TICKS.get();
            Vec3 right = flatFwd.cross(new Vec3(0, 1, 0)).normalize();
            for (int i = 0; i < 2; i++) {
                double side = (i == 0) ? -1.4 : 1.4;
                Vec3 spawnPos = origin.add(0, 2.2, 0).add(right.scale(side));
                ZulanSatelliteEntity sat = ZulanTitanMod.ZULAN_SATELLITE.get().create(sl);
                if (sat != null) {
                    sat.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot(), 0.0F);
                    sat.bindToPlayer(player.getUUID(), i, orbDuration);
                    sl.addFreshEntity(sat);
                    ZulanNetwork.sendVfxBurst(sl, "orb_launch_flash", spawnPos, right.scale(side > 0 ? 1 : -1), 0.72F, 0.20F, 5);
                }
            }

            player.getCooldowns().addCooldown(this, ZulanConfig.REACTOR_CORE_COOLDOWN_TICKS.get());
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        int left = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
        tip.add(Component.translatable("tooltip.zulan_titan.reactor_core.charges", left, stack.getMaxDamage())
            .withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.zulan_titan.reactor_core.desc")
            .withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.zulan_titan.reactor_core.orbs")
            .withStyle(ChatFormatting.BLUE));
    }
}
