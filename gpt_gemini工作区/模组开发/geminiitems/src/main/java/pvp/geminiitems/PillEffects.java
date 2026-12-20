package pvp.geminiitems;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Server-side pill outcome execution, isolated MAX_HEALTH AttributeModifier management, and feedback. */
public final class PillEffects {
    public static final UUID PILL_HEALTH_UUID = UUID.fromString("b94d27b9-934d-4e3f-9c12-71b4a8f0c301");
    public static final String PILL_HEALTH_NAME = "geminiitems.pill_max_health";
    private static final String NBT_PILL_ACTIVE = "geminiitems_pill_active";
    private static final String NBT_PILL_ROUND = "geminiitems_pill_round";

    private PillEffects() {}

    public static void applyRandomEffect(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isRemoved() || player.isSpectator()) {
            return;
        }
        int roll = player.getRandom().nextInt(PillRules.ROLL_BOUND);
        PillRules.Outcome outcome = PillRules.rollOutcome(roll);
        switch (outcome) {
            case INSTANT_DEATH -> triggerInstantDeath(player);
            case GAIN_HEART -> triggerGainHeart(player);
            case LOSE_HEART -> triggerLoseHeart(player);
        }
    }

    private static void triggerInstantDeath(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        double x = player.getX();
        double y = player.getY() + player.getBbHeight() * 0.5D;
        double z = player.getZ();

        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 28, 0.45D, 0.55D, 0.45D, 0.08D);
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, x, y, z, 36, 0.6D, 0.7D, 0.6D, 0.05D);
        level.sendParticles(ParticleTypes.EXPLOSION, x, y, z, 2, 0.2D, 0.2D, 0.2D, 0.0D);

        level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.85F, 1.15F);
        level.playSound(null, player.blockPosition(), SoundEvents.WITHER_DEATH, SoundSource.PLAYERS, 0.7F, 1.0F);

        String name = player.getName().getString();
        player.server.getPlayerList().broadcastSystemMessage(
            Component.literal("§4☠ [1% 极凶] §e" + name + " §c吃下药丸触发致命剧毒，当场暴毙！"),
            false
        );

        clearPillModifier(player);
        player.kill(); // Vanilla generic_kill: bypasses Totem of Undying, armor, and invulnerability.
    }

    private static void triggerGainHeart(ServerPlayer player) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) return;

        double oldDelta = getCurrentDelta(maxHealth);
        double newDelta = oldDelta + PillRules.HEART_HP;
        applyDelta(player, maxHealth, newDelta);

        float healed = Math.min(player.getMaxHealth(), player.getHealth() + (float) PillRules.HEART_HP);
        player.setHealth(healed);

        ServerLevel level = player.serverLevel();
        double x = player.getX();
        double y = player.getY() + player.getBbHeight() * 0.65D;
        double z = player.getZ();
        level.sendParticles(ParticleTypes.HEART, x, y, z, 8, 0.4D, 0.45D, 0.4D, 0.02D);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 14, 0.45D, 0.5D, 0.45D, 0.04D);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.35F);

        String totalStr = PillRules.formatHeartDelta(newDelta);
        player.displayClientMessage(
            Component.literal("§a[药丸] 药效生效！生命上限 +1 颗心（药丸累计 " + totalStr + " 颗心）"),
            true
        );
    }

    private static void triggerLoseHeart(ServerPlayer player) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) return;

        double oldDelta = getCurrentDelta(maxHealth);
        double newDelta = oldDelta - PillRules.HEART_HP;
        double unclamped = computeUnclampedMaxHealth(maxHealth, newDelta);

        if (PillRules.isLethalMaxHealth(unclamped)) {
            ServerLevel level = player.serverLevel();
            double x = player.getX();
            double y = player.getY() + player.getBbHeight() * 0.5D;
            double z = player.getZ();
            level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 24, 0.45D, 0.55D, 0.45D, 0.06D);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, x, y, z, 16, 0.45D, 0.55D, 0.45D, 0.1D);
            level.playSound(null, player.blockPosition(), SoundEvents.WITHER_DEATH, SoundSource.PLAYERS, 0.75F, 1.1F);

            String name = player.getName().getString();
            player.server.getPlayerList().broadcastSystemMessage(
                Component.literal("§4☠ [药丸] §e" + name + " §c吞下药丸后生命力彻底枯竭，当场倒地！"),
                false
            );

            clearPillModifier(player);
            player.kill(); // Unclamped max health <= 0: no floor, bypasses Totem of Undying.
            return;
        }

        applyDelta(player, maxHealth, newDelta);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }

        ServerLevel level = player.serverLevel();
        double x = player.getX();
        double y = player.getY() + player.getBbHeight() * 0.6D;
        double z = player.getZ();
        level.sendParticles(ParticleTypes.SMOKE, x, y, z, 16, 0.4D, 0.45D, 0.4D, 0.04D);
        level.sendParticles(ParticleTypes.WITCH, x, y, z, 12, 0.4D, 0.45D, 0.4D, 0.05D);
        level.playSound(null, player.blockPosition(), SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 0.65F, 0.9F);
        level.playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.45F, 0.75F);

        String totalStr = PillRules.formatHeartDelta(newDelta);
        player.displayClientMessage(
            Component.literal("§c[药丸] 产生副作用！生命上限 -1 颗心（药丸累计 " + totalStr + " 颗心）"),
            true
        );
    }

    private static double getCurrentDelta(AttributeInstance maxHealth) {
        AttributeModifier existing = maxHealth.getModifier(PILL_HEALTH_UUID);
        return existing != null ? existing.getAmount() : 0.0D;
    }

    private static double computeUnclampedMaxHealth(AttributeInstance maxHealth, double newPillDelta) {
        double otherAdditions = 0.0D;
        double multiplyBaseSum = 0.0D;
        double multiplyTotalProduct = 1.0D;

        for (AttributeModifier mod : maxHealth.getModifiers()) {
            if (PILL_HEALTH_UUID.equals(mod.getId())) {
                continue;
            }
            switch (mod.getOperation()) {
                case ADDITION -> otherAdditions += mod.getAmount();
                case MULTIPLY_BASE -> multiplyBaseSum += mod.getAmount();
                case MULTIPLY_TOTAL -> multiplyTotalProduct *= (1.0D + mod.getAmount());
            }
        }
        return PillRules.computeUnclampedMaxHealth(
            maxHealth.getBaseValue(),
            otherAdditions,
            newPillDelta,
            multiplyBaseSum,
            multiplyTotalProduct
        );
    }

    private static void applyDelta(ServerPlayer player, AttributeInstance maxHealth, double newDelta) {
        if (maxHealth.getModifier(PILL_HEALTH_UUID) != null) {
            maxHealth.removeModifier(PILL_HEALTH_UUID);
        }
        if (Math.abs(newDelta) < 1e-6D) {
            player.getPersistentData().remove(NBT_PILL_ACTIVE);
            player.getPersistentData().remove(NBT_PILL_ROUND);
            return;
        }
        maxHealth.addPermanentModifier(new AttributeModifier(
            PILL_HEALTH_UUID,
            PILL_HEALTH_NAME,
            newDelta,
            AttributeModifier.Operation.ADDITION
        ));
        BattleResetBridge.Snapshot snap = BattleResetBridge.snapshot();
        player.getPersistentData().putBoolean(NBT_PILL_ACTIVE, true);
        player.getPersistentData().putLong(NBT_PILL_ROUND, snap.round());
    }

    public static void clearPillModifier(ServerPlayer player) {
        if (player == null) return;
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        boolean hadModifier = false;
        if (maxHealth != null && maxHealth.getModifier(PILL_HEALTH_UUID) != null) {
            maxHealth.removeModifier(PILL_HEALTH_UUID);
            hadModifier = true;
        }
        player.getPersistentData().remove(NBT_PILL_ACTIVE);
        player.getPersistentData().remove(NBT_PILL_ROUND);
        if (hadModifier && player.isAlive() && player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    public static void clearIfStaleRound(ServerPlayer player) {
        if (player == null) return;
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        boolean hasModifier = maxHealth != null && maxHealth.getModifier(PILL_HEALTH_UUID) != null;
        boolean hasFlag = player.getPersistentData().getBoolean(NBT_PILL_ACTIVE);
        if (!hasModifier && !hasFlag) return;

        BattleResetBridge.Snapshot snap = BattleResetBridge.snapshot();
        if (!snap.available()) return;

        long savedRound = player.getPersistentData().getLong(NBT_PILL_ROUND);
        if (savedRound != snap.round()) {
            clearPillModifier(player);
        }
    }
}
