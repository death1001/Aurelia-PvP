package pvp.pvpbattle;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = PvpBattleMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PvpBattleClient {
    private static PvpBattleMod.S2CSyncBattlePacket state = null;
    private static long lastSyncMs = 0L;

    private static int swapSelectedMode = SwapScroll.MODE_JOIN_TARGET;
    private static InteractionHand swapActiveHand = InteractionHand.MAIN_HAND;
    private static boolean swapCanceled = false;
    private static boolean swapRightSuppressed = false;

    private static final String[] SWAP_MODE_TITLES = {
        "1. 加入对方队伍",
        "2. 交换对方队伍",
        "3. 将对方加入队伍"
    };
    private static final String[] SWAP_MODE_TAGS = {
        "我→对方队",
        "我↔对方",
        "对方→我队"
    };

    private PvpBattleClient() {}
    @SubscribeEvent public static void renderBell(net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(HolyBell.TYPE.get(),pvp.pvpbattle.client.HolyBellRenderer::new);}
    @SubscribeEvent public static void bellModels(net.minecraftforge.client.event.ModelEvent.RegisterAdditional e){e.register(new net.minecraft.resources.ResourceLocation("pvpbattle","item/holy_bell_frame"));e.register(new net.minecraft.resources.ResourceLocation("pvpbattle","item/holy_bell_chime"));}

    static boolean isSwapRightClickSuppressed() {
        return swapRightSuppressed;
    }

    static void onStartAimingSwapScroll(InteractionHand hand) {
        swapActiveHand = hand == null ? InteractionHand.MAIN_HAND : hand;
        swapCanceled = false;
    }

    static void onReleaseSwapScroll(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || player != mc.player) return;
        if (swapCanceled) {
            swapCanceled = false;
            return;
        }
        if (mc.screen != null) {
            // Opening pause menu / inventory / chat interrupted item use: treat as cancel instead of misfiring.
            swapRightSuppressed = true;
            mc.player.displayClientMessage(Component.literal("§7已取消交换卷轴施法"), true);
            return;
        }
        boolean matchActive = state != null && state.mode() != BattleManager.MODE_IDLE;
        Player aimed = SwapScroll.aimPlayer(player, SwapScroll.maxRange(), matchActive);
        UUID targetId = aimed != null ? aimed.getUUID() : null;
        int handIdx = swapActiveHand == InteractionHand.OFF_HAND ? 1 : 0;
        PvpBattleMod.NET.sendToServer(new PvpBattleMod.C2SCastSwapScrollPacket(swapSelectedMode, handIdx, targetId));
    }

    private static boolean isAimingSwapScroll(LocalPlayer p) {
        return p != null && p.isUsingItem() && p.getUseItem().is(BattleScrolls.SWAP.get());
    }

    public static void handleSync(PvpBattleMod.S2CSyncBattlePacket pkt) {
        if (pkt.mode() == BattleManager.MODE_IDLE) {
            state = null;
        } else {
            state = pkt;
            lastSyncMs = System.currentTimeMillis();
        }
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "battle_royale_hud", BR_HUD_OVERLAY);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "spectate_hud", SpectateClient.SPECTATE_HUD_OVERLAY);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "swap_scroll_hud", SWAP_SCROLL_HUD_OVERLAY);
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(SpectateClient.KEY_TOGGLE_VIEW);
    }

    private static int clientTeamIdxOf(Player p) {
        if (p == null) return 0;
        Team t = p.getTeam();
        if (t != null) {
            return switch (t.getName()) {
                case "al_t1" -> 1;
                case "al_t2" -> 2;
                case "al_t3" -> 3;
                case "al_t4" -> 4;
                default -> 0;
            };
        }
        return 0;
    }

    private static final IGuiOverlay SWAP_SCROLL_HUD_OVERLAY = (ForgeGui gui, GuiGraphics gg, float partialTick, int screenWidth, int screenHeight) -> {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || mc.screen != null || !isAimingSwapScroll(p)) return;
        Font font = mc.font;

        double range = SwapScroll.maxRange();
        boolean matchActive = state != null && state.mode() != BattleManager.MODE_IDLE;
        Player aimed = SwapScroll.aimPlayer(p, range, matchActive);

        final int w = 148;
        final int pad = 6;
        final int headerH = 16;
        final int targetH = 14;
        final int rowH = 14;
        final int footerH = 13;
        final int totalH = headerH + targetH + 4 + rowH * SwapScroll.MODE_COUNT + footerH + 3;

        int x = Math.min(screenWidth - w - 8, screenWidth / 2 + 16);
        int y = Math.max(24, Math.min(screenHeight - totalH - 24, screenHeight / 2 - totalH / 2));

        // 背景与边框
        gg.fill(x, y, x + w, y + totalH, 0xD40E121B);
        gg.fill(x, y, x + w, y + 2, 0xFFD946EF);
        gg.fill(x, y + totalH - 1, x + w, y + totalH, 0x994B5563);
        gg.fill(x, y, x + 1, y + totalH, 0x994B5563);
        gg.fill(x + w - 1, y, x + w, y + totalH, 0x994B5563);

        // 标题栏
        gg.fill(x + 1, y + 2, x + w - 1, y + headerH, 0xCC1C142B);
        gg.drawString(font, "§d✦ 交换卷轴", x + pad, y + 5, 0xFFFFFFFF, true);
        String scrollTip = "§7滚轮切换";
        gg.drawString(font, scrollTip, x + w - pad - font.width(scrollTip), y + 5, 0xFFFFFFFF, false);

        // 目标预览栏
        int ty = y + headerH + 3;
        if (aimed != null) {
            int myTeam = clientTeamIdxOf(p);
            int targetTeam = clientTeamIdxOf(aimed);
            boolean sameTeam = myTeam > 0 && myTeam == targetTeam;
            String badge = targetTeam > 0
                ? teamColor(targetTeam) + "[" + teamShortName(targetTeam) + "]"
                : "§e[自由人]";
            String suffix = sameTeam ? " §c(同队)" : "";
            int maxNameW = w - pad * 2 - font.width("§a目标: ") - font.width(badge) - font.width(suffix) - 2;
            String tLine = "§a目标: §f" + truncateToWidth(font, aimed.getName().getString(), maxNameW) + " " + badge + suffix;
            gg.drawString(font, tLine, x + pad, ty, 0xFFFFFFFF, false);
        } else {
            String noTarget = "§7瞄准玩家 (≤" + (int) Math.round(range) + "格)";
            gg.drawString(font, noTarget, x + pad, ty, 0xFF9CA3AF, false);
        }

        // 分割线
        int listY = y + headerH + targetH + 2;
        gg.fill(x + pad, listY - 2, x + w - pad, listY - 1, 0x664B5563);

        // 三个选项
        for (int i = 0; i < SwapScroll.MODE_COUNT; i++) {
            int ry = listY + i * rowH;
            boolean sel = (i == swapSelectedMode);
            if (sel) {
                gg.fill(x + 3, ry, x + w - 3, ry + rowH - 1, 0x66D946EF);
                gg.fill(x + 3, ry, x + 5, ry + rowH - 1, 0xFFFACC15);
            }
            String left = (sel ? "§e▶ §f" : "§7  ") + SWAP_MODE_TITLES[i];
            String right = (sel ? "§b" : "§8") + SWAP_MODE_TAGS[i];
            gg.drawString(font, left, x + pad, ry + 3, 0xFFFFFFFF, sel);
            gg.drawString(font, right, x + w - pad - font.width(right), ry + 3, 0xFFFFFFFF, false);
        }

        // 底部提示
        int fy = listY + rowH * SwapScroll.MODE_COUNT + 2;
        String footer = "§a松开右键释放 §8| §7左键取消";
        gg.drawString(font, footer, x + (w - font.width(footer)) / 2, fy, 0xFFFFFFFF, false);
    };

    private static String fmtTime(int ticks) {
        int sec = Math.max(0, (ticks + 19) / 20);
        int m = sec / 60;
        int s = sec % 60;
        return String.format("%02d:%02d", m, s);
    }

    public static PvpBattleMod.S2CSyncBattlePacket currentBattleState() {
        return state;
    }

    public static String formatCountdown(int ticks) {
        return fmtTime(ticks);
    }

    public static double currentInterpX(PvpBattleMod.S2CSyncBattlePacket st) {
        return interpCurX(st);
    }

    public static double currentInterpZ(PvpBattleMod.S2CSyncBattlePacket st) {
        return interpCurZ(st);
    }

    public static double currentInterpR(PvpBattleMod.S2CSyncBattlePacket st) {
        return interpCurR(st);
    }

    private static String relativeArrow(LocalPlayer p, double targetX, double targetZ) {
        Minecraft mc = Minecraft.getInstance();
        double refX = p.getX();
        double refZ = p.getZ();
        float refYaw = p.getYRot();
        if (SpectateClient.isAttachedActive() && mc.gameRenderer != null) {
            Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
            refX = camPos.x;
            refZ = camPos.z;
            refYaw = mc.gameRenderer.getMainCamera().getYRot();
        }
        double dx = targetX - refX;
        double dz = targetZ - refZ;
        if (dx * dx + dz * dz < 4.0D) return "◎";
        // MC yaw: 0=+Z(South), 90=-X(West), 180=-Z(North), 270=+X(East)
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double rel = (targetYaw - refYaw) % 360.0D;
        if (rel < -180.0D) rel += 360.0D;
        if (rel > 180.0D) rel -= 360.0D;
        // 8 directions
        if (rel >= -22.5 && rel < 22.5) return "↑正前";
        if (rel >= 22.5 && rel < 67.5) return "↗右前";
        if (rel >= 67.5 && rel < 112.5) return "→右侧";
        if (rel >= 112.5 && rel < 157.5) return "↘右后";
        if (rel <= -22.5 && rel > -67.5) return "↖左前";
        if (rel <= -67.5 && rel > -112.5) return "←左侧";
        if (rel <= -112.5 && rel > -157.5) return "↙左后";
        return "↓正后";
    }

    private static double shrinkFraction(PvpBattleMod.S2CSyncBattlePacket st) {
        if (st.mode() != BattleManager.MODE_SHRINKING || st.ticksRemaining() <= 0) return 0.0D;
        double elapsedTicks = Math.max(0.0D, (System.currentTimeMillis() - lastSyncMs) / 50.0D);
        return Math.min(1.0D, elapsedTicks / (double) st.ticksRemaining());
    }

    private static double interpCurX(PvpBattleMod.S2CSyncBattlePacket st) {
        double f = shrinkFraction(st);
        return f > 0.0D ? st.curX() + (st.nextX() - st.curX()) * f : st.curX();
    }

    private static double interpCurZ(PvpBattleMod.S2CSyncBattlePacket st) {
        double f = shrinkFraction(st);
        return f > 0.0D ? st.curZ() + (st.nextZ() - st.curZ()) * f : st.curZ();
    }

    private static double interpCurR(PvpBattleMod.S2CSyncBattlePacket st) {
        double f = shrinkFraction(st);
        return f > 0.0D ? st.curR() + (st.nextR() - st.curR()) * f : st.curR();
    }

    private static final IGuiOverlay BR_HUD_OVERLAY = (ForgeGui gui, GuiGraphics gg, float partialTick, int screenWidth, int screenHeight) -> {
        PvpBattleMod.S2CSyncBattlePacket st = state;
        if (st == null || st.mode() == BattleManager.MODE_IDLE) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui) return;
        Font font = mc.font;

        double refX = mc.getCameraEntity() != null ? mc.getCameraEntity().getX() : p.getX();
        double refZ = mc.getCameraEntity() != null ? mc.getCameraEntity().getZ() : p.getZ();
        double curX = interpCurX(st);
        double curZ = interpCurZ(st);
        double curR = interpCurR(st);
        double distToCur = Math.hypot(refX - curX, refZ - curZ);
        boolean outsideStorm = st.mode() != BattleManager.MODE_GRACE && st.mode() != BattleManager.MODE_VICTORY
            && p.level().dimension() == Level.OVERWORLD
            && (st.mode() == BattleManager.MODE_FINAL_CLOSED || distToCur > curR);

        // 1. 毒圈外屏幕四周柔和警示红/紫光晕
        if (outsideStorm && !p.isSpectator() && !p.isCreative()) {
            long now = System.currentTimeMillis();
            float pulse = 0.55f + 0.45f * (float) Math.sin((now % 1000L) / 1000.0 * Math.PI * 2.0);
            int a = ((int) (72 * pulse)) << 24;
            int col = a | 0x9B1C5A;
            int band = 14;
            gg.fill(0, 0, screenWidth, band, col);
            gg.fill(0, screenHeight - band, screenWidth, screenHeight, col);
            gg.fill(0, band, band, screenHeight - band, col);
            gg.fill(screenWidth - band, band, screenWidth, screenHeight - band, col);
        }

        // The raid card replaces all three ordinary match widgets, not the king's boss bar or combat HUD.
        if (st.huntRole()!=0) {
            String circle=st.mode()==BattleManager.MODE_VICTORY ? "结算 · "+st.winnerDisplay()
                : st.mode()==BattleManager.MODE_FINAL_CLOSED ? "终圈 · 全域毒圈"
                : outsideStorm ? "进圈 "+relativeArrow(p,curX,curZ)+" "+Math.max(1L,Math.round(distToCur-curR))+"格"
                : Math.hypot(refX-st.nextX(),refZ-st.nextZ())>st.nextR() ? "下圈 "+relativeArrow(p,st.nextX(),st.nextZ())+" "+fmtTime(st.ticksRemaining())
                : "圈内 · "+(st.mode()==BattleManager.MODE_SHRINKING?"缩圈 ":"下圈 ")+fmtTime(st.ticksRemaining());
            HuntHud.render(gg,font,st,screenWidth,screenHeight,circle,outsideStorm);
            return;
        }

        // 2. 屏幕正上方极简单行安全区方向条
        if (PvpBattleConfig.SHOW_TOP_DIRECTION_BAR.get()) {
            String topLine;
            int topBorder;
            if (st.mode() == BattleManager.MODE_VICTORY) {
                topLine = "§6✦ 胜利决出：" + st.winnerDisplay() + " §7| §e" + fmtTime(st.ticksRemaining()) + " 后返回白昼圣殿";
                topBorder = 0xFFE5B842;
            } else if (st.mode() == BattleManager.MODE_FINAL_CLOSED) {
                topLine = String.format("§4☠ 终局闭合！全域毒圈覆盖中 §7(§c-%.1f/s§7) §f| 决出最后胜者！", st.stormDps());
                topBorder = 0xFFDC2626;
            } else if (outsideStorm) {
                double needM = Math.max(1.0D, distToCur - curR);
                String dir = relativeArrow(p, curX, curZ);
                topLine = String.format("§c⚠ 毒圈外！向 §e%s §c奔跑 §f%.0fm §c进圈 §7(§c-%.1f/s§7)", dir, needM, st.stormDps());
                topBorder = 0xFFFF3B6B;
            } else if (st.mode() == BattleManager.MODE_GRACE) {
                boolean keepInv = st.respawnAllowed() && PvpBattleConfig.KEEP_INVENTORY_DURING_RESPAWN.get();
                topLine = keepInv
                    ? "§a安全发育期 §7| §f距第 1 圈预告 §e" + fmtTime(st.ticksRemaining()) + " §7| §a死亡可复活(保物品)"
                    : "§a安全发育期 §7| §f距第 1 圈预告 §e" + fmtTime(st.ticksRemaining()) + " §7| §a死亡可复活";
                topBorder = 0xFF4BE08A;
            } else {
                double distToNext = Math.hypot(refX - st.nextX(), refZ - st.nextZ());
                boolean inNext = distToNext <= st.nextR();
                String phaseTag = (st.mode() == BattleManager.MODE_SHRINKING ? "§c缩圈中 " : "§e待缩圈 ") + fmtTime(st.ticksRemaining());
                if (inNext) {
                    topLine = "§a已在下圈安全区内 §7| §f第 " + st.phase() + " 圈 " + phaseTag;
                    topBorder = 0xFF4BE08A;
                } else {
                    String dir = relativeArrow(p, st.nextX(), st.nextZ());
                    double toNextEdge = Math.max(1.0D, distToNext - st.nextR());
                    topLine = String.format("§b安全区内 §7| §f下圈方向 §e%s %.0fm §7| §f第 %d 圈 %s", dir, toNextEdge, st.phase(), phaseTag);
                    topBorder = 0xFF56CCF2;
                }
            }

            int tw = font.width(topLine);
            int bw = tw + 16;
            int bx = (screenWidth - bw) / 2;
            int by = 6;
            gg.fill(bx, by, bx + bw, by + 16, 0xCC0E121B);
            gg.fill(bx, by, bx + bw, by + 2, topBorder);
            gg.drawString(font, topLine, bx + 8, by + 5, 0xFFFFFFFF, true);
        }

        // 3. 右侧常驻大逃杀战况侧边栏（缩窄紧凑布局 + 击杀榜 + 剩余小队成员[名字+职业]，自动防右下角武器技能栏遮挡）
        renderCompactSidebar(gg, font, st, outsideStorm, screenWidth, screenHeight);

        // 4. 左上角己方小队专属状态卡片（队友实时血量、护盾、方向距离、待复活/可卷轴复活/断线保护状态）
        if (PvpBattleConfig.SHOW_SQUAD_HUD.get()) {
            renderSquadHud(gg, font, p, st);
        }
    };

    private static final int ROW_PAIR = 0;
    private static final int ROW_DIVIDER = 1;
    private static final int ROW_NOTE = 2;

    private record SidebarRow(int type, String left, String right, int indent, int bgColor, int height) {}

    static String teamColor(int teamIdx) {
        return switch (teamIdx) {
            case 1 -> "§c";
            case 2 -> "§b";
            case 3 -> "§2";
            case 4 -> "§d";
            default -> "§7";
        };
    }

    static String teamShortName(int teamIdx) {
        return switch (teamIdx) {
            case 1 -> "赤焰";
            case 2 -> "苍蓝";
            case 3 -> "翠影";
            case 4 -> "星辉";
            default -> "自由人(独狼)";
        };
    }

    static int teamAccentColor(int teamIdx) {
        return switch (teamIdx) {
            case 1 -> 0xFFEF4444;
            case 2 -> 0xFF38BDF8;
            case 3 -> 0xFF22C55E;
            case 4 -> 0xFFD946EF;
            default -> 0xFFE5B842;
        };
    }

    private static String compactDirArrow(LocalPlayer p, double targetX, double targetZ) {
        double dx = targetX - p.getX();
        double dz = targetZ - p.getZ();
        if (dx * dx + dz * dz < 4.0D) return "◎";
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double rel = (targetYaw - p.getYRot()) % 360.0D;
        if (rel < -180.0D) rel += 360.0D;
        if (rel > 180.0D) rel -= 360.0D;
        if (rel >= -22.5 && rel < 22.5) return "↑";
        if (rel >= 22.5 && rel < 67.5) return "↗";
        if (rel >= 67.5 && rel < 112.5) return "→";
        if (rel >= 112.5 && rel < 157.5) return "↘";
        if (rel <= -22.5 && rel > -67.5) return "↖";
        if (rel <= -67.5 && rel > -112.5) return "←";
        if (rel <= -112.5 && rel > -157.5) return "↙";
        return "↓";
    }

    private static void renderSquadHud(GuiGraphics gg, Font font, LocalPlayer p, PvpBattleMod.S2CSyncBattlePacket st) {
        int myTeam = st.myTeamIdx();
        List<PvpBattleMod.SquadMateEntry> mates = st.squadMates();
        if (myTeam < 1 || myTeam > 4 || mates == null || mates.isEmpty()) return;

        final int w = 122;
        final int pad = 5;
        final int headerH = 15;
        final int itemH = 20;
        final int totalH = headerH + 3 + mates.size() * itemH + 2;
        final int accent = teamAccentColor(myTeam);

        float scale = (float) Math.max(0.65D, Math.min(1.15D, PvpBattleConfig.SIDEBAR_SCALE.get()));
        PoseStack ps = gg.pose();
        ps.pushPose();
        ps.translate(6.0F, 26.0F, 0.0F);
        ps.scale(scale, scale, 1.0F);

        // 背景与边框
        gg.fill(0, 0, w, totalH, 0xCC0E121B);
        gg.fill(0, 0, w, 2, accent);
        gg.fill(0, totalH - 1, w, totalH, 0x994B5563);
        gg.fill(0, 0, 1, totalH, 0x994B5563);
        gg.fill(w - 1, 0, w, totalH, 0x994B5563);

        // 标题栏
        gg.fill(1, 2, w - 1, headerH, 0xCC182032);
        String header = teamColor(myTeam) + "● " + teamShortName(myTeam) + "小队";
        gg.drawString(font, header, pad, 4, 0xFFFFFFFF, true);

        int y = headerH + 3;
        for (PvpBattleMod.SquadMateEntry m : mates) {
            String badge = formatClassBadge(m.classShort());
            String statusText;
            if (m.status() == 0) {
                if (m.hasPos()) {
                    int dist = (int) Math.round(Math.hypot(m.x() - p.getX(), m.z() - p.getZ()));
                    statusText = "§b" + compactDirArrow(p, m.x(), m.z()) + " §f" + dist + "m";
                } else {
                    statusText = "§7异界";
                }
            } else if (m.status() == 1) {
                statusText = "§e复活中";
            } else if (m.status() == 3) {
                statusText = "§6断线保护";
            } else {
                statusText = st.respawnAllowed() ? "§7已阵亡" : "§c可卷轴拉";
            }

            int statusW = font.width(statusText);
            int badgeW = font.width(badge);
            int maxNameW = w - pad * 2 - badgeW - statusW - 5;
            String nameColor = m.status() == 0 ? "§f" : "§7";
            String nameStr = nameColor + truncateToWidth(font, m.name(), maxNameW);
            gg.drawString(font, badge + " " + nameStr, pad, y, 0xFFFFFFFF, false);
            gg.drawString(font, statusText, w - pad - statusW, y, 0xFFFFFFFF, false);

            // 血条 + 护盾条
            int barX = pad;
            int barY = y + 10;
            int barW = w - pad * 2 - 26;
            int barH = 5;
            gg.fill(barX, barY, barX + barW, barY + barH, 0xCC1F2937);

            float maxHp = Math.max(1.0f, m.maxHealth());
            float hp = Math.max(0.0f, Math.min(maxHp, m.health()));
            float hpRatio = hp / maxHp;
            if (m.status() == 0 && hpRatio > 0.0f) {
                int fillW = Math.max(1, Math.round(barW * hpRatio));
                int hpCol = hpRatio > 0.55f ? 0xFF22C55E : (hpRatio > 0.28f ? 0xFFF59E0B : 0xFFEF4444);
                gg.fill(barX, barY, barX + fillW, barY + barH, hpCol);
            }
            if (m.status() == 0 && m.absorption() > 0.05f) {
                float absRatio = Math.min(1.0f, m.absorption() / maxHp);
                int absW = Math.max(1, Math.round(barW * absRatio));
                gg.fill(barX, barY, barX + absW, barY + 2, 0xFFFACC15);
            }

            String hpLabel = m.status() == 0
                ? (m.absorption() >= 0.5f
                    ? String.format("§f%.0f§e+%.0f", hp, m.absorption())
                    : String.format("§f%.0f/%.0f", hp, maxHp))
                : "§8--";
            int hpLw = font.width(hpLabel);
            gg.drawString(font, hpLabel, w - pad - hpLw, barY - 1, 0xFFFFFFFF, false);

            y += itemH;
        }

        ps.popPose();
    }

    static String formatClassBadge(String classShort) {
        if (classShort == null || classShort.isEmpty()) return "§8[无]";
        return switch (classShort) {
            case "战" -> "§c[战]";
            case "法" -> "§b[法]";
            case "弓" -> "§a[弓]";
            case "辅" -> "§e[辅]";
            default -> "§7[" + classShort + "]";
        };
    }

    static String truncateToWidth(Font font, String text, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) return "";
        if (font.width(text) <= maxWidth) return text;
        String ell = "…";
        int ellW = font.width(ell);
        if (maxWidth <= ellW) return font.plainSubstrByWidth(text, maxWidth);
        return font.plainSubstrByWidth(text, maxWidth - ellW) + ell;
    }

    private static void renderCompactSidebar(GuiGraphics gg, Font font, PvpBattleMod.S2CSyncBattlePacket st,
                                             boolean outsideStorm, int screenWidth, int screenHeight) {
        final int w = 102;
        final int pad = 4;
        final int rowH = 10;
        final int divH = 5;
        final int headerH = 17;
        final int bottomPad = 3;

        float scale = (float) Math.max(0.60D, Math.min(1.20D, PvpBattleConfig.SIDEBAR_SCALE.get()));
        int visW = Math.round(w * scale);
        int sxScreen = screenWidth - visW - 6 + PvpBattleConfig.SIDEBAR_OFFSET_X.get();
        int syScreen = Math.max(24, 26 + PvpBattleConfig.SIDEBAR_OFFSET_Y.get());

        // 为右下角武器技能栏 (AlexHudOverlay: y = screenHeight - 94) 保留安全边距
        int maxBottomScreen = screenHeight - 102;
        int maxLogicalH = Math.max(92, (int) Math.floor((maxBottomScreen - syScreen) / scale));

        List<SidebarRow> rows = new ArrayList<>();
        int usedH = headerH + 2; // 标题栏下方 2px 呼吸间距

        // 核心战况 5 行
        String stageText = switch (st.mode()) {
            case BattleManager.MODE_GRACE -> "§a发育期";
            case BattleManager.MODE_WAITING -> "§e" + st.phase() + "/" + st.maxPhases() + "圈·预告";
            case BattleManager.MODE_SHRINKING -> "§c" + st.phase() + "/" + st.maxPhases() + "圈·缩圈";
            case BattleManager.MODE_FINAL_CLOSED -> "§4终局闭合";
            case BattleManager.MODE_VICTORY -> "§6胜利结算";
            default -> "空闲";
        };
        rows.add(new SidebarRow(ROW_PAIR, "阶段", stageText, 0, 0, rowH));
        rows.add(new SidebarRow(ROW_PAIR, "倒计时", st.mode() == BattleManager.MODE_FINAL_CLOSED ? "§c全域毒圈" : "§f" + fmtTime(st.ticksRemaining()), 0, 0, rowH));
        rows.add(new SidebarRow(ROW_PAIR, "半径", st.mode() == BattleManager.MODE_FINAL_CLOSED ? "§c0m" : String.format("§b%.0f§7→§f%.0fm", st.curR(), st.nextR()), 0, 0, rowH));
        boolean keepInv = st.respawnAllowed() && PvpBattleConfig.KEEP_INVENTORY_DURING_RESPAWN.get();
        rows.add(new SidebarRow(ROW_PAIR, "复活", st.respawnAllowed() ? (keepInv ? "§a允许·保物" : "§a允许") : "§c关闭·掉落", 0, 0, rowH));
        rows.add(new SidebarRow(ROW_PAIR, "存活", "§e" + st.aliveTotal() + "人", 0, 0, rowH));
        usedH += 5 * rowH;

        // 分区 1：击杀榜
        rows.add(new SidebarRow(ROW_DIVIDER, "", "", 0, 0, divH));
        rows.add(new SidebarRow(ROW_PAIR, "§6▸ 击杀榜", "§7我:§f" + st.myKills(), 0, 0, rowH));
        usedH += divH + rowH;

        List<PvpBattleMod.KillEntry> killBoard = st.killBoard() == null ? List.of() : st.killBoard();
        if (killBoard.isEmpty()) {
            rows.add(new SidebarRow(ROW_NOTE, "§7暂无击杀", "", 4, 0, rowH));
            usedH += rowH;
        } else {
            int maxKillRows = Math.min(killBoard.size(), Math.max(1, PvpBattleConfig.KILL_BOARD_MAX_ROWS.get()));
            for (int i = 0; i < maxKillRows; i++) {
                if (i > 0 && usedH + rowH + bottomPad > maxLogicalH) break;
                PvpBattleMod.KillEntry ke = killBoard.get(i);
                String rankPrefix = switch (i) {
                    case 0 -> "§6#1 ";
                    case 1 -> "§f#2 ";
                    case 2 -> "§e#3 ";
                    default -> "§7#" + (i + 1) + " ";
                };
                String rightText = (i == 0 ? "§e" : "§f") + ke.kills() + "杀";
                String nameColor = !ke.alive() ? "§7" : (ke.isSelf() ? "§e" : teamColor(ke.teamIdx()));
                int maxNameW = w - pad * 2 - font.width(rankPrefix) - font.width(rightText) - 3;
                String leftText = rankPrefix + nameColor + truncateToWidth(font, ke.name(), maxNameW);
                int bg = ke.isSelf() ? 0x33E5B842 : 0;
                rows.add(new SidebarRow(ROW_PAIR, leftText, rightText, 0, bg, rowH));
                usedH += rowH;
            }
        }

        // 分区 2：剩余小队与存活成员（仅显示名字 + 职业）
        List<PvpBattleMod.TeamRoster> rosters = st.teamRosters() == null ? List.of() : st.teamRosters();
        if (usedH + divH + rowH + bottomPad <= maxLogicalH) {
            rows.add(new SidebarRow(ROW_DIVIDER, "", "", 0, 0, divH));
            rows.add(new SidebarRow(ROW_PAIR, "§b▸ 剩余小队", "§7" + rosters.size() + "队", 0, 0, rowH));
            usedH += divH + rowH;

            if (rosters.isEmpty()) {
                if (usedH + rowH + bottomPad <= maxLogicalH) {
                    rows.add(new SidebarRow(ROW_NOTE, "§7暂无存活", "", 4, 0, rowH));
                    usedH += rowH;
                }
            } else {
                // 计算完整显示所有小队所需的高度
                int fullRosterH = 0;
                int totalMembers = 0;
                for (PvpBattleMod.TeamRoster tr : rosters) {
                    int mSize = tr.members() == null ? 0 : tr.members().size();
                    if (mSize == 0) continue;
                    fullRosterH += rowH + mSize * rowH;
                    totalMembers += mSize;
                }

                boolean fitsAll = (usedH + fullRosterH + bottomPad <= maxLogicalH);
                int budget = fitsAll ? (maxLogicalH - usedH - bottomPad) : (maxLogicalH - usedH - bottomPad - rowH);
                int consumed = 0;
                int shownMembers = 0;

                outer:
                for (PvpBattleMod.TeamRoster tr : rosters) {
                    List<PvpBattleMod.MemberEntry> members = tr.members();
                    if (members == null || members.isEmpty()) continue;

                    // 防止底部只剩孤立队名却放不下任何成员
                    if (consumed + rowH * 2 > budget) {
                        break;
                    }
                    String tLeft = teamColor(tr.teamIdx()) + "● " + teamShortName(tr.teamIdx());
                    String tRight = "§7" + members.size() + "人";
                    rows.add(new SidebarRow(ROW_PAIR, tLeft, tRight, 0, 0, rowH));
                    consumed += rowH;

                    for (PvpBattleMod.MemberEntry me : members) {
                        if (consumed + rowH > budget) {
                            break outer;
                        }
                        String badge = formatClassBadge(me.classShort());
                        int indent = 5;
                        int maxNameW = w - (pad + indent) - pad - font.width(badge) - 3;
                        String nameColor = me.isSelf() ? "§e" : "§f";
                        String mLeft = nameColor + truncateToWidth(font, me.name(), maxNameW);
                        int bg = me.isSelf() ? 0x2CE5B842 : 0;
                        rows.add(new SidebarRow(ROW_PAIR, mLeft, badge, indent, bg, rowH));
                        consumed += rowH;
                        shownMembers++;
                    }
                }
                usedH += consumed;

                int hiddenMembers = totalMembers - shownMembers;
                if (hiddenMembers > 0 && usedH + rowH + bottomPad <= maxLogicalH) {
                    rows.add(new SidebarRow(ROW_NOTE, "§7…另有 " + hiddenMembers + " 名存活", "", 4, 0, rowH));
                    usedH += rowH;
                }
            }
        }

        int totalH = usedH + bottomPad;
        int accent = outsideStorm ? 0xFFFF3B6B : (st.mode() == BattleManager.MODE_SHRINKING ? 0xFFB86BFF : 0xFFE5B842);

        PoseStack ps = gg.pose();
        ps.pushPose();
        ps.translate(sxScreen, syScreen, 0.0F);
        ps.scale(scale, scale, 1.0F);

        // 背景与边框
        gg.fill(0, 0, w, totalH, 0xCC0E121B);
        gg.fill(0, 0, w, 2, accent);
        gg.fill(0, totalH - 1, w, totalH, 0x994B5563);
        gg.fill(0, 0, 1, totalH, 0x994B5563);
        gg.fill(w - 1, 0, w, totalH, 0x994B5563);

        // 标题栏
        gg.fill(1, 2, w - 1, headerH, 0xCC182032);
        gg.drawString(font, "§6✦ 大逃杀", pad, 5, 0xFFFFFFFF, true);

        // 逐行绘制内容
        int y = headerH + 2;
        for (SidebarRow row : rows) {
            if (row.bgColor() != 0) {
                gg.fill(2, y - 1, w - 2, y + row.height() - 1, row.bgColor());
            }
            if (row.type() == ROW_DIVIDER) {
                gg.fill(pad, y + 2, w - pad, y + 3, 0x664B5563);
            } else if (row.type() == ROW_NOTE) {
                gg.drawString(font, row.left(), pad + row.indent(), y, 0xFF9CA3AF, false);
            } else {
                gg.drawString(font, row.left(), pad + row.indent(), y, 0xFFD1D5DB, false);
                if (!row.right().isEmpty()) {
                    int rw = font.width(row.right());
                    gg.drawString(font, row.right(), w - pad - rw, y, 0xFFFFFFFF, false);
                }
            }
            y += row.height();
        }

        ps.popPose();
    }

    @Mod.EventBusSubscriber(modid = PvpBattleMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class WorldRenderer {
        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
            state = null;
            swapCanceled = false;
            swapRightSuppressed = false;
            FtbMapCacheSeeder.resetSession();
        }

        @SubscribeEvent
        public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
            if (event.isCanceled()) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (mc.screen != null || !isAimingSwapScroll(p)) return;
            event.setCanceled(true);
            double delta = event.getScrollDelta();
            if (delta == 0.0D) return;
            int step = delta > 0.0D ? -1 : 1;
            swapSelectedMode = (swapSelectedMode + step + SwapScroll.MODE_COUNT) % SwapScroll.MODE_COUNT;
            p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.45F, 1.2F + swapSelectedMode * 0.14F);
        }

        private static void cancelSwapAim(Minecraft mc, LocalPlayer p) {
            swapCanceled = true;
            swapRightSuppressed = true;
            if (mc.gameMode != null) {
                mc.gameMode.releaseUsingItem(p);
            }
            p.displayClientMessage(Component.literal("§7已取消交换卷轴施法"), true);
            p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.45F, 0.75F);
        }

        @SubscribeEvent
        public static void onMouseButton(InputEvent.MouseButton.Pre event) {
            if (event.isCanceled()) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (mc.screen != null || !isAimingSwapScroll(p)) return;
            if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT && event.getAction() == GLFW.GLFW_PRESS) {
                event.setCanceled(true);
                cancelSwapAim(mc, p);
            }
        }

        @SubscribeEvent
        public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
            if (event.isCanceled() || !event.isAttack()) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (mc.screen != null || !isAimingSwapScroll(p)) return;
            event.setCanceled(true);
            event.setSwingHand(false);
            cancelSwapAim(mc, p);
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) {
                swapCanceled = false;
                swapRightSuppressed = false;
                return;
            }
            if (swapRightSuppressed && !mc.options.keyUse.isDown()) {
                swapRightSuppressed = false;
            }
            FtbMapCacheSeeder.tickClientFallback(mc);
        }

        @SubscribeEvent
        public static void onRenderLevel(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
            PvpBattleMod.S2CSyncBattlePacket st = state;
            if (st == null || st.mode() == BattleManager.MODE_IDLE || st.mode() == BattleManager.MODE_VICTORY || st.mode() == BattleManager.MODE_FINAL_CLOSED) return;

            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p == null || p.level().dimension() != Level.OVERWORLD) return;

            Vec3 cam = event.getCamera().getPosition();
            PoseStack ps = event.getPoseStack();
            ps.pushPose();
            ps.translate(-cam.x, -cam.y, -cam.z);
            Matrix4f mat = ps.last().pose();

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            // 1. 当前毒圈光幕（仅在相机距边界 <= 220 格时渲染可见弧段，极低开销，缩圈期间客户端帧间平滑插值）
            double curX = interpCurX(st);
            double curZ = interpCurZ(st);
            double curR = interpCurR(st);
            if (curR > 1.0D && st.mode() != BattleManager.MODE_GRACE) {
                double distToCenter = Math.hypot(cam.x - curX, cam.z - curZ);
                double distToEdge = Math.abs(distToCenter - curR);
                if (distToEdge <= 220.0D) {
                    float r = st.mode() == BattleManager.MODE_SHRINKING ? 0.88f : 0.45f;
                    float g = st.mode() == BattleManager.MODE_SHRINKING ? 0.16f : 0.32f;
                    float b = st.mode() == BattleManager.MODE_SHRINKING ? 0.56f : 0.96f;
                    drawCylinderArc(mat, cam.x, cam.y, cam.z, curX, curZ, curR, r, g, b, 0.24f, 0.85f);
                }
            }

            // 2. 等待阶段：淡白色下一安全区预告边界竖线
            if (st.mode() == BattleManager.MODE_WAITING && st.nextR() > 1.0D) {
                double distToNext = Math.hypot(cam.x - st.nextX(), cam.z - st.nextZ());
                if (Math.abs(distToNext - st.nextR()) <= 200.0D) {
                    drawPreviewRing(mat, cam.x, cam.y, cam.z, st.nextX(), st.nextZ(), st.nextR());
                }
            }

            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            ps.popPose();
        }

        private static void drawCylinderArc(Matrix4f mat, double px, double py, double pz,
                                            double cx, double cz, double radius,
                                            float r, float g, float b, float wallAlpha, float edgeAlpha) {
            double baseAngle = Math.atan2(pz - cz, px - cx);
            // 动态计算可见弧度：大圈只画玩家周围弧段，小圈画整圆
            double halfSpan = radius <= 90.0D ? Math.PI : Math.min(Math.PI, 160.0D / radius);
            int segs = radius <= 90.0D ? 48 : 32;
            float yBot = (float) Math.max(-64.0D, py - 56.0D);
            float yTop = (float) Math.min(900.0D, py + 160.0D);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder bb = tess.getBuilder();
            bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            for (int i = 0; i < segs; i++) {
                double a0 = baseAngle - halfSpan + (2.0D * halfSpan * i / segs);
                double a1 = baseAngle - halfSpan + (2.0D * halfSpan * (i + 1) / segs);
                float x0 = (float) (cx + Math.cos(a0) * radius);
                float z0 = (float) (cz + Math.sin(a0) * radius);
                float x1 = (float) (cx + Math.cos(a1) * radius);
                float z1 = (float) (cz + Math.sin(a1) * radius);

                bb.vertex(mat, x0, yBot, z0).color(r, g, b, wallAlpha).endVertex();
                bb.vertex(mat, x1, yBot, z1).color(r, g, b, wallAlpha).endVertex();
                bb.vertex(mat, x1, yTop, z1).color(r, g, b, wallAlpha * 0.45f).endVertex();
                bb.vertex(mat, x0, yTop, z0).color(r, g, b, wallAlpha * 0.45f).endVertex();
            }
            BufferUploader.drawWithShader(bb.end());

            // 亮色能量竖筋（清晰展示边界位置）
            RenderSystem.lineWidth(2.0F);
            bb.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= segs; i += 2) {
                double a = baseAngle - halfSpan + (2.0D * halfSpan * i / segs);
                float x = (float) (cx + Math.cos(a) * radius);
                float z = (float) (cz + Math.sin(a) * radius);
                bb.vertex(mat, x, yBot, z).color(r, g, b, edgeAlpha).endVertex();
                bb.vertex(mat, x, yTop, z).color(r, g, b, edgeAlpha * 0.25f).endVertex();
            }
            BufferUploader.drawWithShader(bb.end());
            RenderSystem.lineWidth(1.0F);
        }

        private static void drawPreviewRing(Matrix4f mat, double px, double py, double pz,
                                            double cx, double cz, double radius) {
            double baseAngle = Math.atan2(pz - cz, px - cx);
            double halfSpan = radius <= 90.0D ? Math.PI : Math.min(Math.PI, 150.0D / radius);
            int segs = 28;
            float yBot = (float) Math.max(-64.0D, py - 32.0D);
            float yTop = (float) Math.min(860.0D, py + 110.0D);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder bb = tess.getBuilder();
            RenderSystem.lineWidth(1.5F);
            bb.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= segs; i += 2) {
                double a = baseAngle - halfSpan + (2.0D * halfSpan * i / segs);
                float x = (float) (cx + Math.cos(a) * radius);
                float z = (float) (cz + Math.sin(a) * radius);
                bb.vertex(mat, x, yBot, z).color(0.95f, 0.98f, 1.0f, 0.45f).endVertex();
                bb.vertex(mat, x, yTop, z).color(0.95f, 0.98f, 1.0f, 0.12f).endVertex();
            }
            BufferUploader.drawWithShader(bb.end());
            RenderSystem.lineWidth(1.0F);
        }
    }
}
