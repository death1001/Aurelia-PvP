package pvp.spiderman.domain;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;
import pvp.spiderman.ability.WebCombat;
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.network.DomainSyncPacket;
import pvp.spiderman.network.ModPackets;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** R：30s 随行领域；每名合法敌人每秒受2点魔法伤害。虚拟口粮只在本领域内有效。 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID)
public final class DomainManager {

    public static final int DURATION_TICKS = 30 * 20;   // 30 秒
    public static final double RADIUS = 18.0D;          // 圆形屏障半径（扩大后）
    public static final int LATIAO_GIVEN = 16;
    public static final int EFFECT_TICKS = 3 * 20;      // 3 秒
    public static final String HINT = "辣条领域 · 按住潜行约1秒吃一份辣条，免领域伤害3秒";

    private static final Map<UUID, Domain> ACTIVE = new LinkedHashMap<>();

    private static final class Domain {
        final UUID owner;
        final int ownerEntityId;
        final ServerLevel level;
        final Map<UUID,Integer> portions=new HashMap<>(), chew=new HashMap<>(), shields=new HashMap<>();
        final Set<UUID> present=new HashSet<>();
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
        if (!WebCombat.active(p) || !(p.level() instanceof ServerLevel level)) return;
        if (ACTIVE.containsKey(p.getUUID())) {
            p.displayClientMessage(Component.literal("§c领域仍在维持中。"), true);
            return;
        }
        // 可选联动 banquet67：若附近 16 格内有同队小丑已展开领域，直接融合升级为【双主共宴】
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
                    .getMethod("tryFuse", ServerPlayer.class, String.class).invoke(null, p, "spiderman"));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Spiderman: BanquetBridge.tryFuse failed", e);
            return false;
        }
    }

    private static void notifyBanquetPartner(ServerPlayer p) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("banquet67")) return;
        try {
            Class.forName("pvp.banquet67.BanquetBridge")
                    .getMethod("notifyPartnerReady", ServerPlayer.class, String.class).invoke(null, p, "spiderman");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Spiderman: BanquetBridge.notifyPartnerReady failed", e);
        }
    }

    public static void remove(UUID owner) {
        WebCombat.clear(owner);
        for(Domain d:ACTIVE.values()){d.chew.remove(owner);d.shields.remove(owner);d.present.remove(owner);}
        Domain removed = ACTIVE.remove(owner);
        if (removed != null) {
            broadcastStop(removed);
        }
    }

    public static void clearAll() {
        WebCombat.clearAll();
        pvp.spiderman.ability.SkillCooldowns.clearAll();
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

    /** Virtual rations live only in this cast. Full inventories and item entities are not touched. */
    private static void grantAndHint(Domain d) {
        ServerPlayer owner=d.level.getServer().getPlayerList().getPlayer(d.owner);
        if(owner==null||owner.level()!=d.level)return;
        Vec3 c=owner.position();
        var area=new AABB(c.x-RADIUS,c.y-4,c.z-RADIUS,c.x+RADIUS,c.y+4,c.z+RADIUS);
        Set<UUID> inside=new HashSet<>();
        for(ServerPlayer p:d.level.getEntitiesOfClass(ServerPlayer.class,area)){
            if(!WebCombat.enemy(owner,p)||!inside(c,p.position()))continue;
            UUID id=p.getUUID(); inside.add(id);
            boolean first=!d.portions.containsKey(id);
            int left=d.portions.computeIfAbsent(id,k->LATIAO_GIVEN);
            boolean enters=d.present.add(id);
            if(first)p.sendSystemMessage(Component.literal("§c"+HINT+"（虚拟口粮，不占背包）"));
            int count=d.chew.getOrDefault(id,0);
            count=pvp.spiderman.ability.WebRules.chew(count,p.isShiftKeyDown(),protection(d,p)>0,left,enters);
            if(count>=pvp.spiderman.ability.WebRules.RATION_CHEW){
                count=0; left--;d.portions.put(id,left);
                d.shields.put(id,d.remaining-EFFECT_TICKS);
                d.level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.GENERIC_EAT,
                        net.minecraft.sounds.SoundSource.PLAYERS,.65f,1.1f);
            }
            if(count>0)d.chew.put(id,count); else d.chew.remove(id);
            if(enters || d.remaining%20==0){
                int shield=protection(d,p);
                String status=shield<=0?(count==0?"按住潜行吃辣条":"正在吃辣条…"):
                        "领域免伤 "+((shield+19)/20)+"秒";
                p.displayClientMessage(Component.literal("§c辣条领域 "+((d.remaining+19)/20)+"秒 §7| §e"+status+" §7| 剩"+left+"份"),true);
            }
        }
        d.present.retainAll(inside);
        d.chew.keySet().retainAll(inside);
        d.shields.keySet().retainAll(inside);
    }
    private static int protection(Domain d,LivingEntity e){
        var actual=e.getEffect(SpidermanMod.LATIAO_EFFECT.get());
        int virtual=d==null?0:Math.max(0,d.remaining-d.shields.getOrDefault(e.getUUID(),d.remaining));
        return Math.max(virtual,actual==null?0:actual.getDuration());
    }
    private static boolean inside(Vec3 a,Vec3 b) {
        return pvp.spiderman.ability.WebRules.inRadius(a.x-b.x,a.y-b.y,a.z-b.z,RADIUS);
    }
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (ServerLifecycleHooks.getCurrentServer() == null) return;
        if(ServerLifecycleHooks.getCurrentServer().getTickCount()%20==0)WebCombat.expire(ServerLifecycleHooks.getCurrentServer().overworld().getGameTime());
        if (ACTIVE.isEmpty()) return;

        // Damage listeners may remove another caster on death; iterate a bounded snapshot.
        for (Domain d:new ArrayList<>(ACTIVE.values())) {
            if(ACTIVE.get(d.owner)!=d)continue;
            d.remaining--;
            if (d.remaining <= 0) {
                ServerPlayer owner = d.level.getServer().getPlayerList().getPlayer(d.owner);
                if (owner != null) owner.sendSystemMessage(Component.literal("§b领域已消散。"));
                ACTIVE.remove(d.owner,d);
                broadcastStop(d);
                continue;
            }
            ServerPlayer owner = d.level.getServer().getPlayerList().getPlayer(d.owner);
            if (owner == null || owner.level() != d.level || !WebCombat.active(owner)) {
                ACTIVE.remove(d.owner,d);
                broadcastStop(d);
                continue;
            }
            Vec3 center = owner.position();
            if (d.remaining % 5 == 0) grantAndHint(d);
            if (d.remaining % 20 == 0) applyDomainDamage(d.level, center, owner);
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
     * 领域每秒结算：施法者本人、自己的随从（驯服宠物/蜘蛛侠影子）与队友不受影响；
     * 其余领域内未持滚木辣条效果的生物走标准伤害事件扣 1 颗心（2 点），对齐整合包 PvP 伤害统计与飘字体系。
     * 拥有滚木辣条效果仅免疫领域本身伤害，不影响其他玩家的正常武器/技能伤害。
     */
    public static void applyDomainDamage(ServerLevel level, Vec3 center, ServerPlayer caster) {
        AABB box = new AABB(center.x - RADIUS, center.y - 4, center.z - RADIUS,
                center.x + RADIUS, center.y + 4, center.z + RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!WebCombat.enemy(caster,e) || !inside(center,e.position())) continue;
            if (protection(ACTIVE.get(caster.getUUID()),e)>0) continue; // 仅免疫本领域伤害
            var pd = caster.getPersistentData();
            net.minecraft.nbt.Tag prevCat = pd.get("pvp_skill_damage_cat");
            if (prevCat != null) prevCat = prevCat.copy();
            pd.putString("pvp_skill_damage_cat", "none");

            try {
                e.hurt(level.damageSources().indirectMagic(caster, caster), 2.0F);
            } finally {
                if (prevCat == null) pd.remove("pvp_skill_damage_cat");
                else pd.put("pvp_skill_damage_cat", prevCat);
            }

        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level) {
            var living = event.getEntity();
            level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount(), () -> {
                if(event.isCanceled() || !living.isDeadOrDying()) return;
                if(living instanceof ServerPlayer sp) remove(sp.getUUID()); else WebCombat.clear(living.getUUID());
            }));
        }
    }

    @SubscribeEvent
    public static void onServerStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        ACTIVE.clear();
        WebCombat.clearAll();
        pvp.spiderman.ability.SkillCooldowns.clearAll();
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) remove(sp.getUUID());
    }
}
