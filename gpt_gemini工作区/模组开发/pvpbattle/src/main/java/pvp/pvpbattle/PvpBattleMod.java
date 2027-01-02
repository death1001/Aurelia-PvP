package pvp.pvpbattle;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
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

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Mod(PvpBattleMod.MOD_ID)
public final class PvpBattleMod {
    public static final String MOD_ID = "pvpbattle";

    private static final String PROTOCOL = "15"; // Receiver-scoped hunt HUD on the existing match snapshot.
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(MOD_ID, "main"),
        () -> PROTOCOL,
        PROTOCOL::equals,
        PROTOCOL::equals
    );

    public record KillEntry(String name, int kills, int teamIdx, boolean alive, boolean isSelf) {}

    public record MemberEntry(String name, String classShort, boolean isSelf) {}

    public record TeamRoster(int teamIdx, List<MemberEntry> members) {}

    /** status: 0=存活在线, 1=待复活(前2圈), 2=已淘汰(可被复活卷轴拉回), 3=断线保护中 */
    public record SquadMateEntry(
        String name,
        String classShort,
        float health,
        float maxHealth,
        float absorption,
        boolean hasPos,
        double x,
        double z,
        int status
    ) {}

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
        String winnerDisplay,
        List<KillEntry> killBoard,
        List<TeamRoster> teamRosters,
        int myTeamIdx,
        List<SquadMateEntry> squadMates,
        int huntRole, int huntTotal, boolean inJudgment
    ) {
        private static final int MAX_KILL_ENTRIES = 10;
        private static final int MAX_TEAM_ROSTERS = 5;
        private static final int MAX_TEAM_MEMBERS = 32;
        private static final int MAX_SQUAD_MATES = 16;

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

            List<KillEntry> kills = m.killBoard == null ? List.of() : m.killBoard;
            int kCount = Math.min(kills.size(), MAX_KILL_ENTRIES);
            buf.writeVarInt(kCount);
            for (int i = 0; i < kCount; i++) {
                KillEntry ke = kills.get(i);
                buf.writeUtf(ke.name() == null ? "" : ke.name(), 32);
                buf.writeVarInt(ke.kills());
                buf.writeByte(ke.teamIdx());
                buf.writeBoolean(ke.alive());
                buf.writeBoolean(ke.isSelf());
            }

            List<TeamRoster> rosters = m.teamRosters == null ? List.of() : m.teamRosters;
            int rCount = Math.min(rosters.size(), MAX_TEAM_ROSTERS);
            buf.writeVarInt(rCount);
            for (int i = 0; i < rCount; i++) {
                TeamRoster tr = rosters.get(i);
                buf.writeByte(tr.teamIdx());
                List<MemberEntry> members = tr.members() == null ? List.of() : tr.members();
                int mCount = Math.min(members.size(), MAX_TEAM_MEMBERS);
                buf.writeVarInt(mCount);
                for (int j = 0; j < mCount; j++) {
                    MemberEntry me = members.get(j);
                    buf.writeUtf(me.name() == null ? "" : me.name(), 32);
                    buf.writeUtf(me.classShort() == null ? "" : me.classShort(), 8);
                    buf.writeBoolean(me.isSelf());
                }
            }

            buf.writeByte(m.huntRole);
            buf.writeVarInt(m.huntTotal);
            buf.writeBoolean(m.inJudgment);
            buf.writeByte(m.myTeamIdx);
            List<SquadMateEntry> mates = m.squadMates == null ? List.of() : m.squadMates;
            int sCount = Math.min(mates.size(), MAX_SQUAD_MATES);
            buf.writeVarInt(sCount);
            for (int i = 0; i < sCount; i++) {
                SquadMateEntry sm = mates.get(i);
                buf.writeUtf(sm.name() == null ? "" : sm.name(), 32);
                buf.writeUtf(sm.classShort() == null ? "" : sm.classShort(), 8);
                buf.writeFloat(sm.health());
                buf.writeFloat(sm.maxHealth());
                buf.writeFloat(sm.absorption());
                buf.writeBoolean(sm.hasPos());
                if (sm.hasPos()) {
                    buf.writeDouble(sm.x());
                    buf.writeDouble(sm.z());
                }
                buf.writeByte(sm.status());
            }
        }

        public static S2CSyncBattlePacket decode(FriendlyByteBuf buf) {
            int mode = buf.readVarInt();
            int phase = buf.readVarInt();
            int maxPhases = buf.readVarInt();
            int ticksRemaining = buf.readVarInt();
            boolean respawnAllowed = buf.readBoolean();
            double curX = buf.readDouble();
            double curZ = buf.readDouble();
            double curR = buf.readDouble();
            double nextX = buf.readDouble();
            double nextZ = buf.readDouble();
            double nextR = buf.readDouble();
            double stormDps = buf.readDouble();
            int aliveTotal = buf.readVarInt();
            int t1Alive = buf.readVarInt();
            int t2Alive = buf.readVarInt();
            int t3Alive = buf.readVarInt();
            int t4Alive = buf.readVarInt();
            int myKills = buf.readVarInt();
            String winnerDisplay = buf.readUtf(64);

            int kCount = Math.max(0, Math.min(buf.readVarInt(), MAX_KILL_ENTRIES));
            List<KillEntry> killBoard = new ArrayList<>(kCount);
            for (int i = 0; i < kCount; i++) {
                String name = buf.readUtf(32);
                int kills = buf.readVarInt();
                int teamIdx = buf.readByte();
                boolean alive = buf.readBoolean();
                boolean isSelf = buf.readBoolean();
                killBoard.add(new KillEntry(name, kills, teamIdx, alive, isSelf));
            }

            int rCount = Math.max(0, Math.min(buf.readVarInt(), MAX_TEAM_ROSTERS));
            List<TeamRoster> teamRosters = new ArrayList<>(rCount);
            for (int i = 0; i < rCount; i++) {
                int teamIdx = buf.readByte();
                int mCount = Math.max(0, Math.min(buf.readVarInt(), MAX_TEAM_MEMBERS));
                List<MemberEntry> members = new ArrayList<>(mCount);
                for (int j = 0; j < mCount; j++) {
                    String name = buf.readUtf(32);
                    String classShort = buf.readUtf(8);
                    boolean isSelf = buf.readBoolean();
                    members.add(new MemberEntry(name, classShort, isSelf));
                }
                teamRosters.add(new TeamRoster(teamIdx, List.copyOf(members)));
            }

            int huntRole = buf.readUnsignedByte();
            int huntTotal = buf.readVarInt();
            boolean inJudgment = buf.readBoolean();
            int myTeamIdx = buf.readByte();
            int sCount = Math.max(0, Math.min(buf.readVarInt(), MAX_SQUAD_MATES));
            List<SquadMateEntry> squadMates = new ArrayList<>(sCount);
            for (int i = 0; i < sCount; i++) {
                String name = buf.readUtf(32);
                String classShort = buf.readUtf(8);
                float health = buf.readFloat();
                float maxHealth = buf.readFloat();
                float absorption = buf.readFloat();
                boolean hasPos = buf.readBoolean();
                double x = hasPos ? buf.readDouble() : 0.0D;
                double z = hasPos ? buf.readDouble() : 0.0D;
                int status = buf.readByte();
                squadMates.add(new SquadMateEntry(name, classShort, health, maxHealth, absorption, hasPos, x, z, status));
            }

            return new S2CSyncBattlePacket(
                mode, phase, maxPhases, ticksRemaining, respawnAllowed,
                curX, curZ, curR, nextX, nextZ, nextR, stormDps,
                aliveTotal, t1Alive, t2Alive, t3Alive, t4Alive, myKills, winnerDisplay,
                List.copyOf(killBoard), List.copyOf(teamRosters),
                myTeamIdx, List.copyOf(squadMates), huntRole, huntTotal, inJudgment
            );
        }
    }

    public record C2SCastSwapScrollPacket(int mode, int handIdx, @Nullable UUID targetId) {
        public static void encode(C2SCastSwapScrollPacket m, FriendlyByteBuf buf) {
            buf.writeByte(m.mode);
            buf.writeByte(m.handIdx);
            buf.writeBoolean(m.targetId != null);
            if (m.targetId != null) {
                buf.writeUUID(m.targetId);
            }
        }

        public static C2SCastSwapScrollPacket decode(FriendlyByteBuf buf) {
            int mode = buf.readByte();
            int handIdx = buf.readByte();
            UUID targetId = buf.readBoolean() ? buf.readUUID() : null;
            return new C2SCastSwapScrollPacket(mode, handIdx, targetId);
        }
    }

    public record S2CSpectateSyncPacket(
        boolean active,
        boolean attached,
        int targetEntityId,
        @Nullable UUID targetUuid,
        String targetName,
        int targetTeamIdx,
        String targetClassShort,
        float targetHealth,
        float targetMaxHealth,
        float targetAbsorption,
        int targetKills,
        int targetIndex,
        int aliveCount,
        boolean allowFreeRoam
    ) {
        public static void encode(S2CSpectateSyncPacket m, FriendlyByteBuf buf) {
            buf.writeBoolean(m.active);
            buf.writeBoolean(m.attached);
            buf.writeVarInt(m.targetEntityId);
            buf.writeBoolean(m.targetUuid != null);
            if (m.targetUuid != null) {
                buf.writeUUID(m.targetUuid);
            }
            buf.writeUtf(m.targetName == null ? "" : m.targetName, 32);
            buf.writeByte(m.targetTeamIdx);
            buf.writeUtf(m.targetClassShort == null ? "" : m.targetClassShort, 8);
            buf.writeFloat(m.targetHealth);
            buf.writeFloat(m.targetMaxHealth);
            buf.writeFloat(m.targetAbsorption);
            buf.writeVarInt(m.targetKills);
            buf.writeVarInt(m.targetIndex);
            buf.writeVarInt(m.aliveCount);
            buf.writeBoolean(m.allowFreeRoam);
        }

        public static S2CSpectateSyncPacket decode(FriendlyByteBuf buf) {
            boolean active = buf.readBoolean();
            boolean attached = buf.readBoolean();
            int targetEntityId = buf.readVarInt();
            UUID targetUuid = buf.readBoolean() ? buf.readUUID() : null;
            String targetName = buf.readUtf(32);
            int targetTeamIdx = buf.readByte();
            String targetClassShort = buf.readUtf(8);
            float targetHealth = buf.readFloat();
            float targetMaxHealth = buf.readFloat();
            float targetAbsorption = buf.readFloat();
            int targetKills = buf.readVarInt();
            int targetIndex = buf.readVarInt();
            int aliveCount = buf.readVarInt();
            boolean allowFreeRoam = buf.readBoolean();
            return new S2CSpectateSyncPacket(
                active, attached, targetEntityId, targetUuid, targetName,
                targetTeamIdx, targetClassShort, targetHealth, targetMaxHealth,
                targetAbsorption, targetKills, targetIndex, aliveCount, allowFreeRoam
            );
        }
    }

    public record C2SSpectateActionPacket(int action, @Nullable UUID targetUuid) {
        public static void encode(C2SSpectateActionPacket m, FriendlyByteBuf buf) {
            buf.writeByte(m.action);
            buf.writeBoolean(m.targetUuid != null);
            if (m.targetUuid != null) {
                buf.writeUUID(m.targetUuid);
            }
        }

        public static C2SSpectateActionPacket decode(FriendlyByteBuf buf) {
            int action = buf.readByte();
            UUID targetUuid = buf.readBoolean() ? buf.readUUID() : null;
            return new C2SSpectateActionPacket(action, targetUuid);
        }
    }

    public PvpBattleMod() {
        var modBus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(GauntletIntegration::offer);
        modBus.addListener(this::onBuildCreativeTab);
        BattleScrolls.register(modBus);
        HolyBell.register(modBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, PvpBattleConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, PvpBattleConfig.CLIENT_SPEC);

        NET.messageBuilder(S2CSyncBattlePacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CSyncBattlePacket::encode)
            .decoder(S2CSyncBattlePacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PvpBattleClient.handleSync(m)))
            .add();

        NET.messageBuilder(C2SCastSwapScrollPacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
            .encoder(C2SCastSwapScrollPacket::encode)
            .decoder(C2SCastSwapScrollPacket::decode)
            .consumerMainThread((m, ctx) -> {
                ServerPlayer sender = ctx.get().getSender();
                if (sender != null) {
                    InteractionHand hand = m.handIdx() == 1 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                    SwapScroll.executeFromPacket(sender, m.mode(), hand, m.targetId());
                }
            })
            .add();

        NET.messageBuilder(S2CSpectateSyncPacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CSpectateSyncPacket::encode)
            .decoder(S2CSpectateSyncPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SpectateClient.handleSync(m)))
            .add();

        NET.messageBuilder(C2SSpectateActionPacket.class, 3, NetworkDirection.PLAY_TO_SERVER)
            .encoder(C2SSpectateActionPacket::encode)
            .decoder(C2SSpectateActionPacket::decode)
            .consumerMainThread((m, ctx) -> {
                ServerPlayer sender = ctx.get().getSender();
                if (sender != null) {
                    SpectateManager.handleAction(sender, m.action(), m.targetUuid());
                }
            })
            .add();

        NET.messageBuilder(AirDrops.Marker.class,4,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(AirDrops.Marker::write).decoder(AirDrops.Marker::read)
            .consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->AirDropClient.receive(m))).add();
        NET.messageBuilder(Cupid.Status.class,5,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->b.writeBoolean(m.active())).decoder(b->new Cupid.Status(b.readBoolean()))
            .consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->CupidClient.receive(m.active()))).add();
        NET.messageBuilder(MapTeleportPolicy.Status.class,6,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->b.writeBoolean(m.allowed())).decoder(b->new MapTeleportPolicy.Status(b.readBoolean()))
            .consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->MapTeleportClient.receive(m.allowed()))).add();
        NET.messageBuilder(Danger.Cue.class,7,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Danger.Cue::write).decoder(Danger.Cue::read)
            .consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->DangerClient.receive(m))).add();
        NET.messageBuilder(PrivateRecap.class,8,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(PrivateRecap::write).decoder(PrivateRecap::read).consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->RecapScreen.receive(m))).add();
        NET.messageBuilder(CombatFeedback.Packet.class,9,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(CombatFeedback.Packet::write).decoder(CombatFeedback.Packet::read).consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->CombatFeedbackClient.receive(m))).add();
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(BattleScrolls.TELEPORT);
            event.accept(BattleScrolls.REVIVAL);
            event.accept(BattleScrolls.BINDING);
            event.accept(BattleScrolls.DEMON);
            event.accept(BattleScrolls.SWAP);
            event.accept(BattleScrolls.CUPID);
        }
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        ArenaBounds.reloadSafeSpotsFromPvpLoot();
        FollowerCleanup.onServerStarting(event.getServer());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        if (BattleManager.isRunning()) {
            BattleManager.stopMatch(event.getServer(), false, false);
        }
        AirDrops.stop(event.getServer());
        MapTeleportPolicy.reset(); Recap.reset();
        FollowerCleanup.onServerStopping();
        MatchStats.shutdown(event.getServer());
        HolyBell.stop(event.getServer());
    }

    @SubscribeEvent
    public void onEntityLeave(net.minecraftforge.event.entity.EntityLeaveLevelEvent event){
        HolyBell.entityLeft(event.getEntity());
        if(event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living)MatchStats.bossLeft(living);
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        RoundDrops.join(event);
        FollowerCleanup.onEntityJoinLevel(event);
    }

    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public void onRaidTick(TickEvent.ServerTickEvent event) {
        if(event.phase==TickEvent.Phase.END) BattleManager.endRaidTick(event.getServer());
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        BattleManager.onServerTick(event.getServer());
        AirDrops.tick(event.getServer());
        MapTeleportPolicy.tick(event.getServer()); Recap.tick(event.getServer().overworld().getGameTime()); BossReadabilityAdapters.tick(event.getServer()); MagicReadabilityAdapters.tick(event.getServer()); CombatReadability.tick();
        BattleScrolls.tick(event.getServer());
        HolyBell.tick(event.getServer());
    }

    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public void onCupidBoundary(TickEvent.ServerTickEvent event){
        // At START all work of the previous tick, including late END listeners, is finished.
        if(event.phase==TickEvent.Phase.START){Cupid.tick(event.getServer());BossAnnounce.tick(event.getServer());MatchStats.boundary(event.getServer());}
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST,receiveCanceled=true)
    public void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)){MatchStats.stageBossDeath(event); return;}
        if(event.isCanceled()){Recap.abandonLife(victim.getUUID());MatchStats.abandon(victim.getUUID());return;}
        MatchStats.stageDeath(victim,event.getSource());
        ServerPlayer killer = Judgment.executionKing(victim);
        if(killer!=null) { /* explicit timeout verdict source */ } else if (event.getSource().getEntity() instanceof ServerPlayer sp) {
            killer = sp;
        } else if (victim.getKillCredit() instanceof ServerPlayer sp) {
            killer = sp;
        }
        Recap.stage(victim,event.getSource());
        BattleManager.onPlayerDeath(victim, killer);
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            BattleScrolls.invalidate(sp.getUUID());
            HolyBell.releasePlayer(sp);
            BattleManager.onPlayerRespawn(sp, event.isEndConquered());
            if(!event.isEndConquered())Recap.respawn(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.server != null) {
            BattleManager.noteScrollLogin(sp);
            // Wait until all optional hero PlayerLoggedIn listeners have rehydrated state before settling.
            sp.server.tell(new net.minecraft.server.TickTask(0,()->{if(sp.server.getPlayerList().getPlayer(sp.getUUID())==sp)BattleManager.settleDeferredInventory(sp);}));
            Cupid.login(sp);Cupid.sync(sp);MapTeleportPolicy.sync(sp);
            if (BattleManager.isRunning()) {
                BattleManager.syncAll(sp.server);
                AirDrops.sync(sp);
            } else {
                BattleManager.syncPlayer(sp.server, sp);
            }
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        BattleScrolls.invalidate(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer sp) {
            Recap.leave(sp.getUUID());
            HolyBell.playerLeft(sp);
            BattleManager.onPlayerLogout(sp);
        } else if (BattleManager.isRunning()) {
            BattleManager.scheduleSyncNextTick();
        }
    }

    @SubscribeEvent
    public void onPlayerChangeDim(PlayerEvent.PlayerChangedDimensionEvent event) {
        Recap.leave(event.getEntity().getUUID());
        BattleScrolls.invalidate(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer sp && sp.server != null) {
            HolyBell.playerLeft(sp);
            BattleManager.syncPlayer(sp.server, sp);
        }
    }

    /**
     * 严格房主判定：
     * - 单人/局域网联机：仅限房主本人（isSingleplayerOwner），即使开启允许作弊，其他联机玩家也无法执行。
     * - 独立开服：仅限最高权限服主（OP 等级 4）或服务端控制台。
     */
    static boolean isHostPlayer(ServerPlayer sp) {
        if (sp == null || sp.server == null) return false;
        if (sp.server.isSingleplayer()) {
            return sp.server.isSingleplayerOwner(sp.getGameProfile());
        }
        return sp.hasPermissions(4);
    }

    private static boolean isHostSource(CommandSourceStack src) {
        if (!src.isPlayer()) {
            return src.hasPermission(2);
        }
        return isHostPlayer(src.getPlayer());
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("recap").executes(c->Recap.replay(c.getSource().getPlayerOrException())));
        event.getDispatcher().register(Commands.literal("matchstats").requires(src->src.hasPermission(2)||isHostSource(src)).executes(c->MatchStats.status(c.getSource())));
        BattleScrolls.registerCommand(event.getDispatcher());
        LobbyTeamManager.registerCommands(event.getDispatcher());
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
                        BattleManager.stopMatch(ctx.getSource().getServer(), false, true);
                        ctx.getSource().sendSuccess(() -> Component.literal("§e大逃杀已停止，侧边栏已恢复为白昼圣殿集结态，全员技能树已重置。"), true);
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
                .then(Commands.literal("spectate")
                    .requires(CommandSourceStack::isPlayer)
                    .executes(ctx -> {
                        String msg = SpectateManager.commandSpectate(ctx.getSource().getPlayerOrException(), null);
                        ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                        return 1;
                    })
                    .then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> {
                            String msg = SpectateManager.commandSpectate(
                                ctx.getSource().getPlayerOrException(),
                                EntityArgument.getPlayer(ctx, "target")
                            );
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                            return 1;
                        })
                    )
                )
                .then(Commands.literal("team")
                    .requires(PvpBattleMod::isHostSource)
                    .then(Commands.literal("balance")
                        .executes(ctx -> {
                            String msg = LobbyTeamManager.balanceOnlineTeams(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), true);
                            return 1;
                        })
                    )
                    .then(Commands.literal("clearall")
                        .executes(ctx -> {
                            String msg = LobbyTeamManager.clearAllTeams(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), true);
                            return 1;
                        })
                    )
                    .then(Commands.literal("prune")
                        .executes(ctx -> {
                            String msg = LobbyTeamManager.pruneOfflineSlots(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), true);
                            return 1;
                        })
                    )
                )
                .then(Commands.literal("lobby")
                    .requires(src -> src.hasPermission(2))
                    .then(Commands.literal("menu")
                        .executes(ctx -> {
                            LobbyTeamManager.openMenu(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                    )
                    .then(Commands.literal("random")
                        .executes(ctx -> {
                            LobbyTeamManager.randomJoin(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                    )
                    .then(Commands.literal("start")
                        .executes(ctx -> {
                            LobbyTeamManager.tryHostStart(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                    )
                    .then(Commands.literal("running")
                        .executes(ctx -> {
                            LobbyTeamManager.showRunningMenu(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                    )
                    .then(Commands.literal("welcome")
                        .executes(ctx -> {
                            LobbyTeamManager.onLobbyWelcome(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                    )
                )
        );
    }
}



