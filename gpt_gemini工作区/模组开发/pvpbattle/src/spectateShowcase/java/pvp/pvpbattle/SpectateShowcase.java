package pvp.pvpbattle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.io.File;
import java.util.List;
import java.util.UUID;

/**
 * 仅在 `-PspectateShowcase` 显式开关下编译的实机验收驱动（正式包零混入）。
 * 在真实无光影 Forge 1.20.1 客户端（Embeddium + Oculus + Epic Fight + ImmediatelyFast + EntityCulling）
 * 中验证 SpectateCameraMixin / SpectateMouseMixin / 背后环视 / 过肩跟随 / 墙体防穿模 / 自由飞行与 HUD 布局。
 */
@Mod.EventBusSubscriber(modid = PvpBattleMod.MOD_ID, value = Dist.CLIENT)
public final class SpectateShowcase {
    private static final String OUT = System.getProperty("taotie.vfx.capture", "");
    private static volatile String pending = null;
    private static volatile boolean finished = false;
    private static volatile Runnable pendingClientAction = null;
    private static int tick = -60;
    private static Zombie targetEntity = null;

    private SpectateShowcase() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (OUT.isBlank() || event.phase != TickEvent.Phase.END || event.getServer().getPlayerCount() == 0) return;
        ServerPlayer sp = event.getServer().getPlayerList().getPlayers().get(0);
        ServerLevel level = sp.serverLevel();
        tick++;

        switch (tick) {
            case 20 -> {
                level.setDayTime(6000);
                level.setWeatherParameters(12000, 0, false, false);
                for (int x = -12; x <= 12; x++) {
                    for (int z = -12; z <= 18; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, 159, z), Blocks.STONE_BRICKS.defaultBlockState());
                        for (int y = 160; y <= 166; y++) {
                            level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                // 远处放几根景观柱让镜头旋转与远近有清晰参考物
                for (int y = 160; y <= 165; y++) {
                    level.setBlockAndUpdate(new BlockPos(-4, y, 10), Blocks.QUARTZ_PILLAR.defaultBlockState());
                    level.setBlockAndUpdate(new BlockPos(4, y, 10), Blocks.QUARTZ_PILLAR.defaultBlockState());
                    level.setBlockAndUpdate(new BlockPos(0, y, 14), Blocks.GOLD_BLOCK.defaultBlockState());
                }

                sp.setGameMode(GameType.SPECTATOR);
                sp.teleportTo(level, 0.5, 162.0, -4.0, 0.0F, 12.0F);
                sp.setDeltaMovement(Vec3.ZERO);

                Zombie z = EntityType.ZOMBIE.create(level);
                if (z != null) {
                    z.setPos(0.5, 160.0, 2.5);
                    z.setYRot(0.0F);
                    z.setYHeadRot(0.0F);
                    z.yBodyRot = 0.0F;
                    z.setXRot(0.0F);
                    z.setNoAi(true);
                    z.setSilent(true);
                    z.setCustomName(Component.literal("AureliaKnight"));
                    z.setCustomNameVisible(true);
                    z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                    z.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                    z.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
                    z.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
                    z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
                    z.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                    level.addFreshEntity(z);
                    targetEntity = z;
                }

                // 推送一份真实的大逃杀 HUD 状态包，验证全套 HUD 不互相遮挡
                PvpBattleMod.S2CSyncBattlePacket brPkt = new PvpBattleMod.S2CSyncBattlePacket(
                    BattleManager.MODE_WAITING, 3, 5, 1200, false,
                    0.0, 0.0, 380.0, 40.0, 60.0, 180.0, 2.0,
                    6, 2, 2, 1, 1, 1, "",
                    List.of(
                        new PvpBattleMod.KillEntry("AureliaKnight", 4, 1, true, false),
                        new PvpBattleMod.KillEntry("BlueArcher", 2, 2, true, false),
                        new PvpBattleMod.KillEntry("VfxTester", 1, 1, false, true)
                    ),
                    List.of(
                        new PvpBattleMod.TeamRoster(1, List.of(new PvpBattleMod.MemberEntry("AureliaKnight", "战", false))),
                        new PvpBattleMod.TeamRoster(2, List.of(new PvpBattleMod.MemberEntry("BlueArcher", "弓", false)))
                    ),
                    1,
                    List.of(
                        new PvpBattleMod.SquadMateEntry("AureliaKnight", "战", 16.0F, 20.0F, 4.0F, true, 0.5, 2.5, 0)
                    ), 0, 0, false
                );
                PvpBattleMod.NET.send(PacketDistributor.PLAYER.with(() -> sp), brPkt);
            }
            case 45 -> {
                if (targetEntity == null) throw new AssertionError("Missing targetEntity");
                sp.setCamera(targetEntity);
                sendSpectateSync(sp, true, targetEntity.getId(), "AureliaKnight", 1, "战", 16.0F, 20.0F, 4.0F, 4, 1, 6);
            }
            case 62 -> {
                pendingClientAction = () -> {
                    var mc = Minecraft.getInstance();
                    var cam = mc.gameRenderer.getMainCamera();
                    double d = cam.getPosition().distanceTo(targetEntity.position().add(0, targetEntity.getEyeHeight(), 0));
                    System.out.println("[SPECTATE_VERIFY] 01_free_orbit attached=" + SpectateClient.isAttachedActive()
                        + " detached=" + cam.isDetached() + " dist=" + String.format("%.2f", d));
                    if (!SpectateClient.isAttachedActive() || !cam.isDetached() || d < 3.0) {
                        throw new AssertionError("Expected behind-target camera, got attached=" + SpectateClient.isAttachedActive() + " detached=" + cam.isDetached() + " dist=" + d);
                    }
                };
                pending = "01_free_orbit_back.png";
            }
            case 75 -> {
                // 模拟鼠标向右绕行旋转 + 滚轮拉远到 5.8m
                pendingClientAction = () -> {
                    SpectateClient.setZoomDistance(5.8D);
                    // 用客户端测试模拟旋转：切过肩或通过反射/直接测试环视角度
                    try {
                        var fYaw = SpectateClient.class.getDeclaredField("orbitYaw");
                        var fPitch = SpectateClient.class.getDeclaredField("orbitPitch");
                        fYaw.setAccessible(true);
                        fPitch.setAccessible(true);
                        fYaw.setFloat(null, 52.0F);
                        fPitch.setFloat(null, 22.0F);
                    } catch (Throwable t) {
                        throw new RuntimeException(t);
                    }
                };
            }
            case 88 -> {
                pendingClientAction = () -> {
                    var mc = Minecraft.getInstance();
                    var cam = mc.gameRenderer.getMainCamera();
                    double d = cam.getPosition().distanceTo(targetEntity.position().add(0, targetEntity.getEyeHeight(), 0));
                    System.out.println("[SPECTATE_VERIFY] 02_orbit_zoom dist=" + String.format("%.2f", d)
                        + " yaw=" + String.format("%.1f", cam.getYRot()));
                    if (d < 4.8) {
                        throw new AssertionError("Expected zoomed distance ~5.8, got " + d);
                    }
                };
                pending = "02_free_orbit_rotated_zoom.png";
            }
            case 100 -> {
                // 切到过肩跟随模式 + 拉近到 3.4m，并给目标换一个低血量状态验证红血条
                sendSpectateSync(sp, true, targetEntity.getId(), "AureliaKnight", 2, "法", 5.0F, 20.0F, 0.0F, 4, 2, 6);
                pendingClientAction = () -> {
                    SpectateClient.setViewMode(SpectateClient.VIEW_SHOULDER_FOLLOW);
                    SpectateClient.setZoomDistance(3.4D);
                };
            }
            case 125 -> {
                pendingClientAction = () -> {
                    var mc = Minecraft.getInstance();
                    var cam = mc.gameRenderer.getMainCamera();
                    System.out.println("[SPECTATE_VERIFY] 03_shoulder mode=" + SpectateClient.getViewMode()
                        + " camPos=" + cam.getPosition());
                };
                pending = "03_shoulder_follow.png";
            }
            case 135 -> {
                // 在目标背后 2 格放一堵石砖墙，验证相机自动防穿模拉近
                for (int x = -3; x <= 3; x++) {
                    for (int y = 160; y <= 165; y++) {
                        level.setBlockAndUpdate(new BlockPos(x, y, 0), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                    }
                }
                pendingClientAction = () -> SpectateClient.setZoomDistance(5.5D);
            }
            case 150 -> {
                pendingClientAction = () -> {
                    var mc = Minecraft.getInstance();
                    var cam = mc.gameRenderer.getMainCamera();
                    double d = cam.getPosition().distanceTo(targetEntity.position().add(0, targetEntity.getEyeHeight(), 0));
                    System.out.println("[SPECTATE_VERIFY] 04_wall_guard dist=" + String.format("%.2f", d)
                        + " camZ=" + String.format("%.2f", cam.getPosition().z));
                    if (d > 3.2) {
                        throw new AssertionError("Wall clip guard failed! Expected clamped dist < 3.2, got " + d);
                    }
                };
                pending = "04_wall_clip_guard.png";
            }
            case 162 -> {
                // 清理墙体并脱离附着进入自由飞行观战
                for (int x = -3; x <= 3; x++) {
                    for (int y = 160; y <= 165; y++) {
                        level.setBlockAndUpdate(new BlockPos(x, y, 0), Blocks.AIR.defaultBlockState());
                    }
                }
                sp.setCamera(sp);
                sp.teleportTo(level, 0.5, 164.0, -4.5, 0.0F, 22.0F);
                sendSpectateSync(sp, false, -1, "", 0, "", 0.0F, 20.0F, 0.0F, 0, 0, 6);
            }
            case 178 -> {
                pendingClientAction = () -> {
                    System.out.println("[SPECTATE_VERIFY] 05_free_roam attached=" + SpectateClient.isAttachedActive()
                        + " freeRoam=" + SpectateClient.isFreeRoamActive());
                    if (SpectateClient.isAttachedActive() || !SpectateClient.isFreeRoamActive()) {
                        throw new AssertionError("Expected free-roam state!");
                    }
                };
                pending = "05_free_roam_hud.png";
            }
            case 195 -> finished = true;
        }
    }

    private static void sendSpectateSync(ServerPlayer sp, boolean attached, int entityId, String name,
                                         int teamIdx, String cls, float hp, float maxHp, float abs,
                                         int kills, int idx, int alive) {
        PvpBattleMod.S2CSpectateSyncPacket pkt = new PvpBattleMod.S2CSpectateSyncPacket(
            true, attached, entityId, attached ? UUID.randomUUID() : null,
            name, teamIdx, cls, hp, maxHp, abs, kills, idx, alive, true
        );
        PvpBattleMod.NET.send(PacketDistributor.PLAYER.with(() -> sp), pkt);
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (OUT.isBlank() || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        Runnable act = pendingClientAction;
        if (act != null) {
            pendingClientAction = null;
            act.run();
        }
        String file = pending;
        if (file != null) {
            pending = null;
            Screenshot.grab(new File(OUT), file, mc.getMainRenderTarget(),
                msg -> System.out.println("[SPECTATE_CAPTURE] " + file + " graphics=" + mc.options.graphicsMode().get()));
        }
        if (finished) {
            mc.stop();
        }
    }
}
