package pvp.captainamerica.ability;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsAPI.OverrideLoadout;
import pvp.classskills.ClassSkillsAPI.OverrideSlot;
import pvp.captainamerica.AllyCheck;
import pvp.captainamerica.CaptainAmericaMod;
import pvp.captainamerica.item.CaptainAmericaArmor;
import pvp.captainamerica.network.AbilityStatePacket;
import pvp.captainamerica.network.ModPackets;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 美国队长变身状态与 ClassSkillsAPI V/B/R 身体技接管；壁垒护盾窗口统一由服务端维护。 */
@Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID)
public final class CaptainAmericaAbilities {
    private static final Set<UUID> TRANSFORMED = new HashSet<>();
    private static final Map<UUID, UUID> SESSIONS = new HashMap<>();
    /** 壁垒护盾（X）结束的游戏时间：2 秒屏障挡弹幕 + 友军爆炸/坠落减伤。 */
    private static final Map<UUID, Long> WALL_UNTIL = new HashMap<>();
    private static final Map<UUID, net.minecraft.world.phys.Vec3> WALL_CENTER = new HashMap<>();
    public static final double WALL_RADIUS = 6.0D;

    private CaptainAmericaAbilities() {}

    public static void activateTransformed(ServerPlayer p, UUID token) {
        TRANSFORMED.add(p.getUUID());
        SESSIONS.put(p.getUUID(), token);
        syncClassSkills(p);
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                new AbilityStatePacket(p.getUUID(), true));
        pvp.captainamerica.network.ShieldCooldownPacket.send(p);
    }

    public static void cancelActiveSkills(ServerPlayer p) {
        if (WALL_UNTIL.remove(p.getUUID())!=null) CaptainAmericaFx.playWallStop(p);
        WALL_CENTER.remove(p.getUUID());
        BodySkills.cancelParry(p);
    }
    public static void deactivateTransformed(ServerPlayer p) {
        boolean had = TRANSFORMED.remove(p.getUUID());
        SESSIONS.remove(p.getUUID());
        WALL_UNTIL.remove(p.getUUID());
        WALL_CENTER.remove(p.getUUID());
        BodySkills.clear(p);
        if (had) {
            CaptainAmericaFx.clearOwner(p);
            ClassSkillsAPI.clearOverride(p, CaptainAmericaMod.MODID);
            ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                    new AbilityStatePacket(p.getUUID(), false));
        }
    }

    public static UUID getSessionToken(ServerPlayer p) {
        return SESSIONS.get(p.getUUID());
    }

    public static boolean isTransformed(net.minecraft.world.entity.player.Player p) {
        return TRANSFORMED.contains(p.getUUID());
    }

    public static void syncClassSkills(ServerPlayer p) {
        long now = p.level().getGameTime();
        ClassSkillsAPI.setOverride(p, new OverrideLoadout(CaptainAmericaMod.MODID, List.of(
                new OverrideSlot("captainamerica:rush", "奔袭擒抱", "captainamerica:textures/gui/rush.png",
                        (int) SkillCooldowns.remaining(p, "rush", now), SkillCooldowns.RUSH_TICKS),
                new OverrideSlot("captainamerica:parry", "格斗卸力", "captainamerica:textures/gui/parry.png",
                        (int) SkillCooldowns.remaining(p, "parry", now), SkillCooldowns.PARRY_TICKS),
                new OverrideSlot("captainamerica:rally", "集结号令", "captainamerica:textures/gui/rally.png",
                        (int) SkillCooldowns.remaining(p, "rally", now), SkillCooldowns.RALLY_TICKS)
        ), CaptainAmericaAbilities::castSlot));
    }

    private static void castSlot(ServerPlayer p, int slot) {
        UUID token = SESSIONS.get(p.getUUID());
        if (!CaptainAmericaArmor.valid(p, token)) {
            CaptainAmericaArmor.stop(p);
            return;
        }
        String action = switch (slot) {
            case 0 -> "rush";
            case 1 -> "parry";
            case 2 -> "rally";
            default -> "";
        };
        if (action.isEmpty()) return;
        BodySkills.execute(p, action);
        syncClassSkills(p);
    }

    /** 兼容旧调用（GameTest / LifecycleCleanup）。 */
    public static void setTransformed(ServerPlayer p, boolean on) {
        if (on) {
            if (isTransformed(p) || !ClassSkillsAPI.canActivateForm(p, "captainamerica")) return;
            UUID token = UUID.randomUUID();
            SESSIONS.put(p.getUUID(), token);
            CaptainAmericaArmor.equipFull(p);
            activateTransformed(p, token);
        } else {
            CaptainAmericaArmor.stop(p);
        }
    }

    public static void setWall(ServerPlayer p, int ticks) {
        WALL_UNTIL.put(p.getUUID(), p.level().getGameTime() + ticks);
        WALL_CENTER.put(p.getUUID(), p.position());
        CaptainAmericaFx.playWallStart(p.serverLevel(), p, p.position(), WALL_RADIUS, ticks);
    }

    public static boolean isWallActive(ServerPlayer p) {
        Long until = WALL_UNTIL.get(p.getUUID());
        return until != null && p.level().getGameTime() < until;
    }

    /** 目标是否处于任一活跃壁垒保护范围内且为施法者友方。 */
    public static boolean wallProtects(net.minecraft.world.entity.LivingEntity target) {
        return findWallCenter(target) != null;
    }

    /** 查找正在保护 target 的活跃壁垒中心点，供格挡涟漪精准贴合在半球壳上。 */
    @javax.annotation.Nullable
    public static net.minecraft.world.phys.Vec3 findWallCenter(net.minecraft.world.entity.LivingEntity target) {
        var p=findWallOwner(target); return p==null?null:WALL_CENTER.get(p.getUUID());
    }
    public static ServerPlayer findWallOwner(net.minecraft.world.entity.LivingEntity target){
        for (Map.Entry<UUID, Long> e : WALL_UNTIL.entrySet()) {
            if (e.getValue() <= target.level().getGameTime()) continue;
            var caster = target.level() instanceof net.minecraft.server.level.ServerLevel sl
                    ? sl.getServer().getPlayerList().getPlayer(e.getKey()) : null;
            var center = WALL_CENTER.get(e.getKey());
            if (caster == null || center == null || caster.level() != target.level()) continue;
            if (center.distanceToSqr(target.position()) <= WALL_RADIUS * WALL_RADIUS
                    && AllyCheck.isFriendly(caster, target)) return caster;
        }
        return null;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent evt) {
        if (evt.phase != TickEvent.Phase.END || evt.player.level().isClientSide) return;
        if (!(evt.player instanceof ServerPlayer p) || !isTransformed(p)) return;
        UUID token = SESSIONS.get(p.getUUID());
        if (!CaptainAmericaArmor.valid(p, token)) {
            CaptainAmericaArmor.stop(p);
            return;
        }
        Long wall = WALL_UNTIL.get(p.getUUID());
        if (wall != null) {
            long now = p.level().getGameTime();
            if (now >= wall) {
                WALL_UNTIL.remove(p.getUUID());
                WALL_CENTER.remove(p.getUUID());
                CaptainAmericaFx.playWallStop(p);
            } else {
                var center = WALL_CENTER.get(p.getUUID());
                if (center != null) {
                    CaptainAmericaFx.tickWallBarrier(p.serverLevel(), center, WALL_RADIUS, now);
                }
            }
        }
    }
}
