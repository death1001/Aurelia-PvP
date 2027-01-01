package pvp.pvploot;

import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.*;

@Mod(PvpLootMod.MOD_ID)
public final class PvpLootMod {
    public static final String MOD_ID = "pvploot";

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final RegistryObject<Block> COMMON_CHEST = BLOCKS.register("common_loot_chest", () -> new LootChestBlock(LootTier.COMMON));
    public static final RegistryObject<Block> RARE_CHEST = BLOCKS.register("rare_loot_chest", () -> new LootChestBlock(LootTier.RARE));
    public static final RegistryObject<Block> LEGENDARY_CHEST = BLOCKS.register("legendary_loot_chest", () -> new LootChestBlock(LootTier.LEGENDARY));

    public static final RegistryObject<Item> COMMON_CHEST_ITEM = ITEMS.register("common_loot_chest", () -> new BlockItem(COMMON_CHEST.get(), new Item.Properties()));
    public static final RegistryObject<Item> RARE_CHEST_ITEM = ITEMS.register("rare_loot_chest", () -> new BlockItem(RARE_CHEST.get(), new Item.Properties()));
    public static final RegistryObject<Item> LEGENDARY_CHEST_ITEM = ITEMS.register("legendary_loot_chest", () -> new BlockItem(LEGENDARY_CHEST.get(), new Item.Properties()));
    public static final RegistryObject<Item> PLAYER_COMPASS=ITEMS.register("player_compass",PlayerCompass::new);
    public static final RegistryObject<Item> TREASURE_COMPASS = ITEMS.register("treasure_compass", TreasureCompassItem::new);

    public static final RegistryObject<BlockEntityType<LootChestBlockEntity>> LOOT_CHEST_BE = BLOCK_ENTITIES.register(
        "loot_chest",
        () -> BlockEntityType.Builder.of(
            LootChestBlockEntity::new,
            COMMON_CHEST.get(), RARE_CHEST.get(), LEGENDARY_CHEST.get()
        ).build(null)
    );

    public static final RegistryObject<CreativeModeTab> LOOT_TAB = TABS.register("pvploot_tab", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.pvploot"))
        .icon(() -> new ItemStack(LEGENDARY_CHEST_ITEM.get()))
        .displayItems((params, out) -> {
            out.accept(COMMON_CHEST_ITEM.get());
            out.accept(RARE_CHEST_ITEM.get());
            out.accept(LEGENDARY_CHEST_ITEM.get());
            out.accept(TREASURE_COMPASS.get());
        })
        .build());

    public static final ThreadLocal<Boolean> INTERNAL_SYNC = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final String PROTOCOL = "3";
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(MOD_ID, "main"),
        () -> PROTOCOL,
        PROTOCOL::equals,
        PROTOCOL::equals
    );

    public record S2CHighlightChestsPacket(List<LootChestSavedData.ScanHit> hits, int durationTicks) {
        public static void encode(S2CHighlightChestsPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.durationTicks);
            buf.writeVarInt(m.hits.size());
            for (LootChestSavedData.ScanHit h : m.hits) {
                buf.writeBlockPos(h.pos());
                buf.writeByte(h.tier().ordinal());
            }
        }
        public static S2CHighlightChestsPacket decode(FriendlyByteBuf buf) {
            int dur = buf.readVarInt();
            int n = Math.min(256, buf.readVarInt());
            List<LootChestSavedData.ScanHit> list = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                BlockPos pos = buf.readBlockPos();
                LootTier tier = LootTier.byOrdinal(buf.readByte());
                list.add(new LootChestSavedData.ScanHit(pos, tier, 0));
            }
            return new S2CHighlightChestsPacket(list, dur);
        }
    }

    public record S2CRemoveHighlightPacket(BlockPos pos) {
        public static void encode(S2CRemoveHighlightPacket m, FriendlyByteBuf buf) {
            buf.writeBlockPos(m.pos);
        }
        public static S2CRemoveHighlightPacket decode(FriendlyByteBuf buf) {
            return new S2CRemoveHighlightPacket(buf.readBlockPos());
        }
    }

    public record S2CClearHighlightsPacket() {
        public static void encode(S2CClearHighlightsPacket m, FriendlyByteBuf buf) {}
        public static S2CClearHighlightsPacket decode(FriendlyByteBuf buf) {
            return new S2CClearHighlightsPacket();
        }
    }

    public PvpLootMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, PvpLootConfig.COMMON_SPEC);

        NET.messageBuilder(S2CHighlightChestsPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CHighlightChestsPacket::encode)
            .decoder(S2CHighlightChestsPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PvpLootClient.applyHighlights(m)))
            .add();

        NET.messageBuilder(S2CRemoveHighlightPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CRemoveHighlightPacket::encode)
            .decoder(S2CRemoveHighlightPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PvpLootClient.removeHighlight(m.pos())))
            .add();

        NET.messageBuilder(S2CClearHighlightsPacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CClearHighlightsPacket::encode)
            .decoder(S2CClearHighlightsPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> PvpLootClient::clearHighlights))
            .add();

        NET.messageBuilder(PlayerCompass.Radar.class,3,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(PlayerCompass.Radar::encode).decoder(PlayerCompass.Radar::decode)
            .consumerMainThread((m,ctx)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->PvpLootClient.radar(m))).add();
        NET.messageBuilder(ReconAction.class,4,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->{b.writeByte(m.button());b.writeByte(m.slot());})
            .decoder(b->new ReconAction(b.readUnsignedByte(),b.readUnsignedByte()))
            .consumerMainThread((m,ctx)->ReconAction.perform(ctx.get().getSender(),m)).add();
        MinecraftForge.EVENT_BUS.register(ReconAction.class);
        MinecraftForge.EVENT_BUS.register(PlayerCompass.class);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LootPoolManager.reloadAll();
        SpawnPoolManager.reload();
    }

    // Server.execute may run inline inside ChunkEvent.Load, before the chunk future completes.
    private final java.util.Queue<net.minecraft.world.level.ChunkPos> pending = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private int lastStartTick = -1;

    @SubscribeEvent
    public void onChunkLoad(net.minecraftforge.event.level.ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel sl && sl == sl.getServer().overworld())
            pending.offer(event.getChunk().getPos());
    }

    @SubscribeEvent
    public void flushLoaded(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || pending.isEmpty()) return;
        ServerLevel level = event.getServer().overworld();
        var retry = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        for (int left = 64; left > 0; left--) {
            var pos = pending.poll();
            if (pos == null) break;
            if (level.getChunkSource().getChunkNow(pos.x, pos.z) != null)
                LootChestSavedData.get(level).syncChunkSpawns(level, pos.x, pos.z);
            else if (level.hasChunk(pos.x, pos.z)) retry.add(pos);
        }
        pending.addAll(retry);
    }

    @SubscribeEvent
    public void clearPending(net.minecraftforge.event.server.ServerStoppedEvent event) {
        pending.clear();
        lastStartTick = -1;
    }

    @SubscribeEvent
    public void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener(new SimplePreparableReloadListener<Void>() {
            @Override
            protected Void prepare(ResourceManager rm, ProfilerFiller profiler) {
                return null;
            }
            @Override
            protected void apply(Void obj, ResourceManager rm, ProfilerFiller profiler) {
                LootPoolManager.reloadAll();
                SpawnPoolManager.reload();
            }
        });
    }

    /** Single canonical opening-kit item. Upgrade in place even when the backpack is full. */
    public static int kit(ServerPlayer p){
        var inv=p.getInventory(); int keep=-1, old=-1;
        var item=TREASURE_COMPASS.get(); var legacy=PLAYER_COMPASS.get();
        for(int i=0;i<inv.getContainerSize();i++){
            if(keep<0 && inv.getItem(i).is(item))keep=i;
            if(old<0 && inv.getItem(i).is(legacy))old=i;
        }
        int given=0;
        if(keep<0 && old>=0){
            var prev=inv.getItem(old); var next=new ItemStack(item);
            if(prev.hasTag())next.setTag(prev.getTag().copy());
            inv.setItem(old,next); keep=old; given=1;
        }
        if(keep>=0){
            for(int i=0;i<inv.getContainerSize();i++)if(i!=keep && (inv.getItem(i).is(legacy)||inv.getItem(i).is(item)))inv.setItem(i,ItemStack.EMPTY);
        }else if(inv.getFreeSlot()>=0 && inv.add(new ItemStack(item))){given=1;keep=0;}
        boolean pending=keep<0;
        var d=p.getPersistentData();
        if(pending&&!d.getBoolean("pvploot_pending"))p.displayClientMessage(Component.literal("§e请腾出一个背包空位，侦察罗盘将自动补发"),true);
        d.putBoolean("pvploot_pending",pending);
        inv.setChanged(); return given;
    }
    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
            Commands.literal("pvploot")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("starterkit").executes(ctx->{kit(ctx.getSource().getPlayerOrException());return 1;}))
                .then(Commands.literal("start")
                    .executes(ctx -> {
                        MinecraftServer server = ctx.getSource().getServer();
                        // AlbaHall rolls before the drop. BattleManager clears inventories and calls start again in the same tick.
                        if (lastStartTick == server.getTickCount()) {
                            for (ServerPlayer sp : server.getPlayerList().getPlayers()) kit(sp);
                            return 1;
                        }
                        SpawnPoolManager.reload();
                        LootPoolManager.reloadAll();
                        long newMatchId = 1L;
                        int activeCount = 0;
                        for (ServerLevel lvl : server.getAllLevels()) {
                            boolean isOverworld = (lvl == server.overworld());
                            LootChestSavedData data = LootChestSavedData.get(lvl);
                            long id = data.startNewMatch(lvl, isOverworld);
                            if (isOverworld) {
                                newMatchId = id;
                                activeCount = data.getActivePoolCount() + data.getManualCount();
                            }
                        }
                        NET.send(PacketDistributor.ALL.noArg(), new S2CClearHighlightsPacket());

                        int given = 0;
                        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                            given+=kit(sp);
                            sp.getPersistentData().remove(PlayerCompass.TARGET);
                            sp.getPersistentData().remove(PlayerCompass.CD);
                            sp.getPersistentData().remove(PlayerCompass.UNTIL);
                            sp.getPersistentData().remove(ReconAction.CHEST_CD);
                            sp.getCooldowns().removeCooldown(TREASURE_COMPASS.get());
                            sp.getCooldowns().removeCooldown(PLAYER_COMPASS.get());
                            sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 0.7f, 1.15f);
                            sp.sendSystemMessage(Component.literal("§6[PvP 对局开始] §a第 " + newMatchId + " 局已开启！本局已在全图随机激活 §e" + activeCount + "§a 个战利品宝箱，【侦察罗盘】左键寻箱，§c右键索敌 10 秒§a；两项独立冷却。"));
                        }
                        lastStartTick = server.getTickCount();
                        final long mid = newMatchId;
                        final int gCount = given;
                        final int aCount = activeCount;
                        ctx.getSource().sendSuccess(() -> Component.literal("§a已开启第 " + mid + " 局：从 " + SpawnPoolManager.getAllPoints().size() + " 个安全候选点中随机激活 " + aCount + " 个宝箱，新发放罗盘 " + gCount + " 个。"), true);
                        return 1;
                    })
                )
                .then(Commands.literal("clearspawned")
                    .executes(ctx -> {
                        ServerLevel lvl = ctx.getSource().getLevel();
                        int removed = LootChestSavedData.get(lvl).clearAllPoolSpawned(lvl);
                        NET.send(PacketDistributor.DIMENSION.with(lvl::dimension), new S2CClearHighlightsPacket());
                        ctx.getSource().sendSuccess(() -> Component.literal("§e已清空本维度已加载区块中 " + removed + " 个点位池生成的宝箱（未加载区块将在加载时自动清理，不会误删任何地图建筑）。"), true);
                        return 1;
                    })
                )
                .then(Commands.literal("givecompass")
                    .executes(ctx -> {
                        ServerPlayer sp = ctx.getSource().getPlayerOrException();
                        kit(sp);
                        ctx.getSource().sendSuccess(() -> Component.literal("§a已核对你的【侦察罗盘】；背包满时待补发"), false);
                        return 1;
                    })
                    .then(Commands.argument("targets", EntityArgument.players())
                        .executes(ctx -> {
                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "targets");
                            for (ServerPlayer sp : players) {
                                kit(sp);
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal("§a已向 " + players.size() + " 名玩家核对【侦察罗盘】；背包满时待补发"), true);
                            return players.size();
                        })
                    )
                )
                .then(Commands.literal("reload")
                    .executes(ctx -> {
                        LootPoolManager.reloadAll();
                        SpawnPoolManager.reload();
                        ctx.getSource().sendSuccess(() -> Component.literal("§a已重新加载战利品池与候选点位池（共 " + SpawnPoolManager.getZones().size() + " 个区域 / " + SpawnPoolManager.getAllPoints().size() + " 个候选点）"), true);
                        return 1;
                    })
                )
                .then(Commands.literal("info")
                    .executes(ctx -> {
                        ServerLevel lvl = ctx.getSource().getLevel();
                        LootChestSavedData data = LootChestSavedData.get(lvl);
                        Map<LootTier, int[]> summary = data.getSummaryCounts();
                        int[] c = summary.get(LootTier.COMMON);
                        int[] r = summary.get(LootTier.RARE);
                        int[] l = summary.get(LootTier.LEGENDARY);
                        ctx.getSource().sendSuccess(() -> Component.literal(
                            String.format("§b[PvP 宝箱统计] 局号 §e#%d §7| 候选池 §f%d §7| 本局激活 §e%d§7（手摆 %d）| §a普通 %d/%d 未开 §7| §d稀有 %d/%d 未开 §7| §6传说 %d/%d 未开",
                                data.getCurrentMatchId(), SpawnPoolManager.getAllPoints().size(), data.getActivePoolCount(), data.getManualCount(), c[1], c[0], r[1], r[0], l[1], l[0])
                        ), false);
                        return 1;
                    })
                )
        );
    }
}
