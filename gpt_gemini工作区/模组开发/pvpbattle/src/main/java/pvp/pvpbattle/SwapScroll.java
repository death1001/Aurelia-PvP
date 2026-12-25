package pvp.pvpbattle;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * 交换卷轴（pvpbattle:swap_scroll）：
 * 按住右键瞄准目标并滚动鼠标滚轮选择三种模式，松开右键释放（左键取消）：
 * - 0: 加入对方队伍
 * - 1: 交换对方队伍
 * - 2: 将对方加入队伍
 */
public final class SwapScroll extends Item {
    public static final int MODE_JOIN_TARGET = 0;
    public static final int MODE_SWAP_TEAMS = 1;
    public static final int MODE_PULL_TARGET = 2;
    public static final int MODE_COUNT = 3;

    public SwapScroll() {
        super(new Item.Properties().stacksTo(16));
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (user.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide) {
            boolean suppressed = Boolean.TRUE.equals(
                DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> PvpBattleClient::isSwapRightClickSuppressed)
            );
            if (suppressed) {
                return InteractionResultHolder.fail(stack);
            }
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PvpBattleClient.onStartAimingSwapScroll(hand));
        }
        user.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeCharged) {
        if (level.isClientSide && entity instanceof Player player) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PvpBattleClient.onReleaseSwapScroll(player));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable(getDescriptionId() + ".modes").withStyle(ChatFormatting.AQUA));
        tips.add(Component.translatable(getDescriptionId() + ".cancel").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static double maxRange() {
        try {
            return PvpBattleConfig.SWAP_RANGE.get();
        } catch (Throwable ignored) {
            return 24.0D;
        }
    }

    @Nullable
    public static Player aimPlayer(Player caster, double range) {
        return aimPlayer(caster, range, false);
    }

    @Nullable
    public static Player aimPlayer(Player caster, double range, boolean matchActiveFilter) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getViewVector(1.0F);
        Vec3 delta = look.scale(range);
        Vec3 end = eye.add(delta);
        HitResult wall = caster.level().clip(
            new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster)
        );
        double limit = wall.getType() == HitResult.Type.MISS
            ? range * range
            : eye.distanceToSqr(wall.getLocation());
        if (limit <= 0.000001D) return null;

        java.util.function.Predicate<net.minecraft.world.entity.Entity> filter = e ->
            e instanceof Player p && p != caster && p.isPickable()
                && !p.isSpectator() && p.isAlive() && !p.isSleeping()
                && (!matchActiveFilter || !p.isCreative());

        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
            caster,
            eye,
            end,
            caster.getBoundingBox().expandTowards(delta).inflate(1.25D),
            filter,
            limit + (wall.getType() == HitResult.Type.MISS ? 0.000001D : 0.0D)
        );
        if (hit != null && hit.getEntity() instanceof Player target) {
            return target;
        }

        // Mild aim-assist (0.25 block hitbox inflation) so moving targets at 24 blocks remain reliable
        // while strictly honoring wall occlusion.
        double bestDistSq = limit;
        Player bestTarget = null;
        for (net.minecraft.world.entity.Entity e : caster.level().getEntities(
                caster, caster.getBoundingBox().expandTowards(delta).inflate(1.5D), filter)) {
            Optional<Vec3> clip = e.getBoundingBox().inflate(0.25D).clip(eye, end);
            if (clip.isEmpty()) continue;
            double d2 = eye.distanceToSqr(clip.get());
            if (d2 >= bestDistSq) continue;
            HitResult occ = caster.level().clip(
                new ClipContext(eye, e.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster)
            );
            if (occ.getType() == HitResult.Type.BLOCK
                    && eye.distanceToSqr(occ.getLocation()) + 0.05D < eye.distanceToSqr(e.getEyePosition())) {
                continue;
            }
            bestDistSq = d2;
            bestTarget = (Player) e;
        }
        return bestTarget;
    }

    @Nullable
    private static ServerPlayer resolveHintedTarget(ServerPlayer caster, @Nullable UUID hintedId, double range) {
        if (hintedId == null || caster.server == null) return null;
        ServerPlayer candidate = caster.server.getPlayerList().getPlayer(hintedId);
        if (!BattleManager.isValidSwapTarget(caster, candidate)) return null;

        Vec3 eye = caster.getEyePosition();
        Vec3 targetCenter = candidate.getBoundingBox().getCenter();
        Vec3 toTarget = targetCenter.subtract(eye);
        double dist = toTarget.length();
        double maxDist = range + 1.5D;
        if (dist > maxDist || dist < 1.0E-4D) return null;

        double cos = caster.getLookAngle().normalize().dot(toTarget.normalize());
        if (cos < 0.94D) return null; // ~19.9 deg cone tolerance for network latency only

        HitResult occ = caster.level().clip(
            new ClipContext(eye, targetCenter, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster)
        );
        if (occ.getType() == HitResult.Type.BLOCK
                && eye.distanceToSqr(occ.getLocation()) + 0.05D < eye.distanceToSqr(targetCenter)) {
            return null;
        }
        return candidate;
    }

    static boolean executeFromPacket(ServerPlayer caster, int mode, InteractionHand hand, @Nullable UUID hintedTargetId) {
        if (caster == null || caster.server == null || hand == null) return false;
        if (mode < 0 || mode >= MODE_COUNT) return false;

        ItemStack stack = caster.getItemInHand(hand);
        if (stack.isEmpty() || !stack.is(BattleScrolls.SWAP.get())) {
            return false;
        }
        if (!BattleManager.canCastSwap(caster) || BattleScrolls.swapCooldownBlocked(caster)) {
            BattleScrolls.message(caster, "unavailable");
            return false;
        }

        double range = maxRange();
        Player aimed = aimPlayer(caster, range, BattleManager.isRunning());
        ServerPlayer target = (aimed instanceof ServerPlayer sp && BattleManager.isValidSwapTarget(caster, sp)) ? sp : null;
        if (hintedTargetId != null && (target == null || !target.getUUID().equals(hintedTargetId))) {
            ServerPlayer hinted = resolveHintedTarget(caster, hintedTargetId, range);
            if (hinted != null) {
                target = hinted;
            }
        }
        if (target == null) {
            caster.sendSystemMessage(Component.translatable("scroll.pvpbattle.swap_aim", (int) Math.round(range)));
            return false;
        }

        MinecraftServer server = caster.server;
        int casterTeam = BattleManager.teamIndexOf(caster);
        int targetTeam = BattleManager.teamIndexOf(target);

        if (casterTeam > 0 && casterTeam == targetTeam) {
            BattleScrolls.message(caster, "swap_same_team");
            return false;
        }

        Map<ServerPlayer, Integer> changes = new LinkedHashMap<>();
        String broadcastMsg;
        String casterTitleSub;
        String targetTitleSub;

        String casterName = caster.getName().getString();
        String targetName = target.getName().getString();

        switch (mode) {
            case MODE_JOIN_TARGET -> {
                if (targetTeam >= 1 && targetTeam <= 4) {
                    if (!BattleManager.canJoinTeamBySwap(server, targetTeam, caster)) {
                        caster.sendSystemMessage(Component.translatable(
                            "scroll.pvpbattle.swap_team_full",
                            Math.max(1, PvpBattleConfig.MAX_PLAYERS_PER_TEAM.get())
                        ));
                        return false;
                    }
                    changes.put(caster, targetTeam);
                    String teamLabel = LobbyTeamManager.formattedTeamName(targetTeam);
                    broadcastMsg = "§d✦ [交换卷轴] §e" + casterName + " §f加入了 §e" + targetName + " §f所在的 " + teamLabel + "§f！";
                    casterTitleSub = "§f你已加入 " + teamLabel;
                    targetTitleSub = "§e" + casterName + " §f已加入你的 " + teamLabel;
                } else {
                    int newTeam = BattleManager.pickBestTeamForNewPair(server, casterTeam);
                    if (newTeam <= 0) {
                        BattleScrolls.message(caster, "swap_no_empty_team");
                        return false;
                    }
                    changes.put(caster, newTeam);
                    changes.put(target, newTeam);
                    String teamLabel = LobbyTeamManager.formattedTeamName(newTeam);
                    broadcastMsg = "§d✦ [交换卷轴] §e" + casterName + " §f选择加入自由人 §e" + targetName + "§f，双方结伴组成 " + teamLabel + "§f！";
                    casterTitleSub = "§f你与 §e" + targetName + " §f共同组成 " + teamLabel;
                    targetTitleSub = "§e" + casterName + " §f与你结伴组成 " + teamLabel;
                }
            }
            case MODE_SWAP_TEAMS -> {
                if (casterTeam == 0 && targetTeam == 0) {
                    BattleScrolls.message(caster, "swap_both_solo");
                    return false;
                }
                changes.put(caster, targetTeam);
                changes.put(target, casterTeam);
                String oldCasterLabel = LobbyTeamManager.formattedTeamName(casterTeam);
                String oldTargetLabel = LobbyTeamManager.formattedTeamName(targetTeam);
                broadcastMsg = "§d✦ [交换卷轴] §e" + casterName + "§7(" + oldCasterLabel + "§7) §f与 §e" + targetName + "§7(" + oldTargetLabel + "§7) §f互换了小队！";
                casterTitleSub = "§f已与 §e" + targetName + " §f互换，现属 " + oldTargetLabel;
                targetTitleSub = "§f已与 §e" + casterName + " §f互换，现属 " + oldCasterLabel;
            }
            case MODE_PULL_TARGET -> {
                if (casterTeam >= 1 && casterTeam <= 4) {
                    if (!BattleManager.canJoinTeamBySwap(server, casterTeam, target)) {
                        caster.sendSystemMessage(Component.translatable(
                            "scroll.pvpbattle.swap_team_full",
                            Math.max(1, PvpBattleConfig.MAX_PLAYERS_PER_TEAM.get())
                        ));
                        return false;
                    }
                    changes.put(target, casterTeam);
                    String teamLabel = LobbyTeamManager.formattedTeamName(casterTeam);
                    broadcastMsg = "§d✦ [交换卷轴] §e" + casterName + " §f将 §e" + targetName + " §f拉入了 " + teamLabel + "§f！";
                    casterTitleSub = "§f已将 §e" + targetName + " §f拉入 " + teamLabel;
                    targetTitleSub = "§f你已被 §e" + casterName + " §f拉入 " + teamLabel;
                } else {
                    int newTeam = BattleManager.pickBestTeamForNewPair(server, targetTeam);
                    if (newTeam <= 0) {
                        BattleScrolls.message(caster, "swap_no_empty_team");
                        return false;
                    }
                    changes.put(caster, newTeam);
                    changes.put(target, newTeam);
                    String teamLabel = LobbyTeamManager.formattedTeamName(newTeam);
                    broadcastMsg = "§d✦ [交换卷轴] §e" + casterName + " §f将 §e" + targetName + " §f拉入己方，共同组成 " + teamLabel + "§f！";
                    casterTitleSub = "§f已将 §e" + targetName + " §f拉入新组建的 " + teamLabel;
                    targetTitleSub = "§f你已被 §e" + casterName + " §f拉入 " + teamLabel;
                }
            }
            default -> {
                return false;
            }
        }

        final ServerPlayer finalTarget = target;
        final String finalBroadcast = broadcastMsg;
        final String finalCasterSub = casterTitleSub;
        final String finalTargetSub = targetTitleSub;

        return ScrollRules.commit(() -> {
            BattleManager.applySwapTeamChanges(server, changes);
            spawnSwapFeedback(caster);
            spawnSwapFeedback(finalTarget);
            BattleManager.sendTitle(caster, "§d✦ 阵营变换 ✦", finalCasterSub);
            BattleManager.sendTitle(finalTarget, "§d✦ 阵营变换 ✦", finalTargetSub);
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                sp.sendSystemMessage(Component.literal(finalBroadcast));
                if (sp != caster && sp != finalTarget) {
                    sp.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 1.15F);
                }
            }
            return true;
        }, () -> BattleScrolls.chargeSwap(caster, stack));
    }

    private static void spawnSwapFeedback(ServerPlayer sp) {
        ServerLevel level = sp.serverLevel();
        level.playSound(null, sp.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9F, 1.25F);
        level.playSound(null, sp.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.35F);
        level.sendParticles(ParticleTypes.PORTAL, sp.getX(), sp.getY() + 1.0D, sp.getZ(), 32, 0.45D, 0.8D, 0.45D, 0.25D);
        level.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1.0D, sp.getZ(), 18, 0.45D, 0.75D, 0.45D, 0.08D);
        level.sendParticles(ParticleTypes.ENCHANT, sp.getX(), sp.getY() + 1.2D, sp.getZ(), 24, 0.5D, 0.6D, 0.5D, 0.4D);
    }
}
