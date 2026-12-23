package pvp.banquet67;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import pvp.banquet67.domain.BanquetRules;
import pvp.banquet67.domain.DomainManager;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * 与 joker / spiderman 模组的零强耦合反射桥接：
 *  - 由 joker / spiderman 的 DomainManager.activate(ServerPlayer) 通过反射调用 tryFuse / notifyPartnerReady
 *  - 同队小丑 + 蜘蛛侠在 16 格内先后开领域时，关闭旧小领域并原地融合升级为「双主共宴」
 */
public final class BanquetBridge {
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();

    private BanquetBridge() {}

    /**
     * 尝试与附近同队搭档已激活的小领域融合升级。
     *
     * @param caster    当前按下 C 技能开领域的玩家
     * @param sourceMod "joker" 或 "spiderman"
     * @return true 表示已融合升级为【双主共宴】（调用方应拦截原小领域）；false 表示正常开原小领域
     */
    public static boolean tryFuse(ServerPlayer caster, String sourceMod) {
        if (caster == null || !(caster.level() instanceof ServerLevel level)) return false;
        if (DomainManager.hasActiveDomainForCaster(caster.getUUID())) return false;

        boolean isJoker = "joker".equalsIgnoreCase(sourceMod);
        boolean isSpider = "spiderman".equalsIgnoreCase(sourceMod);
        if (!isJoker && !isSpider) return false;

        ServerPlayer bestPartner = null;
        double bestDist = Double.MAX_VALUE;
        for (ServerPlayer candidate : level.getServer().getPlayerList().getPlayers()) {
            if (candidate == caster || candidate.level() != level || !candidate.isAlive()) continue;
            if (!AllyCheck.isFriendlyPlayer(caster, candidate)) continue;
            if (DomainManager.hasActiveDomainForCaster(candidate.getUUID())) {
                LOGGER.info("BanquetBridge.tryFuse: skip partner {} (already in active banquet)", candidate.getName().getString());
                continue;
            }

            double dist = caster.position().distanceTo(candidate.position());
            boolean partnerTransformed = isJoker ? isSpidermanTransformed(candidate) : isJokerTransformed(candidate);
            boolean partnerDomainActive = isJoker ? isSpidermanDomainActive(candidate.getUUID()) : isJokerDomainActive(candidate.getUUID());
            if (BanquetRules.canFuse(true, partnerDomainActive, partnerTransformed, dist) && dist < bestDist) {
                bestDist = dist;
                bestPartner = candidate;
            } else if (partnerTransformed || partnerDomainActive) {
                LOGGER.info("BanquetBridge.tryFuse({} as {}): ally {} not eligible (partnerTransformed={}, partnerDomainActive={}, dist={})",
                        caster.getName().getString(), sourceMod, candidate.getName().getString(),
                        partnerTransformed, partnerDomainActive, String.format("%.2f", dist));
            }
        }

        if (bestPartner == null) return false;

        // 只有新领域成功创建后才清除队友的原领域；若施法者位置无安全落点，依次回退到搭档与两人中点。
        boolean started = DomainManager.activate(level,
                List.of(caster.position(), bestPartner.position(), caster.position().lerp(bestPartner.position(), 0.5D)),
                BanquetRules.DEFAULT_RADIUS,
                List.of(caster, bestPartner));
        if (started) {
            if (isJoker) removeSpidermanDomain(bestPartner.getUUID());
            else removeJokerDomain(bestPartner.getUUID());
            LOGGER.info("BanquetBridge.tryFuse: fused {} ({}) + {} into Banquet67",
                    caster.getName().getString(), sourceMod, bestPartner.getName().getString());
            Component msg = Component.literal("§d§l【双主共鸣】§f" + caster.getName().getString()
                    + " §d与 §f" + bestPartner.getName().getString() + " §d领域融合！展开【67 会员制餐厅】！");
            caster.sendSystemMessage(msg);
            bestPartner.sendSystemMessage(msg);
        } else {
            LOGGER.warn("BanquetBridge.tryFuse: fusion with {} failed in DomainManager.activate",
                    bestPartner.getName().getString());
        }
        return started;
    }

    /**
     * 当玩家成功开启普通小领域后，提醒附近 16 格内已变身另一角色的同队搭档可以按 C 共鸣融合。
     */
    public static void notifyPartnerReady(ServerPlayer caster, String sourceMod) {
        if (caster == null || !(caster.level() instanceof ServerLevel level)) return;
        boolean isJoker = "joker".equalsIgnoreCase(sourceMod);
        boolean isSpider = "spiderman".equalsIgnoreCase(sourceMod);
        if (!isJoker && !isSpider) return;

        for (ServerPlayer candidate : level.getServer().getPlayerList().getPlayers()) {
            if (candidate == caster || candidate.level() != level || !candidate.isAlive()) continue;
            if (!AllyCheck.isFriendlyPlayer(caster, candidate)) continue;
            if (caster.position().distanceTo(candidate.position()) > BanquetRules.FUSION_RANGE) continue;
            boolean partnerTransformed = isJoker ? isSpidermanTransformed(candidate) : isJokerTransformed(candidate);
            if (partnerTransformed) {
                candidate.displayClientMessage(Component.literal(
                        "§d【共鸣就绪】队友已展开领域！靠近至 16 格内按 C 即可合体升级为【双主共宴】！"), true);
            }
        }
    }

    public static boolean isEitherTransformed(Player player) {
        return isJokerTransformed(player) || isSpidermanTransformed(player);
    }

    public static boolean isJokerTransformed(Player player) {
        if (player == null || !ModList.get().isLoaded("joker")) return false;
        return invokeBool("pvp.joker.ability.JokerAbilities", "isTransformed", Player.class, player);
    }

    public static boolean isSpidermanTransformed(Player player) {
        if (player == null || !ModList.get().isLoaded("spiderman")) return false;
        return invokeBool("pvp.spiderman.ability.SpiderAbilities", "isTransformed", Player.class, player);
    }

    public static boolean isJokerDomainActive(UUID owner) {
        if (owner == null || !ModList.get().isLoaded("joker")) return false;
        return invokeBool("pvp.joker.domain.DomainManager", "isActive", UUID.class, owner);
    }

    public static boolean isSpidermanDomainActive(UUID owner) {
        if (owner == null || !ModList.get().isLoaded("spiderman")) return false;
        return invokeBool("pvp.spiderman.domain.DomainManager", "isActive", UUID.class, owner);
    }

    public static void removeJokerDomain(UUID owner) {
        if (owner == null || !ModList.get().isLoaded("joker")) return;
        invokeVoid("pvp.joker.domain.DomainManager", "remove", UUID.class, owner);
    }

    public static void removeSpidermanDomain(UUID owner) {
        if (owner == null || !ModList.get().isLoaded("spiderman")) return;
        invokeVoid("pvp.spiderman.domain.DomainManager", "remove", UUID.class, owner);
    }

    private static boolean invokeBool(String clsName, String methodName, Class<?> argType, Object arg) {
        try {
            Method m = Class.forName(clsName).getMethod(methodName, argType);
            Object r = m.invoke(null, arg);
            return Boolean.TRUE.equals(r);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOGGER.warn("BanquetBridge reflect {}#{} failed: {}", clsName, methodName, e.toString());
            return false;
        }
    }

    private static void invokeVoid(String clsName, String methodName, Class<?> argType, Object arg) {
        try {
            Method m = Class.forName(clsName).getMethod(methodName, argType);
            m.invoke(null, arg);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOGGER.warn("BanquetBridge reflect {}#{} failed: {}", clsName, methodName, e.toString());
        }
    }
}
