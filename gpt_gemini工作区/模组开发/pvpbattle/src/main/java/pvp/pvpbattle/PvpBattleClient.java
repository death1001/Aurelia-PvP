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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid = PvpBattleMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PvpBattleClient {
    private static PvpBattleMod.S2CSyncBattlePacket state = null;
    private static long lastSyncMs = 0L;

    private PvpBattleClient() {}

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
    }

    private static String fmtTime(int ticks) {
        int sec = Math.max(0, (ticks + 19) / 20);
        int m = sec / 60;
        int s = sec % 60;
        return String.format("%02d:%02d", m, s);
    }

    private static String relativeArrow(LocalPlayer p, double targetX, double targetZ) {
        double dx = targetX - p.getX();
        double dz = targetZ - p.getZ();
        if (dx * dx + dz * dz < 4.0D) return "◎";
        // MC yaw: 0=+Z(South), 90=-X(West), 180=-Z(North), 270=+X(East)
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double rel = (targetYaw - p.getYRot()) % 360.0D;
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

    private static final IGuiOverlay BR_HUD_OVERLAY = (ForgeGui gui, GuiGraphics gg, float partialTick, int screenWidth, int screenHeight) -> {
        PvpBattleMod.S2CSyncBattlePacket st = state;
        if (st == null || st.mode() == BattleManager.MODE_IDLE) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui) return;
        Font font = mc.font;

        double distToCur = Math.hypot(p.getX() - st.curX(), p.getZ() - st.curZ());
        boolean outsideStorm = st.mode() != BattleManager.MODE_GRACE && st.mode() != BattleManager.MODE_VICTORY
            && p.level().dimension() == Level.OVERWORLD
            && (st.mode() == BattleManager.MODE_FINAL_CLOSED || distToCur > st.curR());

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
                double needM = Math.max(1.0D, distToCur - st.curR());
                String dir = relativeArrow(p, st.curX(), st.curZ());
                topLine = String.format("§c⚠ 毒圈外！向 §e%s §c奔跑 §f%.0fm §c进圈 §7(§c-%.1f/s§7)", dir, needM, st.stormDps());
                topBorder = 0xFFFF3B6B;
            } else if (st.mode() == BattleManager.MODE_GRACE) {
                topLine = "§a安全发育期 §7| §f距第 1 圈预告 §e" + fmtTime(st.ticksRemaining()) + " §7| §a死亡可复活";
                topBorder = 0xFF4BE08A;
            } else {
                double distToNext = Math.hypot(p.getX() - st.nextX(), p.getZ() - st.nextZ());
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

        // 3. 右侧常驻大逃杀战况侧边栏（锚定右中偏上，完全避开右下角武器技能栏与快捷栏右侧职业技能栏）
        int w = 132;
        int sx = screenWidth - w - 6 + PvpBattleConfig.SIDEBAR_OFFSET_X.get();
        int sy = Math.max(28, screenHeight / 2 - 72 + PvpBattleConfig.SIDEBAR_OFFSET_Y.get());

        // 统计需要显示的小队行
        int teamRows = 0;
        if (st.t1Alive() > 0) teamRows++;
        if (st.t2Alive() > 0) teamRows++;
        if (st.t3Alive() > 0) teamRows++;
        if (st.t4Alive() > 0) teamRows++;

        int rowH = 11;
        int totalH = 20 + (6 + (teamRows > 0 ? teamRows + 1 : 0)) * rowH + 6;
        int accent = outsideStorm ? 0xFFFF3B6B : (st.mode() == BattleManager.MODE_SHRINKING ? 0xFFB86BFF : 0xFFE5B842);

        gg.fill(sx, sy, sx + w, sy + totalH, 0xCC0E121B);
        gg.fill(sx, sy, sx + w, sy + 2, accent);
        gg.fill(sx, sy + totalH - 1, sx + w, sy + totalH, 0x994B5563);
        gg.fill(sx, sy, sx + 1, sy + totalH, 0x994B5563);
        gg.fill(sx + w - 1, sy, sx + w, sy + totalH, 0x994B5563);

        // 标题栏
        gg.fill(sx + 1, sy + 2, sx + w - 1, sy + 18, 0xCC182032);
        gg.drawString(font, "§6✦ 奥瑞利亚大逃杀", sx + 6, sy + 6, 0xFFFFFFFF, true);

        int y = sy + 22;
        String stageText = switch (st.mode()) {
            case BattleManager.MODE_GRACE -> "§a发育缓冲期";
            case BattleManager.MODE_WAITING -> "§e第 " + st.phase() + "/" + st.maxPhases() + " 圈·预告";
            case BattleManager.MODE_SHRINKING -> "§c第 " + st.phase() + "/" + st.maxPhases() + " 圈·缩圈";
            case BattleManager.MODE_FINAL_CLOSED -> "§4终局闭合·绝杀";
            case BattleManager.MODE_VICTORY -> "§6胜利结算";
            default -> "空闲";
        };
        drawPair(gg, font, sx, y, w, "当前阶段", stageText); y += rowH;
        drawPair(gg, font, sx, y, w, "倒计时", st.mode() == BattleManager.MODE_FINAL_CLOSED ? "§c全域毒圈" : "§f" + fmtTime(st.ticksRemaining())); y += rowH;
        drawPair(gg, font, sx, y, w, "安全区半径", st.mode() == BattleManager.MODE_FINAL_CLOSED ? "§c0m (已闭合)" : String.format("§b%.0f§7→§f%.0fm", st.curR(), st.nextR())); y += rowH;
        drawPair(gg, font, sx, y, w, "复活状态", st.respawnAllowed() ? "§a允许复活" : "§c已禁复活"); y += rowH;
        drawPair(gg, font, sx, y, w, "场上存活", "§e" + st.aliveTotal() + " 人"); y += rowH;
        drawPair(gg, font, sx, y, w, "个人击杀", "§f" + st.myKills()); y += rowH;

        if (teamRows > 0) {
            gg.fill(sx + 6, y + 3, sx + w - 6, y + 4, 0x664B5563);
            y += rowH - 3;
            if (st.t1Alive() > 0) { drawPair(gg, font, sx, y, w, "§c赤焰小队", "§f" + st.t1Alive() + " 存活"); y += rowH; }
            if (st.t2Alive() > 0) { drawPair(gg, font, sx, y, w, "§b苍蓝小队", "§f" + st.t2Alive() + " 存活"); y += rowH; }
            if (st.t3Alive() > 0) { drawPair(gg, font, sx, y, w, "§2翠影小队", "§f" + st.t3Alive() + " 存活"); y += rowH; }
            if (st.t4Alive() > 0) { drawPair(gg, font, sx, y, w, "§d星辉小队", "§f" + st.t4Alive() + " 存活"); }
        }
    };

    private static void drawPair(GuiGraphics gg, Font font, int sx, int y, int w, String left, String right) {
        gg.drawString(font, left, sx + 6, y, 0xFFD1D5DB, false);
        int rw = font.width(right);
        gg.drawString(font, right, sx + w - 6 - rw, y, 0xFFFFFFFF, false);
    }

    @Mod.EventBusSubscriber(modid = PvpBattleMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class WorldRenderer {
        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
            state = null;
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

            // 1. 当前毒圈光幕（仅在玩家距边界 <= 220 格时渲染可见弧段，极低开销）
            if (st.curR() > 1.0D && st.mode() != BattleManager.MODE_GRACE) {
                double distToCenter = Math.hypot(p.getX() - st.curX(), p.getZ() - st.curZ());
                double distToEdge = Math.abs(distToCenter - st.curR());
                if (distToEdge <= 220.0D) {
                    float r = st.mode() == BattleManager.MODE_SHRINKING ? 0.88f : 0.45f;
                    float g = st.mode() == BattleManager.MODE_SHRINKING ? 0.16f : 0.32f;
                    float b = st.mode() == BattleManager.MODE_SHRINKING ? 0.56f : 0.96f;
                    drawCylinderArc(mat, p.getX(), p.getY(), p.getZ(), st.curX(), st.curZ(), st.curR(), r, g, b, 0.24f, 0.85f);
                }
            }

            // 2. 等待阶段：淡白色下一安全区预告边界竖线
            if (st.mode() == BattleManager.MODE_WAITING && st.nextR() > 1.0D) {
                double distToNext = Math.hypot(p.getX() - st.nextX(), p.getZ() - st.nextZ());
                if (Math.abs(distToNext - st.nextR()) <= 200.0D) {
                    drawPreviewRing(mat, p.getX(), p.getY(), p.getZ(), st.nextX(), st.nextZ(), st.nextR());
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
