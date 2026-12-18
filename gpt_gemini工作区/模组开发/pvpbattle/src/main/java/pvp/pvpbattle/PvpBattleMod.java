package pvp.pvpbattle;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod(PvpBattleMod.MOD_ID)
public final class PvpBattleMod {
    public static final String MOD_ID = "pvpbattle";

    private static final String PROTOCOL = "3"; // New item registry: require the same scroll build on both sides.
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(MOD_ID, "main"),
        () -> PROTOCOL,
        PROTOCOL::equals,
        PROTOCOL::equals
    );

    public record S2CSyncBattlePacket(
        int mode,
        int phase,
        int maxPhases,
        int ticksRemaining,
        boolean respawnAllowed,
        double curX,
        double curZ,
        double curR,
        double nextX,
        double nextZ,
        double nextR,
        double stormDps,
        int aliveTotal,
        int t1Alive,
        int t2Alive,
        int t3Alive,
        int t4Alive,
        int myKills,
        String winnerDisplay
    ) {
        public static void encode(S2CSyncBattlePacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.mode);
            buf.writeVarInt(m.phase);
            buf.writeVarInt(m.maxPhases);
            buf.writeVarInt(m.ticksRemaining);
            buf.writeBoolean(m.respawnAllowed);
            buf.writeDouble(m.curX);
            buf.writeDouble(m.curZ);
            buf.writeDouble(m.curR);
            buf.writeDouble(m.nextX);
            buf.writeDouble(m.nextZ);
            buf.writeDouble(m.nextR);
            buf.writeDouble(m.stormDps);
            buf.writeVarInt(m.aliveTotal);
            buf.writeVarInt(m.t1Alive);
            buf.writeVarInt(m.t2Alive);
            buf.writeVarInt(m.t3Alive);
            buf.writeVarInt(m.t4Alive);
            buf.writeVarInt(m.myKills);
            buf.writeUtf(m.winnerDisplay == null ? "" : m.winnerDisplay, 64);
        }

        public static S2CSyncBattlePacket decode(FriendlyByteBuf buf) {
            return new S2CSyncBattlePacket(
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readUtf(64)
            );
        }
    }

    public PvpBattleMod() {
        BattleScrolls.register(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus());
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, PvpBattleConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, PvpBattleConfig.CLIENT_SPEC);

        NET.messageBuilder(S2CSyncBattlePacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CSyncBattlePacket::encode)
            .decoder(S2CSyncBattlePacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PvpBattleClient.handleSync(m)))
            .add();

        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        ArenaBounds.reloadSafeSpotsFromPvpLoot();
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        if (BattleManager.isRunning()) {
            BattleManager.stopMatch(event.getServer(), false);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        BattleManager.onServerTick(event.getServer());
        BattleScrolls.tick(event.getServer());
    }

    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        ServerPlayer killer = null;
        if (event.getSource().getEntity() instanceof ServerPlayer sp) {
            killer = sp;
        } else if (victim.getKillCredit() instanceof ServerPlayer sp) {
            killer = sp;
        }
        BattleManager.onPlayerDeath(victim, killer);
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            BattleScrolls.invalidate(sp.getUUID());
            BattleManager.onPlayerRespawn(sp, event.isEndConquered());
        }
    }

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.server != null) {
            BattleManager.noteScrollLogin(sp);
            BattleManager.syncPlayer(sp.server, sp);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        BattleScrolls.invalidate(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onPlayerChangeDim(PlayerEvent.PlayerChangedDimensionEvent event) {
        BattleScrolls.invalidate(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer sp && sp.server != null) {
            BattleManager.syncPlayer(sp.server, sp);
        }
    }

    /**
     * 严格房主判定：
     * - 单人/局域网联机：仅限房主本人（isSingleplayerOwner），即使开启允许作弊，其他联机玩家也无法执行。
     * - 独立开服：仅限最高权限服主（OP 等级 4）或服务端控制台。
     */
    private static boolean isHostSource(CommandSourceStack src) {
        MinecraftServer server = src.getServer();
        if (!src.isPlayer()) {
            return src.hasPermission(2);
        }
        ServerPlayer sp = src.getPlayer();
        if (sp == null) return false;
        if (server.isSingleplayer()) {
            return server.isSingleplayerOwner(sp.getGameProfile());
        }
        return src.hasPermission(4);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        BattleScrolls.registerCommand(event.getDispatcher());
        event.getDispatcher().register(
            Commands.literal("pvpbattle")
                .requires(src -> src.hasPermission(2) || isHostSource(src))
                .then(Commands.literal("start")
                    .requires(src -> src.hasPermission(2))
                    .executes(ctx -> {
                        BattleManager.startMatch(ctx.getSource().getServer());
                        ctx.getSource().sendSuccess(() -> Component.literal("§a大逃杀已开启！输入 /pvpbattle skip 可快速测试各阶段缩圈。"), true);
                        return 1;
                    })
                )
                .then(Commands.literal("stop")
                    .requires(src -> src.hasPermission(2))
                    .executes(ctx -> {
                        BattleManager.stopMatch(ctx.getSource().getServer(), false);
                        ctx.getSource().sendSuccess(() -> Component.literal("§e大逃杀已停止，侧边栏已恢复为白昼圣殿集结态。"), true);
                        return 1;
                    })
                )
                .then(Commands.literal("end")
                    .requires(PvpBattleMod::isHostSource)
                    .executes(ctx -> {
                        String msg = BattleManager.endMatchEarly(ctx.getSource().getServer(), false);
                        ctx.getSource().sendSuccess(() -> Component.literal(msg), true);
                        return 1;
                    })
                    .then(Commands.literal("force")
                        .executes(ctx -> {
                            String msg = BattleManager.endMatchEarly(ctx.getSource().getServer(), true);
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), true);
                            return 1;
                        })
                    )
                )
                .then(Commands.literal("skip")
                    .requires(src -> src.hasPermission(2))
                    .executes(ctx -> {
                        String msg = BattleManager.skipStage(ctx.getSource().getServer());
                        ctx.getSource().sendSuccess(() -> Component.literal(msg), true);
                        return 1;
                    })
                )
                .then(Commands.literal("info")
                    .requires(src -> src.hasPermission(2) || isHostSource(src))
                    .executes(ctx -> {
                        String msg = BattleManager.getStatusLine(ctx.getSource().getServer());
                        ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                        return 1;
                    })
                )
        );
    }
}
