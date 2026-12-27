package pvp.zulantitan;

import com.mojang.logging.LogUtils;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import pvp.zulantitan.entity.ZulanTitanEntity;

import java.io.File;
import java.util.List;

/**
 * Opt-in 实机验收驱动（-PzulanVfxShowcase，绝不进入正式 JAR）。
 * 重点验收：Nano Banana 物品栏图标、泰坦协议 Buff HUD 图标、祖蓝微型召唤器（0.55x 350HP 友方微型泰坦）、
 * 祖蓝反应核（震地蓝环 + 2 枚 60s 友方浮游单元）与野生 Boss 对比尺寸。
 */
public final class ZulanVfxShowcase {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String OUT_PROP = System.getProperty(
        "zulan.vfx.capture",
        System.getProperty("taotie.vfx.capture", "")
    );
    private static volatile String pendingShot = null;
    private static volatile boolean finished = false;

    private ZulanVfxShowcase() {}

    private static boolean enabled() {
        return !OUT_PROP.isBlank();
    }

    @Mod.EventBusSubscriber(modid = ZulanTitanMod.MOD_ID)
    public static final class ServerDriver {
        private static int tick = -1;
        private static ZulanTitanEntity wildBoss;
        private static Husk enemyDummy;

        private static void buildStage(ServerLevel w) {
            for (int x = -18; x <= 18; x++) {
                for (int z = -10; z <= 26; z++) {
                    w.setBlockAndUpdate(new BlockPos(x, 159, z),
                        ((x + z) & 1) == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState());
                    for (int y = 160; y <= 172; y++) {
                        w.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                }
            }
            w.setDayTime(6000L);
            w.setWeatherParameters(12000, 0, false, false);
            w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, w.getServer());
            w.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, w.getServer());
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, w.getServer());
        }

        private static void placePlayer(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(p.serverLevel(), x, y, z, yaw, pitch);
            p.hurtMarked = true;
        }

        @SubscribeEvent
        public static void onServerTick(TickEvent.ServerTickEvent e) {
            if (!enabled() || finished || e.phase != TickEvent.Phase.END) return;
            MinecraftServer s = e.getServer();
            List<ServerPlayer> players = s.getPlayerList().getPlayers();
            if (players.isEmpty()) return;
            ServerPlayer p = players.get(0);
            ServerLevel w = p.serverLevel();
            tick++;

            switch (tick) {
                case 20 -> {
                    LOG.info("[ZULAN_REWARD_SHOWCASE] Setting up arena, hotbar icons, Titan Protocol buff, and wild Boss...");
                    p.setGameMode(GameType.SURVIVAL);
                    p.setInvulnerable(true);
                    p.getAbilities().mayfly = true;
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    buildStage(w);
                    placePlayer(p, 0.5, 162.2, -1.0, 0.0F, 12.0F);

                    // 放入两件新掉落物 + 刷怪蛋到快捷栏，并赋予泰坦协议 Buff（展示 HUD 图标）
                    p.getInventory().clearContent();
                    p.getInventory().setItem(0, new ItemStack(ZulanTitanMod.ZULAN_MINI_SUMMONER.get()));
                    p.getInventory().setItem(1, new ItemStack(ZulanTitanMod.ZULAN_REACTOR_CORE.get()));
                    p.getInventory().setItem(2, new ItemStack(ZulanTitanMod.ZULAN_TITAN_SPAWN_EGG.get()));
                    p.getInventory().selected = 0;
                    p.inventoryMenu.broadcastChanges();
                    p.addEffect(new MobEffectInstance(ZulanTitanMod.TITAN_PROTOCOL_EFFECT.get(), 2400, 0, false, true, true));

                    // 在右侧放一台野生 6 格祖蓝泰坦作为体型参照
                    wildBoss = ZulanTitanMod.ZULAN_TITAN.get().create(w);
                    if (wildBoss != null) {
                        wildBoss.moveTo(4.2, 160.0, 10.5, 180.0F, 0.0F);
                        wildBoss.yBodyRot = 180.0F;
                        wildBoss.yHeadRot = 180.0F;
                        wildBoss.setHomePos(new Vec3(4.2, 160.0, 10.5));
                        w.addFreshEntity(wildBoss);
                    }
                }
                case 36 -> {
                    // 使用祖蓝微型召唤器召唤 0.55x 友方微型泰坦（350 HP，不限时）
                    placePlayer(p, -2.5, 160.0, 7.2, 0.0F, 5.0F);
                    p.getInventory().selected = 0;
                    p.getMainHandItem().use(w, p, InteractionHand.MAIN_HAND);
                    // 补回 1 个召唤器放在快捷栏 0 号位便于截图展示图标
                    p.getInventory().setItem(0, new ItemStack(ZulanTitanMod.ZULAN_MINI_SUMMONER.get()));
                    p.inventoryMenu.broadcastChanges();
                }
                case 48 -> {
                    // 退后平视对比：左=0.55x 友方微型祖蓝泰坦，右=1.0x 野生 6 格祖蓝泰坦，下方=双物品图标，右上=泰坦协议 Buff 图标！
                    placePlayer(p, 0.8, 162.4, -2.0, 0.0F, 12.0F);
                }
                case 52 -> pendingShot = "01_mini_vs_wild_and_icons.png";
                case 75 -> {
                    // 放一个敌对僵尸假人，测试祖蓝反应核：小型震地蓝环 + 2 枚 60s 友方浮游单元自动射击！
                    enemyDummy = EntityType.HUSK.create(w);
                    if (enemyDummy != null) {
                        enemyDummy.setPos(0.5, 160.0, 6.5);
                        enemyDummy.setNoAi(true);
                        enemyDummy.setPersistenceRequired();
                        w.addFreshEntity(enemyDummy);
                    }
                    placePlayer(p, 0.5, 160.0, 1.5, 0.0F, 8.0F);
                    p.getInventory().selected = 1;
                    p.inventoryMenu.broadcastChanges();
                    p.getMainHandItem().use(w, p, InteractionHand.MAIN_HAND);
                }
                case 78 -> {
                    placePlayer(p, 0.5, 164.5, -5.5, 0.0F, 22.0F);
                }
                case 81 -> pendingShot = "02_reactor_core_wave_and_orbs.png";
                case 118 -> {
                    // 展示友方微型泰坦与 2 枚 60s 浮游单元围攻敌对目标的战斗画面
                    placePlayer(p, -6.5, 163.8, 1.0, -45.0F, 16.0F);
                }
                case 122 -> pendingShot = "03_mini_titan_and_orbs_combat.png";
                case 140 -> {
                    LOG.info("[ZULAN_REWARD_SHOWCASE] Complete! Requesting client exit.");
                    finished = true;
                }
                default -> {}
            }
        }
    }

    @Mod.EventBusSubscriber(modid = ZulanTitanMod.MOD_ID, value = Dist.CLIENT)
    public static final class ClientDriver {
        @SubscribeEvent
        public static void onRenderTick(TickEvent.RenderTickEvent e) {
            if (!enabled() || e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;

            if (mc.options.getCameraType() != CameraType.FIRST_PERSON) {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            }

            String shot = pendingShot;
            if (shot != null) {
                pendingShot = null;
                File outDir = new File(OUT_PROP);
                outDir.mkdirs();
                Screenshot.grab(outDir, shot, mc.getMainRenderTarget(), msg ->
                    LOG.info("[ZULAN_REWARD_SHOWCASE] Saved {} -> {}", shot, msg.getString()));
            }

            if (finished) {
                mc.stop();
            }
        }
    }
}
