package pvp.starbolt;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Standalone PvP/PvE target policy and bow-category damage helper. Zero hard dependency on other mods. */
public final class BattleAccess {
    private static final String CATEGORY_KEY = "pvp_skill_damage_cat";
    private static final String[] TEAM_TAGS = {"al_t1", "al_t2", "al_t3", "al_t4"};
    private static final ResourceLocation BOW_SPEED_ATTR = new ResourceLocation("puffish_attributes", "bow_projectile_speed");
    private static final ResourceLocation CROSSBOW_SPEED_ATTR = new ResourceLocation("puffish_attributes", "crossbow_projectile_speed");

    private BattleAccess() {}

    public static boolean canUse(ServerPlayer player) {
        return player != null
            && player.server.isSameThread()
            && player.isAlive()
            && !player.isRemoved()
            && !player.isSpectator();
    }

    public static boolean validTarget(ServerPlayer caster, LivingEntity entity) {
        if (!canUse(caster) || entity == null || entity.level() != caster.level()
            || !entity.isAlive() || entity.isRemoved() || entity.isSpectator()
            || entity.getUUID().equals(caster.getUUID()) || entity.isInvulnerable()
            || caster.isAlliedTo(entity) || entity.isAlliedTo(caster)) {
            return false;
        }
        if (entity instanceof OwnableEntity pet && pet.getOwnerUUID() != null) {
            if (caster.getUUID().equals(pet.getOwnerUUID())) {
                return false;
            }
            ServerPlayer owner = caster.server.getPlayerList().getPlayer(pet.getOwnerUUID());
            return owner != null && validTarget(caster, owner);
        }
        if (entity instanceof ServerPlayer foe) {
            if (foe.getAbilities().invulnerable || !caster.server.isPvpAllowed() || !caster.canHarmPlayer(foe)) {
                return false;
            }
            for (String tag : TEAM_TAGS) {
                if (caster.getTags().contains(tag) && foe.getTags().contains(tag)) {
                    return false;
                }
            }
            return Ftb.opponents(caster.getUUID(), foe.getUUID());
        }
        if (entity instanceof Player) {
            return false;
        }
        return !(entity instanceof ArmorStand);
    }

    public static boolean insideWorldBorder(ServerLevel level, Vec3 pos) {
        if (level == null || pos == null || !Double.isFinite(pos.x) || !Double.isFinite(pos.y) || !Double.isFinite(pos.z)) {
            return false;
        }
        var border = level.getWorldBorder();
        return pos.x >= border.getMinX() && pos.x < border.getMaxX()
            && pos.z >= border.getMinZ() && pos.z < border.getMaxZ();
    }

    /** Reads optional puffish_attributes bow/crossbow projectile speed multipliers safely. */
    public static double projectileSpeedMultiplier(ServerPlayer player) {
        if (player == null) return 1.0;
        double mult = 1.0;
        mult *= readPositiveAttribute(player, BOW_SPEED_ATTR);
        mult *= readPositiveAttribute(player, CROSSBOW_SPEED_ATTR);
        return Math.max(0.5, Math.min(2.2, mult));
    }

    private static double readPositiveAttribute(ServerPlayer player, ResourceLocation id) {
        Attribute attr = ForgeRegistries.ATTRIBUTES.getValue(id);
        if (attr == null) return 1.0;
        var inst = player.getAttribute(attr);
        if (inst == null) return 1.0;
        double val = inst.getValue();
        return Double.isFinite(val) && val > 0.05 ? val : 1.0;
    }

    /** Deals non-arrow splash/skill physical damage cleanly tagged as "bows" for KubeJS weapon scaling. */
    public static boolean dealBowSkillDamage(ServerPlayer caster, LivingEntity target, float amount) {
        if (!Float.isFinite(amount) || amount <= 0f || !validTarget(caster, target)) {
            return false;
        }
        var source = caster.damageSources().playerAttack(caster);
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
            return false;
        }
        var data = caster.getPersistentData();
        Tag before = data.get(CATEGORY_KEY);
        if (before != null) before = before.copy();
        data.putString(CATEGORY_KEY, "bows");
        try {
            return target.hurt(source, amount);
        } finally {
            if (before == null) data.remove(CATEGORY_KEY);
            else data.put(CATEGORY_KEY, before);
        }
    }

    private static final class Ftb {
        static final boolean PRESENT = ModList.get().isLoaded("ftbteams");
        static final AtomicBoolean WARNED = new AtomicBoolean();
        record Api(Method api, Method loaded, Method manager, Method same) {}
        static final Api HOOK = bind();

        static void warn(Throwable e) {
            if (WARNED.compareAndSet(false, true)) {
                LogUtils.getLogger().warn("FTB Teams unavailable; protecting player targets while keeping PvE active", e);
            }
        }

        static Api bind() {
            if (!PRESENT) return null;
            try {
                Method api = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api");
                Class<?> apiType = api.getReturnType();
                Method mgr = apiType.getMethod("getManager");
                return new Api(api, apiType.getMethod("isManagerLoaded"), mgr,
                    mgr.getReturnType().getMethod("arePlayersInSameTeam", UUID.class, UUID.class));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                warn(e);
                return null;
            }
        }

        static boolean opponents(UUID a, UUID b) {
            if (!PRESENT) return true;
            if (HOOK == null) return false;
            try {
                Object api = HOOK.api.invoke(null);
                return (boolean) HOOK.loaded.invoke(api)
                    && !(boolean) HOOK.same.invoke(HOOK.manager.invoke(api), a, b);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                warn(e);
                return false;
            }
        }
    }
}
