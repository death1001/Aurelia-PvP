package pvp.damagepop;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DamageTrackerEvents {
    private static final ResourceLocation TARGET_DUMMY_ID = new ResourceLocation("dummmmmmy", "target_dummy");
    private static final ResourceLocation GAZE_STAFF_ID = new ResourceLocation("thegaze", "gaze_staff");

    private record CritKey(UUID attackerUuid, int targetId) {}

    private record AttackerResolution(ServerPlayer attacker, boolean fromGaze) {}

    private record GazeCast(
        UUID casterUuid,
        ResourceLocation dimension,
        double x,
        double y,
        double z,
        long dueTick,
        long overworldExpireTick
    ) {}

    private record GazeWindow(ResourceLocation dimension, long expireTick, long overworldExpireTick) {}

    private record GazeLink(UUID casterUuid, long expireTick, long overworldExpireTick) {}

    private final Map<CritKey, Long> recentCrits = new HashMap<>();
    private final List<GazeCast> gazePending = new ArrayList<>();
    private final Map<UUID, GazeWindow> gazeRecentCast = new HashMap<>();
    private final Map<UUID, GazeLink> gazeTargetLinks = new HashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onCriticalHit(CriticalHitEvent event) {
        if (event.getEntity() == null || event.getEntity().level().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer attacker) || event.getTarget() == null) {
            return;
        }
        Event.Result res = event.getResult();
        boolean isCrit = res == Event.Result.ALLOW
            || (res == Event.Result.DEFAULT && event.isVanillaCritical());
        if (!isCrit) {
            return;
        }
        long now = attacker.level().getGameTime();
        pruneCrits(now);
        recentCrits.put(new CritKey(attacker.getUUID(), event.getTarget().getId()), now);
    }

    @SubscribeEvent
    public void onUseItemFinish(LivingEntityUseItemEvent.Finish event) {
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        if (!(entity instanceof ServerPlayer caster)) {
            return;
        }
        if (caster.getUsedItemHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        ItemStack stack = event.getItem();
        if (stack.isEmpty()) {
            return;
        }
        ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (!GAZE_STAFF_ID.equals(itemId)) {
            return;
        }
        long nowTick = caster.level().getGameTime();
        long nowOverworld = overworldTime(caster.level());
        ResourceLocation dim = caster.level().dimension().location();

        pruneGaze(nowOverworld);
        gazePending.add(new GazeCast(
            caster.getUUID(),
            dim,
            caster.getX(),
            caster.getY(),
            caster.getZ(),
            nowTick + 40L,
            nowOverworld + 60L
        ));
        gazeRecentCast.put(caster.getUUID(), new GazeWindow(dim, nowTick + 60L, nowOverworld + 60L));
    }

    @SubscribeEvent
    public void onMobEffectAdded(MobEffectEvent.Added event) {
        LivingEntity target = event.getEntity();
        if (target == null || target.level().isClientSide()) {
            return;
        }
        MobEffectInstance inst = event.getEffectInstance();
        Entity source = event.getEffectSource();
        if (inst == null || !(source instanceof ServerPlayer caster)) {
            return;
        }
        MobEffect effect = inst.getEffect();
        if (effect != MobEffects.BLINDNESS && effect != MobEffects.DARKNESS) {
            return;
        }

        long nowOverworld = overworldTime(target.level());
        pruneGaze(nowOverworld);

        ResourceLocation dim = target.level().dimension().location();
        long nowTick = target.level().getGameTime();
        UUID casterUuid = caster.getUUID();

        boolean matched = false;
        GazeWindow recent = gazeRecentCast.get(casterUuid);
        if (recent != null && recent.dimension.equals(dim) && nowTick <= recent.expireTick) {
            matched = true;
        } else {
            for (GazeCast cast : gazePending) {
                if (cast.casterUuid.equals(casterUuid)
                    && cast.dimension.equals(dim)
                    && nowTick >= cast.dueTick - 5L
                    && nowTick <= cast.dueTick + 5L) {
                    matched = true;
                    break;
                }
            }
        }
        if (matched) {
            gazeTargetLinks.put(target.getUUID(), new GazeLink(casterUuid, nowTick + 2L, nowOverworld + 2L));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDamage(LivingDamageEvent event) {
        if (event.isCanceled()) {
            return;
        }
        LivingEntity target = event.getEntity();
        if (target == null || target.level().isClientSide()) {
            return;
        }
        float amount = event.getAmount();
        if (amount <= 0.01f) {
            return;
        }
        if (DamagePopConfig.skipTargetDummy() && isTargetDummy(target)) {
            return;
        }

        DamageSource source = event.getSource();
        AttackerResolution resolved = resolveAttackerPlayer(target, source);
        ServerPlayer attacker = resolved.attacker();
        boolean critical = false;
        if (attacker != null) {
            critical = consumeCrit(attacker.getUUID(), target.getId(), target.level().getGameTime());
        }
        if (!critical && source != null && source.getDirectEntity() instanceof AbstractArrow arrow && arrow.isCritArrow()) {
            critical = true;
        }

        DamageKind kind = DamageKind.classify(source);
        double anchorX = target.getX();
        double anchorY = target.getY() + target.getBbHeight() * 0.92D;
        double anchorZ = target.getZ();

        DamagePopNetwork.S2CPopupPacket bystanderPacket = DamagePopNetwork.S2CPopupPacket.worldOnly(
            target.getId(),
            anchorX,
            anchorY,
            anchorZ,
            amount,
            (byte) kind.ordinal(),
            critical,
            false
        );

        DamagePopNetwork.S2CPopupPacket attackerPacket = null;
        if (attacker != null && attacker != target) {
            String sourceName = resolveSourceName(attacker, source, kind, resolved.fromGaze());
            String targetName = cleanName(target.getDisplayName().getString(), 36);
            attackerPacket = new DamagePopNetwork.S2CPopupPacket(
                target.getId(),
                anchorX,
                anchorY,
                anchorZ,
                amount,
                (byte) kind.ordinal(),
                critical,
                false,
                true,
                sourceName,
                targetName
            );
        }

        double maxDistSq = maxDistanceSq();
        DamagePopConfig.VisibilityMode mode = DamagePopConfig.visibilityMode();

        switch (mode) {
            case SELF_ONLY -> {
                if (attacker != null && attackerPacket != null && isInRange(attacker, target, maxDistSq)) {
                    DamagePopNetwork.sendToPlayer(attacker, attackerPacket);
                }
            }
            case ALL_PLAYERS -> {
                if (attacker != null && target.level() instanceof ServerLevel level) {
                    sendToNearbyPlayers(level, target, maxDistSq, attacker, attackerPacket, bystanderPacket);
                }
            }
            case ALL_ENTITIES -> {
                if (target.level() instanceof ServerLevel level) {
                    sendToNearbyPlayers(level, target, maxDistSq, attacker, attackerPacket, bystanderPacket);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingHeal(LivingHealEvent event) {
        if (event.isCanceled() || !DamagePopConfig.showHealing()) {
            return;
        }
        LivingEntity target = event.getEntity();
        if (!(target instanceof ServerPlayer player) || player.level().isClientSide()) {
            return;
        }
        float missing = Math.max(0.0f, player.getMaxHealth() - player.getHealth());
        float actualHeal = Math.min(event.getAmount(), missing);
        if (actualHeal < DamagePopConfig.minHealThreshold()) {
            return;
        }

        DamagePopNetwork.S2CPopupPacket packet = DamagePopNetwork.S2CPopupPacket.worldOnly(
            player.getId(),
            player.getX(),
            player.getY() + player.getBbHeight() * 0.78D,
            player.getZ(),
            actualHeal,
            (byte) DamageKind.HEAL.ordinal(),
            false,
            true
        );
        DamagePopNetwork.sendToPlayer(player, packet);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onShieldBlock(ShieldBlockEvent event) {
        if (event.isCanceled() || !DamagePopConfig.showShieldBlock()) {
            return;
        }
        LivingEntity blocker = event.getEntity();
        if (blocker == null || blocker.level().isClientSide()) {
            return;
        }
        float blocked = event.getBlockedDamage();
        if (blocked <= 0.01f) {
            return;
        }

        DamageSource source = event.getDamageSource();
        ServerPlayer attacker = resolveAttackerPlayer(blocker, source).attacker();
        double maxDistSq = maxDistanceSq();

        if (attacker != null && attacker != blocker && isInRange(attacker, blocker, maxDistSq)) {
            DamagePopNetwork.S2CPopupPacket forAttacker = DamagePopNetwork.S2CPopupPacket.worldOnly(
                blocker.getId(),
                blocker.getX(),
                blocker.getY() + blocker.getBbHeight() * 0.72D,
                blocker.getZ(),
                blocked,
                (byte) DamageKind.BLOCK.ordinal(),
                false,
                false
            );
            DamagePopNetwork.sendToPlayer(attacker, forAttacker);
        }

        if (blocker instanceof ServerPlayer blockerPlayer) {
            DamagePopNetwork.S2CPopupPacket forBlocker = DamagePopNetwork.S2CPopupPacket.worldOnly(
                blockerPlayer.getId(),
                blockerPlayer.getX(),
                blockerPlayer.getY() + blockerPlayer.getBbHeight() * 0.75D,
                blockerPlayer.getZ(),
                blocked,
                (byte) DamageKind.BLOCK.ordinal(),
                false,
                true
            );
            DamagePopNetwork.sendToPlayer(blockerPlayer, forBlocker);
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        if (player == null) {
            return;
        }
        UUID uuid = player.getUUID();
        recentCrits.keySet().removeIf(k -> k.attackerUuid.equals(uuid));
        gazeRecentCast.remove(uuid);
        gazePending.removeIf(c -> c.casterUuid.equals(uuid));
        gazeTargetLinks.entrySet().removeIf(e -> e.getKey().equals(uuid) || e.getValue().casterUuid.equals(uuid));
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        recentCrits.clear();
        gazePending.clear();
        gazeRecentCast.clear();
        gazeTargetLinks.clear();
    }

    private String resolveSourceName(ServerPlayer attacker, DamageSource source, DamageKind kind, boolean fromGaze) {
        if (fromGaze) {
            Item gazeItem = ForgeRegistries.ITEMS.getValue(GAZE_STAFF_ID);
            if (gazeItem != null) {
                String n = cleanName(gazeItem.getDescription().getString(), 40);
                if (!n.isEmpty()) {
                    return n;
                }
            }
            return "凝视法杖";
        }

        Entity direct = source != null ? source.getDirectEntity() : null;
        if (direct != null && direct != attacker) {
            CompoundTag data = direct.getPersistentData();
            String tagged = firstNonEmpty(
                data.getString("pvp_skill_name"),
                data.getString("pvp_weapon_name")
            );
            if (!tagged.isEmpty()) {
                return cleanName(tagged, 40);
            }
            if (direct.hasCustomName() && direct.getCustomName() != null) {
                String custom = cleanName(direct.getCustomName().getString(), 40);
                if (!custom.isEmpty()) {
                    return custom;
                }
            }
            if (direct instanceof AbstractArrow) {
                String rangedWeapon = findHeldRangedOrCustomWeapon(attacker);
                if (!rangedWeapon.isEmpty()) {
                    return rangedWeapon;
                }
            }
            ResourceLocation directId = ForgeRegistries.ENTITY_TYPES.getKey(direct.getType());
            if (directId != null && !"minecraft".equals(directId.getNamespace())) {
                String modEntityName = cleanName(direct.getName().getString(), 40);
                if (!modEntityName.isEmpty() && !modEntityName.contains("entity.")) {
                    return modEntityName;
                }
            }
            String held = heldWeaponName(attacker);
            if (!held.isEmpty()) {
                return held;
            }
            String directName = cleanName(direct.getName().getString(), 40);
            if (!directName.isEmpty() && !directName.contains("entity.")) {
                return directName;
            }
        }

        String held = heldWeaponName(attacker);
        if (!held.isEmpty()) {
            return held;
        }
        return "";
    }

    private static String findHeldRangedOrCustomWeapon(ServerPlayer attacker) {
        ItemStack main = attacker.getMainHandItem();
        if (isRangedOrCustomWeapon(main)) {
            return cleanName(main.getHoverName().getString(), 40);
        }
        ItemStack off = attacker.getOffhandItem();
        if (isRangedOrCustomWeapon(off)) {
            return cleanName(off.getHoverName().getString(), 40);
        }
        return heldWeaponName(attacker);
    }

    private static boolean isRangedOrCustomWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item instanceof BowItem || item instanceof CrossbowItem || item instanceof TridentItem) {
            return true;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        return id != null && !"minecraft".equals(id.getNamespace());
    }

    private static String heldWeaponName(ServerPlayer attacker) {
        ItemStack main = attacker.getMainHandItem();
        if (!main.isEmpty()) {
            return cleanName(main.getHoverName().getString(), 40);
        }
        ItemStack off = attacker.getOffhandItem();
        if (!off.isEmpty() && isRangedOrCustomWeapon(off)) {
            return cleanName(off.getHoverName().getString(), 40);
        }
        return "";
    }

    private static String firstNonEmpty(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a;
        }
        if (b != null && !b.isBlank()) {
            return b;
        }
        return "";
    }

    private static String cleanName(String raw, int maxLen) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String stripped = ChatFormatting.stripFormatting(raw);
        if (stripped == null) {
            stripped = raw;
        }
        stripped = stripped.replace('\n', ' ').replace('\r', ' ').trim();
        if (stripped.length() > maxLen) {
            return stripped.substring(0, maxLen);
        }
        return stripped;
    }

    private AttackerResolution resolveAttackerPlayer(LivingEntity target, DamageSource source) {
        if (source == null) {
            return new AttackerResolution(null, false);
        }
        Entity srcEntity = source.getEntity();
        Entity directEntity = source.getDirectEntity();

        if (srcEntity instanceof ServerPlayer sp) {
            return new AttackerResolution(sp, false);
        }

        ServerPlayer fromDirectOwner = extractOwnerPlayer(directEntity);
        if (fromDirectOwner != null) {
            return new AttackerResolution(fromDirectOwner, false);
        }

        ServerPlayer fromSrcOwner = extractOwnerPlayer(srcEntity);
        if (fromSrcOwner != null) {
            return new AttackerResolution(fromSrcOwner, false);
        }

        ServerPlayer fromDirectPdc = extractShooterFromPersistentData(target, directEntity);
        if (fromDirectPdc != null) {
            return new AttackerResolution(fromDirectPdc, false);
        }

        ServerPlayer fromSrcPdc = extractShooterFromPersistentData(target, srcEntity);
        if (fromSrcPdc != null) {
            return new AttackerResolution(fromSrcPdc, false);
        }

        if (srcEntity == null && directEntity == null && "magic".equals(source.getMsgId())) {
            ServerPlayer gaze = resolveGazeAttacker(target);
            if (gaze != null) {
                return new AttackerResolution(gaze, true);
            }
        }
        return new AttackerResolution(null, false);
    }

    private static ServerPlayer extractOwnerPlayer(Entity carrier) {
        if (carrier == null) {
            return null;
        }
        if (carrier instanceof Projectile proj && proj.getOwner() instanceof ServerPlayer sp) {
            return sp;
        }
        if (carrier instanceof OwnableEntity ownable && ownable.getOwner() instanceof ServerPlayer sp) {
            return sp;
        }
        return null;
    }

    private static ServerPlayer extractShooterFromPersistentData(LivingEntity target, Entity carrier) {
        if (carrier == null) {
            return null;
        }
        CompoundTag data = carrier.getPersistentData();
        if (!data.contains("pvp_shooter_uuid")) {
            return null;
        }
        String raw = data.getString("pvp_shooter_uuid");
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return findPlayer(target, UUID.fromString(raw));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private ServerPlayer resolveGazeAttacker(LivingEntity target) {
        long nowOverworld = overworldTime(target.level());
        pruneGaze(nowOverworld);

        long nowTick = target.level().getGameTime();
        GazeLink link = gazeTargetLinks.get(target.getUUID());
        if (link != null) {
            if (nowTick <= link.expireTick) {
                ServerPlayer caster = findPlayer(target, link.casterUuid);
                if (caster != null) {
                    return caster;
                }
            } else {
                gazeTargetLinks.remove(target.getUUID());
            }
        }

        ResourceLocation dim = target.level().dimension().location();
        for (int i = gazePending.size() - 1; i >= 0; i--) {
            GazeCast cast = gazePending.get(i);
            if (!cast.dimension.equals(dim)) {
                continue;
            }
            if (nowTick >= cast.dueTick - 3L && nowTick <= cast.dueTick + 3L) {
                double dx = target.getX() - cast.x;
                double dy = target.getY() - cast.y;
                double dz = target.getZ() - cast.z;
                double distSq = dx * dx + dy * dy + dz * dz;
                if (distSq <= 4096.0D || target instanceof Player) {
                    ServerPlayer caster = findPlayer(target, cast.casterUuid);
                    if (caster != null) {
                        return caster;
                    }
                }
            }
        }
        return null;
    }

    private static ServerPlayer findPlayer(LivingEntity context, UUID uuid) {
        MinecraftServer server = context.getServer();
        if (server == null) {
            return null;
        }
        return server.getPlayerList().getPlayer(uuid);
    }

    private boolean consumeCrit(UUID attackerUuid, int targetId, long nowTick) {
        Long tick = recentCrits.remove(new CritKey(attackerUuid, targetId));
        return tick != null && nowTick - tick <= 2L;
    }

    private void pruneCrits(long nowTick) {
        if (recentCrits.size() < 32) {
            return;
        }
        recentCrits.entrySet().removeIf(e -> nowTick - e.getValue() > 4L);
    }

    private void pruneGaze(long nowOverworld) {
        if (!gazePending.isEmpty()) {
            Iterator<GazeCast> it = gazePending.iterator();
            while (it.hasNext()) {
                if (nowOverworld > it.next().overworldExpireTick) {
                    it.remove();
                }
            }
        }
        if (!gazeRecentCast.isEmpty()) {
            gazeRecentCast.entrySet().removeIf(e -> nowOverworld > e.getValue().overworldExpireTick);
        }
        if (!gazeTargetLinks.isEmpty()) {
            gazeTargetLinks.entrySet().removeIf(e -> nowOverworld > e.getValue().overworldExpireTick);
        }
    }

    private static long overworldTime(net.minecraft.world.level.Level level) {
        MinecraftServer server = level.getServer();
        return server != null ? server.overworld().getGameTime() : level.getGameTime();
    }

    private static boolean isTargetDummy(LivingEntity entity) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        return TARGET_DUMMY_ID.equals(id);
    }

    private static double maxDistanceSq() {
        double d = DamagePopConfig.maxDistance();
        return d * d;
    }

    private static boolean isInRange(ServerPlayer viewer, Entity anchor, double maxDistSq) {
        return viewer.level() == anchor.level() && viewer.distanceToSqr(anchor) <= maxDistSq;
    }

    private static void sendToNearbyPlayers(
        ServerLevel level,
        Entity anchor,
        double maxDistSq,
        ServerPlayer attacker,
        DamagePopNetwork.S2CPopupPacket attackerPacket,
        DamagePopNetwork.S2CPopupPacket bystanderPacket
    ) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(anchor) <= maxDistSq) {
                if (attacker != null && attackerPacket != null && player == attacker) {
                    DamagePopNetwork.sendToPlayer(player, attackerPacket);
                } else {
                    DamagePopNetwork.sendToPlayer(player, bystanderPacket);
                }
            }
        }
    }
}
