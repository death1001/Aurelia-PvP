package pvp.playerstats;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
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
import net.puffish.skillsmod.api.SkillsAPI;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Mod(PlayerStatsMod.MOD_ID)
public final class PlayerStatsMod {
    public static final String MOD_ID = "playerstats";
    private static final String PROTOCOL = "1";
    private static final Set<String> VALID_CLASSES = Set.of("warrior", "mage", "archer", "support");
    private static final Pattern PVP_DMG_TAG = Pattern.compile("^pvp_dmg_(weapons|staves|bows)_(\\d+)(?:_[a-z0-9_]+)?$");

    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(MOD_ID, "main"),
        () -> PROTOCOL,
        PROTOCOL::equals,
        PROTOCOL::equals
    );

    public record C2SRequestSyncPacket() {
        public static void encode(C2SRequestSyncPacket m, FriendlyByteBuf buf) {}
        public static C2SRequestSyncPacket decode(FriendlyByteBuf buf) { return new C2SRequestSyncPacket(); }
    }

    public record S2CSyncStatsPacket(
        String classId,
        int tagWeaponPct,
        int tagStaffPct,
        int tagBowPct,
        int berserkPct,
        double maxWeaponReductionCap
    ) {
        public static void encode(S2CSyncStatsPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.classId == null ? "" : m.classId, 32);
            buf.writeVarInt(m.tagWeaponPct);
            buf.writeVarInt(m.tagStaffPct);
            buf.writeVarInt(m.tagBowPct);
            buf.writeVarInt(m.berserkPct);
            buf.writeDouble(m.maxWeaponReductionCap);
        }

        public static S2CSyncStatsPacket decode(FriendlyByteBuf buf) {
            return new S2CSyncStatsPacket(
                buf.readUtf(32),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readDouble()
            );
        }
    }

    public PlayerStatsMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        PlayerStatsAttributes.register(modBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, PlayerStatsConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, PlayerStatsConfig.CLIENT_SPEC);
        MinecraftForge.EVENT_BUS.register(this);

        NET.messageBuilder(C2SRequestSyncPacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
            .encoder(C2SRequestSyncPacket::encode)
            .decoder(C2SRequestSyncPacket::decode)
            .consumerMainThread((m, ctx) -> {
                ServerPlayer sender = ctx.get().getSender();
                if (sender != null) syncPlayer(sender);
            })
            .add();

        NET.messageBuilder(S2CSyncStatsPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CSyncStatsPacket::encode)
            .decoder(S2CSyncStatsPacket::decode)
            .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PlayerStatsClient.handleSync(m)))
            .add();

        // 技能解锁或锁定后延迟 1 tick 同步，确保 TagReward 与属性已更新完毕
        SkillsAPI.registerSkillUnlockEvent((player, catId, skillId) -> scheduleSync(player));
        SkillsAPI.registerSkillLockEvent((player, catId, skillId) -> scheduleSync(player));
    }

    private static void scheduleSync(ServerPlayer player) {
        if (player == null || player.server == null) return;
        player.server.execute(() -> {
            if (!player.hasDisconnected()) {
                syncPlayer(player);
            }
        });
    }

    private static String detectClassId(ServerPlayer player) {
        for (String cls : VALID_CLASSES) {
            if (player.getTags().contains("pvp_class_" + cls)) {
                return cls;
            }
        }
        return "";
    }

    private static int readBerserkPct(ServerPlayer player) {
        if (player == null || player.server == null) return 0;
        CompoundTag pd = player.getPersistentData();
        if (!pd.contains("pvp_berserk_dmg_pct") || !pd.contains("pvp_berserk_expire")) return 0;
        long expire = pd.getLong("pvp_berserk_expire");
        long now = player.server.overworld().getGameTime();
        if (now > expire) return 0;
        return Math.max(0, pd.getInt("pvp_berserk_dmg_pct"));
    }

    public static void syncPlayer(ServerPlayer player) {
        if (player == null || player.connection == null) return;
        String cls = detectClassId(player);
        int wPct = 0, sPct = 0, bPct = 0;
        for (String tag : player.getTags()) {
            Matcher m = PVP_DMG_TAG.matcher(tag);
            if (m.matches()) {
                int val = Integer.parseInt(m.group(2));
                switch (m.group(1)) {
                    case "weapons" -> wPct += val;
                    case "staves" -> sPct += val;
                    case "bows" -> bPct += val;
                }
            }
        }
        int berserk = readBerserkPct(player);
        double cap = PlayerStatsAPI.getMaxWeaponReductionCap();
        NET.send(
            PacketDistributor.PLAYER.with(() -> player),
            new S2CSyncStatsPacket(cls, wPct, sPct, bPct, berserk, cap)
        );
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) syncPlayer(p);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) scheduleSync(p);
    }

    @SubscribeEvent
    public void onChangeDim(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) syncPlayer(p);
    }
}
