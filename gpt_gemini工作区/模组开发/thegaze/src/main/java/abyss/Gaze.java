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
    static final float DAMAGE=14.0F;
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,"thegaze");
    static final RegistryObject<Item> STAFF=ITEMS.register("gaze_staff",Staff::new);
    static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath("thegaze","eclipse"),()->"4","4"::equals,"4"::equals);
    // Installed exclusively by the physical client.
    static Consumer<S2CGazeEclipsePacket> receive=p->{throw new IllegalStateException("No client listener");};
    static Consumer<PressurePacket> pressureReceive=p->{};
    private static final FearJudgment JUDGMENT=new FearJudgment();
    record Strike(ServerLevel level,UUID caster,int id,Vec3 center,long due) {}
    private static final List<Strike> pending=new ArrayList<>();

    public Gaze(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.SERVER,AllyCheck.CONFIG);
        var bus=context.getModEventBus();
        ITEMS.register(bus); GazeSkills.register();
        bus.addListener(this::creative);
        var events=MinecraftForge.EVENT_BUS;
        events.addListener(this::tick);
        events.addListener(this::stop);
        events.addListener(this::login);
        events.addListener(this::respawn);
        events.addListener(this::logout);
        events.addListener(this::dimension);
        events.addListener(this::death);
        NET.messageBuilder(S2CGazeEclipsePacket.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CGazeEclipsePacket::encode).decoder(S2CGazeEclipsePacket::decode)
            .consumerMainThread((packet,ctx)->receive.accept(packet)).add();
        NET.messageBuilder(PressurePacket.class,1,NetworkDirection.PLAY_TO_CLIENT).encoder(PressurePacket::encode).decoder(PressurePacket::decode).consumerMainThread((packet,ctx)->pressureReceive.accept(packet)).add();
    }
    private void creative(BuildCreativeModeTabContentsEvent e) {
        if(e.getTabKey()==CreativeModeTabs.COMBAT) e.accept(STAFF.get());
    }
    private void stop(ServerStoppedEvent e){pending.clear();JUDGMENT.clear();GazeSkills.clear();}
    private void tick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        GazeSkills.tick(e.getServer());JUDGMENT.tick(e.getServer());
        for(Strike s:List.copyOf(pending)) {
            if(s.level.getGameTime()<s.due)continue;
            pending.remove(s);
            var level=s.level;
            if(e.getServer().getLevel(level.dimension())!=level)continue;
            ServerPlayer caster=e.getServer().getPlayerList().getPlayer(s.caster);
            if(caster==null||!caster.isAlive()||caster.serverLevel()!=level)continue;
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
        JUDGMENT.apply(target,caster.getUUID(),now(caster));
        target.invulnerableTime=0;
        // Keep 1.1.0's anonymous MAGIC source and its existing KubeJS 14-HP scaling path.
        GazeDamageContext.run(target,caster,true,()->target.hurt(target.damageSources().magic(),DAMAGE));
    }
    static void abort(Strike s){
        for(ServerPlayer p:List.copyOf(s.level.players()))deliver(p,s.id,s.center,S2CGazeEclipsePacket.ABORT,false);
    }
    private void logout(PlayerEvent.PlayerLoggedOutEvent e){leave(e.getEntity());}
    private void dimension(PlayerEvent.PlayerChangedDimensionEvent e){leave(e.getEntity());restore(e.getEntity());}
    private void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){leave(e.getEntity());}
    private void leave(LivingEntity p){GazeSkills.leave(p);JUDGMENT.leave(p);pending.removeIf(s->s.caster.equals(p.getUUID()));}
    private static void deliver(ServerPlayer receiver,int id,Vec3 pos,int duration,boolean hostile) {
        NET.send(PacketDistributor.PLAYER.with(()->receiver),new S2CGazeEclipsePacket(id,pos,duration,hostile));
    }
    static void send(ServerPlayer caster,int duration) {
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
        if(player instanceof ServerPlayer p)GazeSkills.sync(p);
    }

    static void release(ServerPlayer p){
        var level=p.serverLevel();var strike=new Strike(level,p.getUUID(),p.getId(),p.position(),level.getGameTime()+HIT);
        pending.add(strike);JUDGMENT.start(strike);send(p,DURATION);
    }
    static final class Staff extends Item {
        Staff(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());}
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
            for(int i=0;i<4;i++)lines.add(Component.translatable("thegaze.tip."+i));
        }
    }
}
