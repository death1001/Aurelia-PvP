## src/main/java/abyss/AllyCheck.java

```java
package abyss;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModList;

public final class AllyCheck {
    private AllyCheck() {}

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final ForgeConfigSpec.BooleanValue PROTECT_NEUTRAL = BUILDER
        .comment("Protect non-enemy mobs unless targeting the caster or an ally.")
        .define("protectNeutralMobs", true);
    static final ForgeConfigSpec CONFIG = BUILDER.build();

    public static boolean isFriendly(ServerPlayer caster, LivingEntity target) {
        if (target.isSpectator() || target instanceof Player p && p.isCreative()) return true;
        if (allied(caster, target)) return true;
        if (target instanceof Player || target instanceof Enemy) return false;
        if (!(target instanceof Mob mob)) return true;
        if (!PROTECT_NEUTRAL.get()) return false;
        LivingEntity victim = mob.getTarget();
        // Passive protection alone does not make a mob a teammate.
        return victim == null || !victim.isAlive() || !allied(caster, victim);
    }

    private static boolean allied(ServerPlayer caster, LivingEntity target) {
        UUID self = caster.getUUID();
        if (caster == target || self.equals(target.getUUID())
                || caster.isAlliedTo(target) || target.isAlliedTo(caster)) return true;
        if (target instanceof Player) return Ftb.friendly(self, target.getUUID());
        if (!(target instanceof OwnableEntity ownable)) return false;
        LivingEntity actualOwner = ownable.getOwner();
        if (actualOwner != null && (actualOwner == caster || caster.isAlliedTo(actualOwner)
                || actualOwner.isAlliedTo(caster))) return true;
        UUID owner = ownable.getOwnerUUID();
        if (owner == null) return false;
        if (self.equals(owner)) return true;
        var server = caster.serverLevel().getServer();
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player != null) {
            if (player.isCreative() || player.isSpectator()
                    || caster.isAlliedTo(player) || player.isAlliedTo(caster)) return true;
        } else if (caster.getTeam() != null) {
            // Vanilla scoreboard membership is keyed by player name, even offline.
            var cache = server.getProfileCache();
            var profile = cache == null ? Optional.<com.mojang.authlib.GameProfile>empty() : cache.get(owner);
            if (profile.isEmpty()) return true;
            var team = server.getScoreboard().getPlayersTeam(profile.get().getName());
            if (team != null && team.isAlliedTo(caster.getTeam())) return true;
        }
        return Ftb.friendly(self, owner);
    }

    private static final class Ftb {
        private static final boolean LOADED = ModList.get().isLoaded("ftbteams");
        private static boolean warned;
        private static final Methods METHODS = resolve();

        private record Methods(Method api, Method manager, Method same, Method team,
                               Method id, Method rank) {}

        private static Methods resolve() {
            if (!LOADED) return null;
            try {
                String path = "dev.ftb.mods.ftbteams.api.";
                Method api = Class.forName(path + "FTBTeamsAPI").getMethod("api");
                Method manager = api.getReturnType().getMethod("getManager");
                Class<?> type = manager.getReturnType();
                Class<?> team = Class.forName(path + "Team");
                return new Methods(api, manager,
                    type.getMethod("arePlayersInSameTeam", UUID.class, UUID.class),
                    type.getMethod("getTeamForPlayerID", UUID.class),
                    team.getMethod("getId"), team.getMethod("getRankForPlayer", UUID.class));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                warn(ex);
                return null;
            }
        }

        private static void warn(Throwable ex) {
            if (!warned) {
                warned = true;
                LogUtils.getLogger().warn("The Gaze: FTB Teams check failed, protecting unresolved targets", ex);
            }
        }

        private static boolean ally(Object team, UUID player) throws ReflectiveOperationException {
            return team != null && "ALLY".equals(((Enum<?>) METHODS.rank.invoke(team, player)).name());
        }

        static boolean friendly(UUID a, UUID b) {
            if (!LOADED) return false;
            if (METHODS == null) return true;
            try {
                Object manager = METHODS.manager.invoke(METHODS.api.invoke(null));
                if ((boolean) METHODS.same.invoke(manager, a, b)) return true;
                Object x = ((Optional<?>) METHODS.team.invoke(manager, a)).orElse(null);
                Object y = ((Optional<?>) METHODS.team.invoke(manager, b)).orElse(null);
                if (ally(x, b) || ally(y, a)) return true;
                if (x == null || y == null) return false;
                UUID left = (UUID) METHODS.id.invoke(x);
                UUID right = (UUID) METHODS.id.invoke(y);
                return left.equals(right) || ally(x, right) || ally(y, left);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                warn(ex);
                return true;
            }
        }
    }
}
```

## src/main/java/abyss/Gaze.java

```java
package abyss;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;

@Mod("thegaze")
public final class Gaze {
    static final int CHARGE=30, COOLDOWN=2400, DURATION=115, HIT=40;
    static final float DAMAGE=28.0F;
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,"thegaze");
    static final RegistryObject<Item> STAFF=ITEMS.register("gaze_staff",Staff::new);
    static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath("thegaze","eclipse"),()->"2","2"::equals,"2"::equals);
    // Installed exclusively by the physical client.
    static Consumer<S2CGazeEclipsePacket> receive=p->{throw new IllegalStateException("No client listener");};
    record Strike(ServerLevel level,UUID caster,int id,Vec3 center,long due) {}
    private static final List<Strike> pending=new ArrayList<>();

    public Gaze(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.SERVER,AllyCheck.CONFIG);
        var bus=context.getModEventBus();
        ITEMS.register(bus);
        bus.addListener(this::creative);
        var events=MinecraftForge.EVENT_BUS;
        events.addListener(this::tick);
        events.addListener(this::stop);
        events.addListener(this::login);
        events.addListener(this::respawn);
        NET.messageBuilder(S2CGazeEclipsePacket.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CGazeEclipsePacket::encode).decoder(S2CGazeEclipsePacket::decode)
            .consumerMainThread((packet,ctx)->receive.accept(packet)).add();
    }
    private void creative(BuildCreativeModeTabContentsEvent e) {
        if(e.getTabKey()==CreativeModeTabs.COMBAT) e.accept(STAFF.get());
    }
    private void stop(ServerStoppedEvent e){pending.clear();}
    private void tick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        for(Strike s:List.copyOf(pending)) {
            if(s.level.getGameTime()<s.due)continue;
            pending.remove(s);
            var level=s.level;
            if(e.getServer().getLevel(level.dimension())!=level)continue;
            ServerPlayer caster=e.getServer().getPlayerList().getPlayer(s.caster);
            if(caster==null)continue;
            for(ServerPlayer p:List.copyOf(level.players())) {
                boolean hostile=!AllyCheck.isFriendly(caster,p);
                deliver(p,s.id,s.center,S2CGazeEclipsePacket.IMPACT,hostile);
                if(hostile) punish(caster,p);
            }
            for(LivingEntity m:level.getEntitiesOfClass(LivingEntity.class,new AABB(s.center,s.center).inflate(64)))
                if(!(m instanceof Player) && m.isAlive() && m.distanceToSqr(s.center)<=4096
                        && !AllyCheck.isFriendly(caster,m))punish(caster,m);
        }
    }
    private static void punish(ServerPlayer caster,LivingEntity target) {
        if(!target.isAlive()||target.isSpectator())return;
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,200),caster);
        target.addEffect(new MobEffectInstance(MobEffects.DARKNESS,40),caster);
        target.invulnerableTime=0;
        target.hurt(target.damageSources().magic(),DAMAGE);
    }
    private static void deliver(ServerPlayer receiver,int id,Vec3 pos,int duration,boolean hostile) {
        NET.send(PacketDistributor.PLAYER.with(()->receiver),new S2CGazeEclipsePacket(id,pos,duration,hostile));
    }
    private static void send(ServerPlayer caster,int duration) {
        for(ServerPlayer receiver:caster.serverLevel().players())
            deliver(receiver,caster.getId(),caster.position(),duration,!AllyCheck.isFriendly(caster,receiver));
    }
    private static final String KEY="thegaze.until";
    static long now(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    static int remaining(ServerPlayer p){
        return (int)Math.max(0,Math.min(COOLDOWN,p.getPersistentData()
            .getCompound(Player.PERSISTED_NBT_TAG).getLong(KEY)-now(p)));
    }
    private void login(PlayerEvent.PlayerLoggedInEvent e){restore(e.getEntity());}
    private void respawn(PlayerEvent.PlayerRespawnEvent e){restore(e.getEntity());}
    private void restore(Player player){
        if(player instanceof ServerPlayer p && remaining(p)>0){
            p.getCooldowns().addCooldown(STAFF.get(),remaining(p));
            deliver(p,p.getId(),p.position(),-100-remaining(p),false);
        }
    }

    static final class Staff extends Item {
        Staff(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());}
        @Override public int getUseDuration(ItemStack stack){return CHARGE;}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
            var stack=p.getItemInHand(hand);
            if(hand!=InteractionHand.MAIN_HAND||p.getCooldowns().isOnCooldown(this)
                ||(p instanceof ServerPlayer sp&&remaining(sp)>0))return InteractionResultHolder.fail(stack);
            p.startUsingItem(hand);
            if(p instanceof ServerPlayer sp && p.isUsingItem())
                send(sp,S2CGazeEclipsePacket.START);
            return InteractionResultHolder.consume(stack);
        }
        @Override public void releaseUsing(ItemStack stack,Level level,LivingEntity entity,int left){
            if(entity instanceof ServerPlayer p)send(p,S2CGazeEclipsePacket.CANCEL);
        }
        @Override public ItemStack finishUsingItem(ItemStack stack,Level world,LivingEntity user){
            if(user instanceof ServerPlayer p && p.isAlive() && p.getUsedItemHand()==InteractionHand.MAIN_HAND
                &&p.getMainHandItem()==stack && remaining(p)==0 && !p.getCooldowns().isOnCooldown(this)){
                var data=p.getPersistentData();
                var saved=data.getCompound(Player.PERSISTED_NBT_TAG);
                saved.putLong(KEY,now(p)+COOLDOWN);
                data.put(Player.PERSISTED_NBT_TAG,saved);
                p.getCooldowns().addCooldown(this,2400);
                var level=p.serverLevel();
                pending.add(new Strike(level,p.getUUID(),p.getId(),p.position(),level.getGameTime()+HIT));
                send(p,DURATION);
            }
            return stack;
        }
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
            for(int i=0;i<4;i++)lines.add(Component.translatable("thegaze.tip."+i));
        }
    }
}
```

## src/main/java/abyss/S2CGazeEclipsePacket.java

```java
package abyss;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

public record S2CGazeEclipsePacket(int casterId,Vec3 centerPos,int durationTicks,boolean isHostileTarget) {
    static final int START=-1,CANCEL=0,IMPACT=-2;
    void encode(FriendlyByteBuf buf){
        buf.writeVarInt(casterId).writeDouble(centerPos.x).writeDouble(centerPos.y).writeDouble(centerPos.z).writeInt(durationTicks).writeBoolean(isHostileTarget);
    }
    static S2CGazeEclipsePacket decode(FriendlyByteBuf buf){
        return new S2CGazeEclipsePacket(buf.readVarInt(),new Vec3(buf.readDouble(),buf.readDouble(),buf.readDouble()),buf.readInt(),buf.readBoolean());
    }
}
```

## src/main/java/abyss/Client.java

```java
package abyss;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid="thegaze",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class Client {
    private static final Minecraft mc=Minecraft.getInstance();
    private static final Random rng=new Random();
    private static final Map<Integer,Integer> charging=new LinkedHashMap<>();
    private static final Map<Integer,Integer> eclipses=new LinkedHashMap<>();
    private record Shake(int start, int impact) {}
    private static final Map<Integer,Shake> hostileCasts=new HashMap<>();
    private static ClientLevel world;
    private static int clock, hit=-100, cooldown=2400;
    private static final DustParticleOptions[] dust={
        new DustParticleOptions(new Vector3f(.86f,.016f,.05f),.85f),
        new DustParticleOptions(new Vector3f(.18f,.02f,.29f),1.15f),
        new DustParticleOptions(new Vector3f(.034f,.008f,.052f),1.3f)};
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        event.enqueueWork(()->{
            Gaze.receive=Client::packet;
            var bus=MinecraftForge.EVENT_BUS;
            bus.addListener(Client::tick);
            bus.addListener(Client::camera);
            bus.addListener(Client::fog);
            bus.addListener(Client::hud);
            bus.addListener(Client::render);
        });
    }
    private static void reset(){
        if(world!=mc.level){
            world=mc.level;
            charging.clear();
            eclipses.clear();
            hostileCasts.clear();
            hit=-100;
            if(world==null)cooldown=2400;
        }
    }
    private static void packet(S2CGazeEclipsePacket p){
        reset();
        if(world==null)return;
        int id=p.casterId(),d=p.durationTicks();
        if(d<=-100){cooldown=-100-d;return;}
        if(d==S2CGazeEclipsePacket.IMPACT){
            if(eclipses.containsKey(id)){
                eclipses.put(id,clock-Gaze.HIT);
                if(p.isHostileTarget())hostileCasts.put(id,new Shake(clock-Gaze.HIT,clock));
                else hostileCasts.remove(id);
            }
            if(hit!=clock) {
                sound(SoundEvents.WARDEN_SONIC_BOOM,.94f,.73f);
                sound(SoundEvents.WITHER_SPAWN,.53f,.59f);
            }
            hit=clock;
        } else if(d==S2CGazeEclipsePacket.START){
            charging.put(id,clock);
            if(mc.player!=null&&mc.player.distanceToSqr(p.centerPos())<1024)
                sound(SoundEvents.WARDEN_HEARTBEAT,.68f,.55f);
        } else {
            charging.remove(id);
            if(d==Gaze.DURATION){
                eclipses.put(id,clock);
                if(p.isHostileTarget())hostileCasts.put(id,new Shake(clock,-100));
                else hostileCasts.remove(id);
                if(mc.player!=null&&id==mc.player.getId())cooldown=2400;
                sound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),.65f,.52f);
            }
        }
    }
    private static void sound(SoundEvent event,float volume,float pitch){
        Vec3 v=mc.gameRenderer.getMainCamera().getPosition();
        world.playLocalSound(v.x,v.y,v.z,event,SoundSource.PLAYERS,volume,pitch,false);
    }
    private static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        reset();
        if(world==null||mc.player==null||mc.isPaused())return;
        clock++;
        charging.values().removeIf(start->clock-start>32);
        eclipses.values().removeIf(start->clock-start>=Gaze.DURATION);
        hostileCasts.keySet().retainAll(eclipses.keySet());
        int budget=16;
        for(var entry:charging.entrySet()){
            if(budget<=0)break;
            if(!(world.getEntity(entry.getKey()) instanceof LivingEntity p)||p.distanceToSqr(mc.player)>1024)continue;
            if(clock-entry.getValue()==16)sound(SoundEvents.BEACON_AMBIENT,.52f,.55f);
            Vec3 dir=p.getLookAngle();
            Vec3 tip=p.getEyePosition().add(dir.scale(.74)).add(dir.yRot(-Mth.HALF_PI).scale(
                p.getMainArm()==HumanoidArm.RIGHT?.37:-.37)).add(0,.28,0);
            for(int i=0;i<4;i++,budget--){
                Vec3 start=tip.add(rng.nextGaussian()*.27,rng.nextGaussian()*.3,rng.nextGaussian()*.27);
                Vec3 speed=tip.subtract(start).scale(.125);
                world.addParticle(net.minecraft.core.particles.ParticleTypes.ENCHANT,
                    tip.x,tip.y,tip.z,-8*speed.x,-8*speed.y,-8*speed.z);
                Vec3 dot=tip.lerp(start,(30-(clock-entry.getValue()))/30.0);
                particle(dot);
            }
        }
        if(eclipses.isEmpty())return;
        for(int age:new HashSet<>(eclipses.values())) {
            switch(clock-age){
                case 15 -> sound(SoundEvents.WARDEN_ROAR,.83f,.55f);
                case 22 -> sound(SoundEvents.ELDER_GUARDIAN_CURSE,.65f,.6f);
                case 30 -> sound(SoundEvents.ENDERMAN_SCREAM,.52f,.45f);
                case 38 -> sound(SoundEvents.ENDERMAN_SCREAM,.47f,1.35f);
                case 72 -> sound(SoundEvents.WARDEN_HEARTBEAT,.55f,.56f);
            }
        }
        for(int i=0;i<6;i++)particle(mc.player.position().add(rng.nextDouble()*22-11,
            4+rng.nextDouble()*10,rng.nextDouble()*22-11));
    }
    private static void particle(Vec3 v){
        world.addParticle(dust[rng.nextInt(3)],v.x,v.y,v.z,0,-.08,0);
    }
    static float smooth(float t){t=Mth.clamp(t,0,1);return t*t*(3-2*t);}
    private static float age(float partial){
        float best=-1,weight=-1;
        for(int start:eclipses.values()){
            float t=clock-start+partial;
            float w=Math.min(smooth(t/15),smooth((115-t)/30));
            if(w>weight){best=t;weight=w;}
        }
        return best;
    }
    private static float dark(float t){
        float a=0;
        for(int start:charging.values())a=Math.max(a,.22f*smooth((clock-start)/30f));
        return Math.max(a,smooth(t/15)*smooth((115-t)/30));
    }
    private static void fog(ViewportEvent.ComputeFogColor e){
        float f=1-dark(age((float)e.getPartialTick()));
        e.setRed(e.getRed()*f);e.setGreen(e.getGreen()*f);e.setBlue(e.getBlue()*f);
    }
    private static void camera(ViewportEvent.ComputeCameraAngles e){
        if(world!=mc.level || hostileCasts.isEmpty() || mc.player==null
                || mc.player.isCreative() || mc.player.isSpectator())return;
        float a=0;
        for(Shake shake:hostileCasts.values()){
            float t=clock-shake.start+(float)e.getPartialTick();
            float shock=clock-shake.impact+(float)e.getPartialTick();
            float strength=.15f*smooth(t/10)+.75f*smooth((t-15)/25)*smooth((85-t)/45)
                +2.55f*smooth(1-shock/22);
            a=Math.max(a,strength*smooth((115-t)/30));
        }
        e.setPitch(e.getPitch()+a*(rng.nextFloat()*2-1));
        e.setYaw(e.getYaw()+a*(rng.nextFloat()*2-1));
        e.setRoll(e.getRoll()+a*(rng.nextFloat()*2-1)*.7f);
    }
    private static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL||world!=mc.level)return;
        float t=age(e.getPartialTick()),a=dark(t);
        if(a>0)Sky.draw(e,t,a);
    }
    private static void hud(RenderGuiEvent.Post e){
        var p=mc.player;
        if(p==null||mc.options.hideGui||!p.getMainHandItem().is(Gaze.STAFF.get()))return;
        var g=e.getGuiGraphics();
        int x=g.guiWidth()/2,y=g.guiHeight()/2+15;
        if(p.isUsingItem()&&p.getUseItem().is(Gaze.STAFF.get())){
            g.fill(x-42,y-1,x+42,y+4,0xee100717);
            g.fill(x-40,y,x-40+80*p.getTicksUsingItem()/30,y+3,0xfffc2448);
        }
        float left=p.getCooldowns().getCooldownPercent(Gaze.STAFF.get(),0);
        if(left>0)g.drawCenteredString(mc.font,Component.translatable("thegaze.cooldown",
            Mth.ceil(left*cooldown/20f-.00001f)),x,y,0xffff998d);
    }
}
```