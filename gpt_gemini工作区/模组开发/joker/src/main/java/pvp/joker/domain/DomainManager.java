package pvp.joker.domain;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;
import pvp.joker.AllyCheck;
import pvp.joker.JokerMod;
import pvp.joker.network.DomainSyncPacket;
import pvp.joker.network.ModPackets;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * C 技能「领域」：以施法者为中心的彩色圆形屏障，维持 30 秒。
 *  - 施法者本人不受领域任何效果（不发巧克力、不提示、不扣血）；
 *  - 领域内其他玩家发射 16 块巧克力，并在屏幕上收到指定提示；
 *  - 吃掉 1 个巧克力获得 3 秒巧克力效果；拥有该效果在领域内不会受伤；
 *  - 否则领域内每个生物每秒直接扣 1 颗心（2 点血，绕过护甲与无敌帧）；
 *  - 施法者自己的随从（驯服宠物/小丑影子）与队友不受领域伤害。
 */
@Mod.EventBusSubscriber(modid = JokerMod.MODID)
public final class DomainManager {

    public static final int DURATION_TICKS = 30 * 20;   // 30 秒
    public static final double RADIUS = 12.0D;          // 圆形屏障半径（扩大后）
    public static final int CHOCOLATE_GIVEN = 16;
    public static final int EFFECT_TICKS = 3 * 20;      // 3 秒
    public static final String HINT = "你必须吃完这些,不然小丑会配了你";

    private static final Map<UUID, Domain> ACTIVE = new LinkedHashMap<>();

    private static final class Domain {
        final UUID owner;
        final int ownerEntityId;
        final ServerLevel level;
        final Set<UUID> given = new HashSet<>();
        int remaining = DURATION_TICKS;

        Domain(UUID owner, int ownerEntityId, ServerLevel level) {
            this.owner = owner;
            this.ownerEntityId = ownerEntityId;
            this.level = level;
        }
    }

    private DomainManager() {}

    public static boolean isActive(UUID owner) {
        return ACTIVE.containsKey(owner);
    }

    public static void activate(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) return;
        if (ACTIVE.containsKey(p.getUUID())) {
            p.displayClientMessage(Component.literal("§c领域仍在维持中。"), true);
            return;
        }
        // 可选联动 banquet67：若附近 16 格内有同队蜘蛛侠已展开领域，直接融合升级为【双主共宴】
        if (tryFuseBanquet(p)) return;
        Domain d = new Domain(p.getUUID(), p.getId(), level);
        ACTIVE.put(p.getUUID(), d);
        ModPackets.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                new DomainSyncPacket(p.getId(), (float) RADIUS, d.remaining));
        p.sendSystemMessage(Component.literal("§b领域展开！维持 30 秒。"));
        grantAndHint(d);
        notifyBanquetPartner(p);
    }

    private static boolean tryFuseBanquet(ServerPlayer p) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("banquet67")) return false;
        try {
            return Boolean.TRUE.equals(Class.forName("pvp.banquet67.BanquetBridge")
                    .getMethod("tryFuse", ServerPlayer.class, String.class).invoke(null, p, "joker"));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Joker: BanquetBridge.tryFuse failed", e);
            return false;
        }
    }

    private static void notifyBanquetPartner(ServerPlayer p) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("banquet67")) return;
        try {
            Class.forName("pvp.banquet67.BanquetBridge")
                    .getMethod("notifyPartnerReady", ServerPlayer.class, String.class).invoke(null, p, "joker");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Joker: BanquetBridge.notifyPartnerReady failed", e);
        }
    }

    public static void remove(UUID owner) {
        Domain removed = ACTIVE.remove(owner);
        if (removed != null) {
            broadcastStop(removed);
        }
    }

    public static void clearAll() {
        boolean hadAny = !ACTIVE.isEmpty();
        ACTIVE.clear();
        if (hadAny && ServerLifecycleHooks.getCurrentServer() != null) {
            ModPackets.CHANNEL.send(PacketDistributor.ALL.noArg(), new DomainSyncPacket(-1, 0f, 0));
        }
    }

    private static void broadcastStop(Domain d) {
        ModPackets.CHANNEL.send(
                PacketDistributor.DIMENSION.with(d.level::dimension),
                new DomainSyncPacket(d.ownerEntityId, 0f, 0));
    }

    /** 领域内玩家一次性获得 16 个巧克力 + 屏幕提示（进入领域时也会触发）。 */
    private static void grantAndHint(Domain d) {
        ServerLevel level = d.level;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(d.owner);
        if (owner == null || owner.level() != level) return;
        Vec3 center = owner.position();
        for (ServerPlayer p : playersInside(d, center)) {
            if (d.given.add(p.getUUID())) {
                // 发射巧克力：以物品实体从施法者抛向该玩家（16 个分 4 发，每发 4 个）
                fireChocolate(level, owner, p);
                // 首次进入：动作栏 + 聊天栏都发一次，确保看得见
                p.sendSystemMessage(Component.literal("§c" + HINT));
            }
            // 持续刷新动作栏提示（不刷聊天）
            p.displayClientMessage(Component.literal("§c" + HINT), true);
        }
    }

    /** 从施法者位置向目标玩家发射巧克力（4 发，每发 4 个，带抛物线初速度）。 */
    private static void fireChocolate(ServerLevel level, ServerPlayer owner, ServerPlayer target) {
        Vec3 from = owner.getEyePosition().add(0, -0.3D, 0);
        Vec3 to = target.position().add(0, 1.0D, 0);
        Vec3 dir = to.subtract(from);
        double dist = dir.length();
        dir = dir.normalize();
        for (int i = 0; i < 4; i++) {
            ItemStack stack = new ItemStack(JokerMod.CHOCOLATE.get(), 4);
            double x = from.x + dir.x * 0.5D;
            double y = from.y + 0.2D + i * 0.15D;
            double z = from.z + dir.z * 0.5D;
            ItemEntity item = new ItemEntity(level, x, y, z, stack);
            // 速度：水平朝玩家 + 上抛，确保落到玩家附近
            double speed = Math.min(1.2D, dist / 12.0D);
            item.setDeltaMovement(dir.x * speed, 0.35D + i * 0.05D, dir.z * speed);
            item.setPickUpDelay(10);
            level.addFreshEntity(item);
        }
    }

    private static List<ServerPlayer> playersInside(Domain d, Vec3 center) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : d.level.getServer().getPlayerList().getPlayers()) {
            if (p.getUUID().equals(d.owner)) continue; // 施法者本人不受领域效果
            if (p.level() == d.level && horizontalDist(p.position(), center) <= RADIUS
                    && Math.abs(p.getY() - center.y) <= 4.0D) {
                out.add(p);
            }
        }
        return out;
    }

    private static double horizontalDist(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static boolean insideDomain(LivingEntity e) {
        for (Domain d : ACTIVE.values()) {
            if (e.level() != d.level) continue;
            ServerPlayer owner = d.level.getServer().getPlayerList().getPlayer(d.owner);
            if (owner == null) continue;
            Vec3 c = owner.position();
            if (horizontalDist(e.position(), c) <= RADIUS && Math.abs(e.getY() - c.y) <= 4.0D) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (ServerLifecycleHooks.getCurrentServer() == null) return;
        if (ACTIVE.isEmpty()) return;

        long tick = ServerLifecycleHooks.getCurrentServer().getTickCount();
        Iterator<Map.Entry<UUID, Domain>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Domain d = it.next().getValue();
            d.remaining--;
            if (d.remaining <= 0) {
                ServerPlayer owner = d.level.getServer().getPlayerList().getPlayer(d.owner);
                if (owner != null) owner.sendSystemMessage(Component.literal("§b领域已消散。"));
                it.remove();
                broadcastStop(d);
                continue;
            }
            ServerPlayer owner = d.level.getServer().getPlayerList().getPlayer(d.owner);
            if (owner == null || owner.level() != d.level || owner.isRemoved()) {
                it.remove();
                broadcastStop(d);
                continue;
            }
            Vec3 center = owner.position();
            if (tick % 5 == 0) grantAndHint(d);
            if (tick % 20 == 0) applyDomainDamage(d.level, center, owner);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer owner && event.getEntity() instanceof ServerPlayer viewer) {
            Domain d = ACTIVE.get(owner.getUUID());
            if (d != null && d.remaining > 0) {
                ModPackets.CHANNEL.send(
                        PacketDistributor.PLAYER.with(() -> viewer),
                        new DomainSyncPacket(owner.getId(), (float) RADIUS, d.remaining));
            }
        }
    }

    /**
     * 领域每秒结算：施法者本人、自己的随从（驯服宠物/小丑影子）与队友不受影响；
     * 其余领域内未持巧克力效果的生物每跳直接扣 1 颗心（2 点），绕过护甲与无敌帧。
     */
    public static void applyDomainDamage(ServerLevel level, Vec3 center, ServerPlayer caster) {
        AABB box = new AABB(center.x - RADIUS, center.y - 2, center.z - RADIUS,
                center.x + RADIUS, center.y + 5, center.z + RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (e.isRemoved() || !e.isAlive()) continue;
            if (e.getUUID().equals(caster.getUUID())) continue; // 施法者本人不受效果
            if (AllyCheck.isFriendly(caster, e)) continue;      // 自己的随从/队友不受伤害
            if (e instanceof OwnableEntity ownable && caster.getUUID().equals(ownable.getOwnerUUID())) continue;
            if (horizontalDist(e.position(), center) > RADIUS) continue;
            if (e.hasEffect(JokerMod.CHOCOLATE_EFFECT.get())) continue; // 有效果：仅免疫领域伤害
            var pd = caster.getPersistentData();
            net.minecraft.nbt.Tag prevCat = pd.get("pvp_skill_damage_cat");
            if (prevCat != null) prevCat = prevCat.copy();
            pd.putString("pvp_skill_damage_cat", "none");
            boolean hurt;
            try {
                hurt = e.hurt(level.damageSources().indirectMagic(caster, caster), 2.0F);
            } finally {
                if (prevCat == null) pd.remove("pvp_skill_damage_cat");
                else pd.put("pvp_skill_damage_cat", prevCat);
            }
            if (hurt) pvp.joker.network.ShowCue.send(e,pvp.joker.network.ShowCue.CRUMBS);
            if (hurt && e instanceof ServerPlayer p && p.isAlive()) {
                p.displayClientMessage(Component.literal("§c没有巧克力效果，每秒失去 1 颗心！"), true);
            }
        }
    }

    /** 转圈舞闪避（巧克力效果仅在 applyDomainDamage 中免疫领域伤害，不再取消其他玩家的正常攻击）。 */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide) return;
        // 转圈舞：10 秒内 50% 概率免疫任意伤害
        if (e.hasEffect(JokerMod.DANCE_EFFECT.get()) && e.getRandom().nextDouble() < 0.5D) {
            event.setCanceled(true);
            pvp.joker.network.ShowCue.send(e,pvp.joker.network.ShowCue.MISS);
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) remove(sp.getUUID());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) remove(sp.getUUID());
    }
}
