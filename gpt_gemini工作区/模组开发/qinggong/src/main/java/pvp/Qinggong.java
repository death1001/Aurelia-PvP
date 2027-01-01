package pvp;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import java.util.*;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.ModList;

@Mod("qinggong")
public final class Qinggong {
    // 调参区。单位为格/tick。Y 只写一次，后续完全由游戏处理。
    record Profile(double speed, double lift, int ticks, double retain) {}
    static final Profile BASE = new Profile(.865, 1.01, 24, .993);
    static final Profile PLUS = new Profile(1.10, 1.265, 30, .993);
    static final double AIR_DRAG = .91;
    static final int GAP = 3, RING = 24, TRAIL_INTERVAL = 2;
    static final String BASIC="pvp_parabolic_jump", BOOST=BASIC+"_plus",
        THIRD="pvp_triple_jump", SAFE="pvp_no_fall_damage";
    static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(
        new ResourceLocation("qinggong","jump"),()->"2","2"::equals,"2"::equals);
    record Request(float yaw) {}
    record Launch(float yaw,boolean plus) {}
    record EnhancedLaunch(double x,double y,double z) {}
    record JumpFx(int entityId,float x,float y,float z,boolean eagle,int trailTicks) {}
    static Profile profile(boolean plus){ return plus ? PLUS : BASE; }
    static Vec3 velocity(float yaw,Profile f){
        double a=Math.toRadians(yaw);
        return new Vec3(-Math.sin(a)*f.speed,f.lift,Math.cos(a)*f.speed);
    }
    static class Flight {
        int trail;
        boolean softLanding;
        int groundGrace;
    }
    private final Map<ServerPlayer,Flight> flights=new WeakHashMap<>();

    /** One server-authoritative air-jump cost/budget. Other source mods call this before launching. */
    public static final float AIR_JUMP_STAMINA = 4.0f;
    private static final String AIR_USED = "qinggong:air_used", AIR_NEXT = "qinggong:air_next",
        GROUND_USED = "qinggong:ground_used", GROUND_LEFT = "qinggong:ground_left";

    private static long now(ServerPlayer p) { return p.server.overworld().getGameTime(); }
    static boolean supported(Player p) {
        return p.onGround() && !p.level().noCollision(p, p.getBoundingBox().move(0, -.08, 0));
    }
    private record GroundWindow(long t, double x, double y, double z) {}
    private static final Map<ServerPlayer,GroundWindow> GROUNDS = new WeakHashMap<>();
    private static boolean recentlyGrounded(ServerPlayer p) {
        GroundWindow g=GROUNDS.get(p);
        if(g==null || now(p)-g.t<0 || now(p)-g.t>3 || used(p)>0) return false;
        return p.getY()>=g.y-.08 && p.getY()<=g.y+1.05 &&
            Math.hypot(p.getX()-g.x,p.getZ()-g.z)<1.2;
    }
    static int used(ServerPlayer p) { return Math.max(0, p.getPersistentData().getInt(AIR_USED)); }
    static void resetAir(ServerPlayer p) {
        p.getPersistentData().remove(AIR_USED);
        p.getPersistentData().remove(AIR_NEXT);
        p.getPersistentData().remove(GROUND_USED); p.getPersistentData().remove(GROUND_LEFT);
    }
    /** Enhanced ground jumps remain free and do not spend stamina here. */
    public static boolean canUseEnhancedJump(ServerPlayer p) {
        return p != null && p.server.isSameThread() && !blocked(p) && !IronFlightLink.serverOwnsJump(p);
    }
    /** Existing transformed enhanced ground push: physically supported, free, and debounced. */
    public static boolean tryStartGroundJump(ServerPlayer p) {
        if (!canUseEnhancedJump(p) || (!supported(p) && !recentlyGrounded(p))) return false;
        long tick = now(p);
        var data = p.getPersistentData();
        if (data.getBoolean(GROUND_USED) || (data.contains(AIR_NEXT) && tick < data.getLong(AIR_NEXT))) return false;
        data.remove(AIR_USED); data.putBoolean(GROUND_USED,true); data.remove(GROUND_LEFT);
        data.putLong(AIR_NEXT,tick+GAP);
        return true;
    }
    /** No motion, effects or fall-distance changes on failure. Fixed cost, no consumption modifier. */
    public static boolean trySpendExtraJump(ServerPlayer p, int maxExtra) {
        if (!canUseEnhancedJump(p) || p.onGround() || maxExtra < 1 || maxExtra > 2) return false;
        long tick = now(p);
        var data = p.getPersistentData();
        if (used(p) >= maxExtra || (data.contains(AIR_NEXT) && tick < data.getLong(AIR_NEXT))) return false;
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
        if (patch == null) return false;
        float before = patch.getStamina();
        if (!Float.isFinite(before) || before < AIR_JUMP_STAMINA) return false;
        patch.setStamina(before - AIR_JUMP_STAMINA);
        // Fail closed if capability did not actually update its synced stamina.
        if (!Float.isFinite(patch.getStamina()) || Math.abs(patch.getStamina() - (before - AIR_JUMP_STAMINA)) > .001f) {
            patch.setStamina(before);
            return false;
        }
        patch.resetActionTick();
        data.putInt(AIR_USED, used(p)+1);
        data.putLong(AIR_NEXT, tick+GAP);
        return true;
    }
    /** Source-specific launch, after the shared transaction accepted. Acknowledged explicitly,
     * rather than relying on hurtMarked (which can arrive before the vanilla ground jump). */
    public static void applyEnhancedJump(ServerPlayer p, Vec3 velocity) {
        if(!p.server.isSameThread() || !p.isAlive()) return;
        p.setDeltaMovement(velocity);
        p.resetFallDistance();
        NET.send(PacketDistributor.PLAYER.with(()->p),new EnhancedLaunch(velocity.x,velocity.y,velocity.z));
    }
    /** Optional bridge: authenticated journal/raid state owned by King. */
    static final class KingLink {
        private static final java.lang.reflect.Method METHOD = find();
        private static java.lang.reflect.Method find() {
            if (!ModList.get().isLoaded("eclipseking")) return null;
            try {
                return Class.forName("pvp.eclipseking.EclipseKing").getMethod("hasRoyalQinggong", ServerPlayer.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                com.mojang.logging.LogUtils.getLogger().warn("Royal Qinggong unavailable", e);
                return null;
            }
        }
        static boolean active(ServerPlayer p) {
            if (METHOD == null) return false;
            try { return Boolean.TRUE.equals(METHOD.invoke(null, p)); }
            catch (ReflectiveOperationException | LinkageError e) { return false; }
        }
    }
    public Qinggong(){
        QinggongItems.register(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.register(this);
        NET.messageBuilder(Request.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->b.writeFloat(m.yaw)).decoder(b->new Request(b.readFloat()))
            .consumerMainThread((m,c)->request(c.get().getSender(),m.yaw)).add();
        NET.messageBuilder(Launch.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->b.writeFloat(m.yaw).writeBoolean(m.plus))
            .decoder(b->new Launch(b.readFloat(),b.readBoolean()))
            .consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ClientJump.launch(m))).add();
        NET.messageBuilder(JumpFx.class,2,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{ b.writeVarInt(m.entityId); b.writeFloat(m.x); b.writeFloat(m.y); b.writeFloat(m.z); b.writeBoolean(m.eagle); b.writeVarInt(m.trailTicks); })
            .decoder(b->new JumpFx(b.readVarInt(),b.readFloat(),b.readFloat(),b.readFloat(),b.readBoolean(),b.readVarInt()))
            .consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ClientJump.fx(m))).add();
        NET.messageBuilder(EnhancedLaunch.class,3,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->b.writeDouble(m.x).writeDouble(m.y).writeDouble(m.z))
            .decoder(b->new EnhancedLaunch(b.readDouble(),b.readDouble(),b.readDouble()))
            .consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ClientJump.enhanced(m))).add();
    }

    static boolean hasChestJumpItem(Player p){
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && chest.is(QinggongItems.GRANTS_BASIC_JUMP);
    }

    static boolean hasChestSoftLanding(Player p){
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && chest.is(QinggongItems.GRANTS_SOFT_LANDING);
    }

    static boolean hasBasicJump(Player p){
        return p.getTags().contains(BASIC) || hasChestJumpItem(p) || (p instanceof ServerPlayer sp && KingLink.active(sp));
    }

    static boolean blocked(Player p){
        if(!p.isAlive() || p.isSpectator() || p.isCreative() || p.isPassenger() || p.getAbilities().flying ||
           p.isFallFlying() || p.isInWaterOrBubble() || p.isInLava() || p.onClimbable() ||
           p.isSleeping() || p.isAutoSpinAttack()) return true;
        var patch=EpicFightCapabilities.getEntityPatch(p,LivingEntityPatch.class);
        if(patch==null) return true;
        var s=patch.getEntityState();
        return s.movementLocked() || s.inaction() || s.attacking() || s.hurt() || s.knockDown();
    }

    /** Spider-Man owns jump input while its dedicated transformation chestplate is worn.
     * Its public enhanced-jump methods continue using the same shared budget. */
    static boolean spiderExclusive(Player p) {
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);
        var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(chest.getItem());
        return id!=null && id.getNamespace().equals("spiderman") && id.getPath().equals("chestplate");
    }

    static boolean ironSuit(Player p) {
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);
        var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(chest.getItem());
        return id!=null && id.getNamespace().equals("ironman") && id.getPath().equals("chestplate");
    }
    private static final class IronFlightLink {
        private static final java.lang.reflect.Method ACTIVE = lookup();
        private static java.lang.reflect.Method lookup() {
            if(!net.minecraftforge.fml.ModList.get().isLoaded("ironman"))return null;
            try{return Class.forName("pvp.ironman.ability.IronManAbilities").getMethod("isTransformed",Player.class);}
            catch(ReflectiveOperationException|LinkageError ex){return null;}
        }
        static boolean serverOwnsJump(ServerPlayer p) {
            if(ACTIVE!=null)try{return Boolean.TRUE.equals(ACTIVE.invoke(null,p));}catch(ReflectiveOperationException|LinkageError ignored){}
            return ironSuit(p);
        }
    }

    private void request(ServerPlayer p,float yaw){
        if(p==null || !Float.isFinite(yaw) || spiderExclusive(p) || p.onGround() || !hasBasicJump(p) || blocked(p)) return;
        boolean hasTagBasic = p.getTags().contains(BASIC);
        int maxJumps = KingLink.active(p) || (hasTagBasic && p.getTags().contains(THIRD)) ? 2 : 1;
        boolean plus = hasTagBasic && p.getTags().contains(BOOST);
        Profile a=profile(plus);
        if(!trySpendExtraJump(p,maxJumps)) return;
        Flight f=flights.computeIfAbsent(p,k->new Flight());
        f.trail=a.ticks;
        f.softLanding = hasChestSoftLanding(p);
        f.groundGrace = 0;
        p.fallDistance=0;
        p.setDeltaMovement(velocity(yaw,a));
        // 由一次应答同步起速，避免每 tick 发送速度包或传送；粒子环与拖尾改由单包触发客户端本地生成。
        NET.send(PacketDistributor.PLAYER.with(()->p),new Launch(yaw,plus));
        var level=p.serverLevel();
        boolean wearingEagle = hasChestJumpItem(p);
        NET.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),
            new JumpFx(p.getId(),(float)p.getX(),(float)p.getY(),(float)p.getZ(),wearingEagle,a.ticks));
        level.playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,1f,plus?.85f:1.15f);
        level.playSound(null,p.blockPosition(),SoundEvents.PHANTOM_FLAP,SoundSource.PLAYERS,wearingEagle?.9f:.65f,wearingEagle?1.45f:1.65f);
    }

    private boolean isSoftLandingProtected(Player p){
        if(!(p instanceof ServerPlayer sp)) return false;
        Flight f = flights.get(sp);
        return f != null && f.softLanding && hasChestSoftLanding(sp);
    }

    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if(supported(p)){
            long tick=now(p); var data=p.getPersistentData();
            GROUNDS.put(p,new GroundWindow(tick,p.getX(),p.getY(),p.getZ()));
            data.remove(AIR_USED);
            // Do not let repeated ground-intent packets re-use the three-tick support proof.
            // A blocked launch under a ceiling can retry only after real support persists.
            if(data.getBoolean(GROUND_USED) && (data.getBoolean(GROUND_LEFT) || tick>=data.getLong(AIR_NEXT)+GAP)){
                data.remove(GROUND_USED); data.remove(GROUND_LEFT);
            }
            if(!data.getBoolean(GROUND_USED) && tick>=data.getLong(AIR_NEXT)) data.remove(AIR_NEXT);
        } else if(p.getPersistentData().getBoolean(GROUND_USED)) {
            p.getPersistentData().putBoolean(GROUND_LEFT,true);
        }
        Flight f=flights.get(p);
        if(f==null) return;
        if(!p.isAlive()){ flights.remove(p); resetAir(p); return; }
        if(p.onGround()){
            f.trail = 0;
            // 保留 2 tick 落地宽限窗以确保同 tick 摔落事件完全被拦截，随后立即清除，不影响后续普通坠落
            if(f.softLanding){
                if(++f.groundGrace >= 3){ flights.remove(p); }
            } else {
                flights.remove(p);
            }
            return;
        }
        if(!hasChestSoftLanding(p) || p.isInWaterOrBubble() || p.isInLava() || p.onClimbable() || p.isFallFlying()){
            f.softLanding = false;
        }
        if(f.trail<=0) return;
        if(blocked(p) || !hasBasicJump(p)){ f.trail=0; return; }
        f.trail--;
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) { flights.remove(p); GROUNDS.remove(p); }
    }
    @SubscribeEvent public void changeDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) { flights.remove(p); GROUNDS.remove(p); }
    }
    @SubscribeEvent public void clone(PlayerEvent.Clone e) {
        if(e.getOriginal() instanceof ServerPlayer old && e.getEntity() instanceof ServerPlayer p) {
            flights.remove(old); GROUNDS.remove(old);
            if(e.isWasDeath()) resetAir(p);
            else {
                p.getPersistentData().putInt(AIR_USED, used(old));
                if(old.getPersistentData().contains(AIR_NEXT))
                    p.getPersistentData().putLong(AIR_NEXT, old.getPersistentData().getLong(AIR_NEXT));
                p.getPersistentData().putBoolean(GROUND_USED, old.getPersistentData().getBoolean(GROUND_USED));
                p.getPersistentData().putBoolean(GROUND_LEFT, old.getPersistentData().getBoolean(GROUND_LEFT));
            }
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void fall(LivingFallEvent e){
        if(!(e.getEntity() instanceof Player p)) return;
        if(p.getTags().contains(SAFE)){
            e.setCanceled(true);
            return;
        }
        if(isSoftLandingProtected(p)){
            e.setCanceled(true);
            p.fallDistance = 0f;
            if(p instanceof ServerPlayer sp){
                Flight f = flights.get(sp);
                if(f != null) f.groundGrace = Math.max(f.groundGrace, 1);
            }
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void damage(LivingAttackEvent e){
        if(!(e.getEntity() instanceof Player p) || !e.getSource().is(DamageTypeTags.IS_FALL)) return;
        if(p.getTags().contains(SAFE)){
            e.setCanceled(true);
            return;
        }
        if(isSoftLandingProtected(p)){
            e.setCanceled(true);
            p.fallDistance = 0f;
        }
    }
}
