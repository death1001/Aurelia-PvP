package pvp.spiderman.ability;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import pvp.spiderman.network.FxPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsAPI.OverrideLoadout;
import pvp.classskills.ClassSkillsAPI.OverrideSlot;
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.domain.DomainManager;
import pvp.spiderman.item.SpiderArmor;
import pvp.spiderman.network.AbilityStatePacket;
import pvp.spiderman.network.ModPackets;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 玩家变身后的真实能力系统（作用在玩家本体；变身时强制穿上全套蜘蛛侠战甲）。
 *  - 爬墙：朝真实墙面按移动键时攀爬，离开墙面、潜行或受控即解除
 *  - 超级跳：根据移动方向弹射；空中再次起跳消耗轻功资源，贴墙时向外蹬射
 * 所有能力只在“已变身”状态生效。
 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID)
public final class SpiderAbilities {

    private static final Set<UUID> TRANSFORMED = new HashSet<>();
    private static final Map<UUID, UUID> SESSIONS = new HashMap<>();
    /** 空中超级跳已用次数：最多 2 下（含起跳那一下），落地清零。 */
    public static final int MAX_JUMPS = 2;

    private static final String CD_SLOW = "spiderman_cd_slow";
    private static final String CD_PULL = "spiderman_cd_pull";
    private static final String CD_DOMAIN = "spiderman_cd_domain";


    private SpiderAbilities() {}

    // ---------- 变身状态（接入 ClassSkillsAPI 标准覆盖）----------
    public static void activateTransformed(ServerPlayer p, UUID token) {
        if (TRANSFORMED.add(p.getUUID())) FxPacket.send(p, FxPacket.WEAVE, 0);
        SESSIONS.put(p.getUUID(), token);
        syncClassSkills(p);
        ModPackets.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p),
                new AbilityStatePacket(p.getUUID(), true));
    }

    public static void deactivateTransformed(ServerPlayer p) {
        boolean had = TRANSFORMED.remove(p.getUUID());
        SESSIONS.remove(p.getUUID());
        GRIPS.remove(p.getUUID());
        DomainManager.remove(p.getUUID());
        if (had) {
            FxPacket.send(p, FxPacket.RELEASE, 0);
            ClassSkillsAPI.clearOverride(p, SpidermanMod.MODID);
            ModPackets.CHANNEL.send(
                    net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p),
                    new AbilityStatePacket(p.getUUID(), false));
        }
    }

    public static UUID getSessionToken(Player p) {
        return SESSIONS.get(p.getUUID());
    }

    public static void syncClassSkills(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        int remSlow = (int) Math.max(0, p.getPersistentData().getLong(CD_SLOW) - now);
        int remPull = (int) Math.max(0, p.getPersistentData().getLong(CD_PULL) - now);
        int remDomain = (int) Math.max(0, p.getPersistentData().getLong(CD_DOMAIN) - now);
        ClassSkillsAPI.setOverride(p, new OverrideLoadout(SpidermanMod.MODID, List.of(
                new OverrideSlot("spiderman:web_slow", "蛛网缠身", "spiderman:textures/gui/skill_z.png", remSlow, SkillCooldowns.SLOW_TICKS),
                new OverrideSlot("spiderman:web_pull", "蛛丝突袭", "spiderman:textures/gui/skill_x.png", remPull, SkillCooldowns.PULL_TICKS),
                new OverrideSlot("spiderman:domain", "辣条领域", "spiderman:textures/gui/skill_c.png", remDomain, SkillCooldowns.DOMAIN_TICKS)
        ), SpiderAbilities::castSlot));
    }

    private static void castSlot(ServerPlayer p, int slot) {
        if(slot==1&&!SpiderMotionGate.allowed(p))return;
        UUID token = SESSIONS.get(p.getUUID());
        if (!SpiderArmor.valid(p, token)) {
            SpiderArmor.stop(p);
            return;
        }
        String action = switch (slot) { case 0 -> "slow"; case 1 -> "pull"; case 2 -> "domain"; default -> null; };
        if (action == null) return;
        SkillActions.execute(p, action);
        syncClassSkills(p);
    }

    /** 兼容旧调用（如 GameTest / LifecycleCleanup）。 */
    public static void setTransformed(ServerPlayer p, boolean on) {
        if (on) {
            if (isTransformed(p) || !ClassSkillsAPI.canActivateForm(p, "spiderman")) return;
            UUID token = UUID.randomUUID();
            SESSIONS.put(p.getUUID(), token);
            SpiderArmor.equipFull(p);
            activateTransformed(p, token);
        } else {
            SpiderArmor.stop(p);
        }
    }

    public static boolean isTransformed(Player p) {
        return TRANSFORMED.contains(p.getUUID());
    }

    // ----- Voluntary wall contact & directional launch. Physics has no global tick scan. -----
    private static final Map<UUID, Grip> GRIPS = new HashMap<>();
    private static final class Grip {
        int f,l; long expires=Long.MIN_VALUE, lastJump=Long.MIN_VALUE, nextKick=Long.MIN_VALUE, nextPulse=Long.MIN_VALUE;
        boolean climbing;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level;
        Grip(ServerPlayer p){level=p.level().dimension();}
    }
    private static Grip grip(ServerPlayer p){
        Grip g=GRIPS.get(p.getUUID());
        if(g==null || !g.level.equals(p.level().dimension())){
            g=new Grip(p);GRIPS.put(p.getUUID(),g);
        }
        return g;
    }
    public static void motionInput(ServerPlayer p,int act,int f,int l){
        if(!SpiderTravel.valid(act,f,l) || !isTransformed(p))return;
        if(act==SpiderTravel.RELEASE){
            Grip g=GRIPS.get(p.getUUID());if(g!=null){g.expires=Long.MIN_VALUE;g.climbing=false;}return;
        }
        if(act==SpiderTravel.AIR || act==SpiderTravel.GROUND){superJump(p,act==SpiderTravel.GROUND,f,l);return;}
        if(!SpiderArmor.valid(p,SESSIONS.get(p.getUUID())) || !SpiderMotionGate.allowed(p))return;
        Grip g=grip(p);long t=p.serverLevel().getGameTime();
        if(t<g.nextKick)return;
        // A lease is only an intent. Fresh geometry, headroom, hard control and angle are checked each tick.
        g.f=f;g.l=l;g.expires=t+SpiderTravel.LEASE;
    }
    public static void superJump(ServerPlayer p,boolean groundIntent){
        superJump(p,groundIntent,0,0);
    }
    public static void superJump(ServerPlayer p,boolean groundIntent,int forward,int left){
        if(!SpiderTravel.valid(groundIntent?SpiderTravel.GROUND:SpiderTravel.AIR,forward,left)
                || !isTransformed(p) || !SpiderArmor.valid(p,SESSIONS.get(p.getUUID())) || !SpiderMotionGate.allowed(p))return;
        long t=p.serverLevel().getGameTime();Grip g=grip(p);
        if(t==g.lastJump || SpiderWall.overhead(p))return;
        g.lastJump=t;
        SpiderTravel.Axis aim=SpiderTravel.wish(p.getYRot(),forward,left);
        SpiderTravel.Axis wall=!groundIntent && !p.onGround()?SpiderTravel.wall(SpiderWall.contacts(p),aim,false):null;
        if (groundIntent) {
            if (!pvp.Qinggong.tryStartGroundJump(p)) return;
        } else {
            if (!pvp.Qinggong.trySpendExtraJump(p, MAX_JUMPS-1)) return;
        }
        Vec3 old=p.getDeltaMovement();
        var v=SpiderTravel.launch(groundIntent,aim,wall,old.x,old.z);
        pvp.Qinggong.applyEnhancedJump(p,new Vec3(v.x(),v.y(),v.z()));
        g.climbing=false;g.expires=Long.MIN_VALUE;
        if(wall!=null)g.nextKick=t+SpiderTravel.KICK_LOCK;
        drawBurst(p);FxPacket.send(p,wall!=null?FxPacket.WALL_KICK:FxPacket.JUMP,groundIntent?0:1);
    }
    private static void updateGrip(ServerPlayer p){
        Grip g=GRIPS.get(p.getUUID());
        if(g==null)return;
        if(!g.level.equals(p.level().dimension())){GRIPS.remove(p.getUUID());return;}
        long t=p.serverLevel().getGameTime();
        if(t>=g.expires || t<g.nextKick || p.onGround() || !SpiderMotionGate.allowed(p)){
            g.climbing=false;g.expires=Long.MIN_VALUE;return;
        }
        SpiderTravel.Axis wish=SpiderTravel.wish(p.getYRot(),g.f,g.l);
        SpiderTravel.Axis wall=SpiderTravel.wall(SpiderWall.contacts(p),wish,true);
        if(wall==null || SpiderWall.overhead(p)){g.climbing=false;g.expires=Long.MIN_VALUE;return;}
        if(!g.climbing){g.climbing=true;g.nextPulse=t;FxPacket.send(p,FxPacket.CLIMB,0);}
        if(t<g.nextPulse)return;g.nextPulse=t+3;
        // Pulse, not a position lock. Vanilla collision resolves every step; stairs/ledges/ceilings
        // go back to ordinary physics, and no client may start this in empty air.
        if(g.lastJump!=Long.MIN_VALUE && t-g.lastJump<4)return;
        double dot=wish.x()*wall.x()+wish.z()*wall.z();
        double tangentX=(wish.x()-dot*wall.x())*.14,tangentZ=(wish.z()-dot*wall.z())*.14;
        p.setDeltaMovement(tangentX-wall.x()*.035,.31,tangentZ-wall.z()*.035);
        p.hasImpulse=true;p.hurtMarked=true;p.resetFallDistance();
    }


    // ---------- 变身期间免疫摔落伤害（配合超级跳/爬墙）----------
    @SubscribeEvent
    public static void onLivingFall(net.minecraftforge.event.entity.living.LivingFallEvent evt) {
        if (!(evt.getEntity() instanceof Player p)) return;
        if (p.level().isClientSide || !isTransformed(p)) return;
        if (evt.getDistance() > 2 && p instanceof ServerPlayer sp) FxPacket.send(sp, FxPacket.LAND, (int)Math.min(12, evt.getDistance()));
        evt.setDistance(0.0F);
        evt.setDamageMultiplier(0.0F);
        evt.setCanceled(true);
    }

    // ---------- 每 tick 物理 ----------
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent evt) {
        if (evt.phase != TickEvent.Phase.END) return;
        Player p = evt.player;
        if (p.level().isClientSide || !isTransformed(p)) return;
        ServerPlayer sp = (ServerPlayer) p;
        UUID token = SESSIONS.get(sp.getUUID());
        if (!SpiderArmor.valid(sp, token)) {
            SpiderArmor.stop(sp);
            return;
        }

        updateGrip(sp);
    }

    private static void drawBurst(ServerPlayer p) {
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.CLOUD,
                p.getX(), p.getY(), p.getZ(), 12, 0.4, 0.1, 0.4, 0.02);
    }

    /** End the active movement lease without affecting cooldowns, equipment or a released projectile. */
    public static void cancelActiveSkills(ServerPlayer p) { GRIPS.remove(p.getUUID()); }
}
