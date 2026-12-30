package pvp.pvpbattle;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.gui.RegionMapPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * FTB Chunks M 键大地图战术叠加层渲染器：
 * - 实时毒圈外半透明暗紫红遮罩 + 双层柔和发光毒圈边界（缩圈期帧间平滑插值）
 * - 下一安全区白色虚线预告圈 + 半径标签
 * - 玩家到下一安全区最近边缘的青白虚线指引线与距离标牌
 * - 奥瑞利亚十二转角城墙轮廓、白昼圣殿（集结大厅）、六大标志战区与五座城门标注（带防重叠排版）
 * - 右上角紧凑战术图例与实时缩圈状态卡（避开左侧 FTB 按钮栏与底部坐标栏）
 */
public final class FtbMapOverlayRenderer {
    // 奥瑞利亚 12 处城墙屏障内侧转角（顺时针闭环，对应 Aurelia-PvP边界与坐标.md）
    private static final double[][] WALL_CORNERS = {
        {13666.0D, -3358.0D},
        {15310.0D, -3358.0D},
        {15310.0D, -2370.0D},
        {15062.0D, -2370.0D},
        {15062.0D, -1698.0D},
        {14734.0D, -1698.0D},
        {14734.0D, -1346.0D},
        {13298.0D, -1346.0D},
        {13298.0D, -2814.0D},
        {13578.0D, -2814.0D},
        {13578.0D, -3190.0D},
        {13666.0D, -3190.0D}
    };

    private record MapPoi(String shortName, String fullName, double x, double z, int accentColor, int kind, double arenaRadius) {}
    // kind: 0 = 白昼圣殿(大厅), 1 = 6大标志战区, 2 = 5座城门, 3 = BOSS刷新点
    private static final List<MapPoi> POIS = List.of(
        new MapPoi("地下·玛尔迦", "地下 Y−7·灰烬大公玛尔迦", 13824.5D, -2847.5D, 0xFFFFA75C, 3, 59D),
        new MapPoi("灰庭南门", "灰庭南门 Y71", 13824.5D, -2749.5D, 0xFFFFB075, 4, 0D),
        new MapPoi("灰庭西门", "灰庭西门 Y71", 13734.5D, -2847.5D, 0xFFFFB075, 4, 0D),
        new MapPoi("灰庭东门", "灰庭东门 Y128", 13914.5D, -2847.5D, 0xFFFFB075, 4, 0D),
        new MapPoi("BOSS·白夜骑士", "BOSS·白夜·圣骸骑士", 14861.5D, -3147.5D, 0xFFFF4D6D, 3, 34.0D),
        new MapPoi("BOSS·祖蓝泰坦", "BOSS·祖蓝泰坦·断线守卫", 14334.5D, -1515.5D, 0xFFFF5252, 3, 38.5D),
        new MapPoi("白昼圣殿", "白昼圣殿·新手教程入口", ArenaBounds.HALL_SPAWN_X, ArenaBounds.HALL_SPAWN_Z, 0xFFFACC15, 0, 0.0D),
        new MapPoi("帝国宫殿", "帝国宫殿·星辉圣堂", 14277.0D, -2831.0D, 0xFF38BDF8, 1, 0.0D),
        new MapPoi("云上树城", "东侧·云上树城", 14830.0D, -2844.0D, 0xFF4ADE80, 1, 0.0D),
        new MapPoi("黑石要塞", "上空·黑石浮空要塞", 13823.0D, -2843.0D, 0xFFC084FC, 1, 0.0D),
        new MapPoi("商贸小镇", "南侧·冒险者商贸小镇", 14238.0D, -1767.0D, 0xFFFB923C, 1, 0.0D),
        new MapPoi("山城花园", "山城街区·空中花园", 14180.0D, -2450.0D, 0xFF2DD4BF, 1, 0.0D),
        new MapPoi("跑马场", "圣都·椭圆形跑马场", 14650.0D, -2612.0D, 0xFFF472B6, 1, 0.0D),
        new MapPoi("北门", "北门", 14208.5D, -3343.5D, 0xFFE5C158, 2, 0.0D),
        new MapPoi("东门", "东门", 15296.5D, -2879.5D, 0xFFE5C158, 2, 0.0D),
        new MapPoi("南门", "南门", 14208.5D, -1359.5D, 0xFFE5C158, 2, 0.0D),
        new MapPoi("西门", "西门", 13312.5D, -2303.5D, 0xFFE5C158, 2, 0.0D),
        new MapPoi("水门", "水门", 14944.5D, -1711.5D, 0xFF60A5FA, 2, 0.0D)
    );

    private static final List<MapPoi> TRAINING = List.of(
        new MapPoi("白石学院", "白石学院·南门入口", 408.5D, 73.5D, 0xFFF5CD79, 0, 0D),
        new MapPoi("演武场", "演武场·南门广场", 0.5D, 44.5D, 0xFF89DED9, 0, 0D),
        new MapPoi("近战庭院", "近战庭院", 132.5D, 61.5D, 0xFF92DED7, 1, 0D),
        new MapPoi("百格靶道", "百格靶道", 141.5D, 28.5D, 0xFF92DED7, 1, 0D),
        new MapPoi("天衡试验场", "天衡试验场", 0.5D, -166.5D, 0xFF92DED7, 1, 0D),
        new MapPoi("断桥遗迹", "断桥遗迹", -151.5D, 0.5D, 0xFF92DED7, 1, 0D),
        new MapPoi("御风航道", "御风航道", -167.5D, -151.5D, 0xFF92DED7, 1, 0D),
        new MapPoi("星辉棋园", "星辉棋园", -111.5D, 120.5D, 0xFF92DED7, 1, 0D),
        new MapPoi("赤旗斗场", "赤旗斗场", 112.5D, 120.5D, 0xFF92DED7, 1, 0D),
        new MapPoi("空中主殿", "空中主殿", 0.5D, -67.5D, 0xFF92DED7, 1, 0D),
        new MapPoi("步法庭", "步法庭", 333.5D, 41.5D, 0xFFD0CEFF, 4, 0D),
        new MapPoi("格斗堂", "格斗堂", 333.5D, 1.5D, 0xFFD0CEFF, 4, 0D),
        new MapPoi("兵器廊", "兵器廊", 333.5D, -38.5D, 0xFFD0CEFF, 4, 0D),
        new MapPoi("四职议厅", "四职议厅", 484.5D, -38.5D, 0xFFD0CEFF, 4, 0D),
        new MapPoi("补给工坊", "补给工坊", 484.5D, 1.5D, 0xFFD0CEFF, 4, 0D),
        new MapPoi("战前集结厅", "战前集结厅", 484.5D, 41.5D, 0xFFD0CEFF, 4, 0D),
        new MapPoi("北门", "北门", 408.5D, -70.5D, 0xFFD0CEFF, 4, 0D)
    );
    static boolean training(LargeMapScreen m){return m.currentDimension()!=null && "aurelia:training_ground".equals(m.currentDimension().location().toString());}
    private FtbMapOverlayRenderer() {}

    public static void render(GuiGraphics gg, LargeMapScreen largeMap, RegionMapPanel panel,
                              int regionMinX, int regionMinZ, int x, int y, int w, int h) {
        if (gg == null || largeMap == null || panel == null || w <= 0 || h <= 0) return;
        boolean training = training(largeMap);
        if (!training && !Level.OVERWORLD.equals(largeMap.currentDimension())) return;

        boolean showStorm = !training && isStormOverlayEnabled();
        boolean showLandmarks = isLandmarkOverlayEnabled();
        if (!showStorm && !showLandmarks && (training || !AirDropClient.visible())) return;

        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int tileSize = largeMap.getRegionTileSize();
        if (tileSize <= 0) return;

        double pixelsPerBlock = tileSize / 512.0D;
        double scrollOffX = panel.getScrollX() - panel.getX();
        double scrollOffY = panel.getScrollY() - panel.getY();

        PvpBattleMod.S2CSyncBattlePacket st = PvpBattleClient.currentBattleState();
        boolean battleActive = !training && st != null && st.mode() != BattleManager.MODE_IDLE;

        // 预先计算右上角图例卡边界，避免地标标签与图例卡重叠
        int legendW = battleActive ? 136 : 124;
        int legendH = battleActive ? 88 : 58;
        int legendX = x + w - legendW - 8;
        int legendY = y + 8;

        List<int[]> occupiedRects = new ArrayList<>();
        // 保护左侧 FTB 按钮栏、底部坐标栏与右上角图例卡
        occupiedRects.add(new int[] { x, y, x + 28, y + h });
        occupiedRects.add(new int[] { x, y + h - 22, x + w, y + h });
        occupiedRects.add(new int[] { legendX - 4, legendY - 4, legendX + legendW + 4, legendY + legendH + 4 });

        gg.flush();
        gg.enableScissor(x, y, x + w, y + h);
        try {
            Matrix4f mat = gg.pose().last().pose();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            // 1. 毒圈外半透明暗紫红遮罩
            double curX = 0.0D, curZ = 0.0D, curR = 0.0D;
            double curSx = 0.0D, curSy = 0.0D, curSr = 0.0D;
            if (showStorm && battleActive) {
                curX = PvpBattleClient.currentInterpX(st);
                curZ = PvpBattleClient.currentInterpZ(st);
                curR = PvpBattleClient.currentInterpR(st);
                curSx = worldToScreenX(curX, regionMinX, tileSize, scrollOffX);
                curSy = worldToScreenY(curZ, regionMinZ, tileSize, scrollOffY);
                curSr = curR * pixelsPerBlock;

                if (st.mode() == BattleManager.MODE_FINAL_CLOSED) {
                    float pulse = 0.85f + 0.15f * (float) Math.sin((System.currentTimeMillis() % 1200L) / 1200.0D * Math.PI * 2.0D);
                    drawRectQuad(mat, x, y, x + w, y + h, 0.56f, 0.07f, 0.18f, 0.34f * pulse);
                } else if (st.mode() != BattleManager.MODE_GRACE && st.mode() != BattleManager.MODE_VICTORY && curR > 0.5D) {
                    double maxCornerX = Math.max(Math.abs(curSx - x), Math.abs(curSx - (x + w)));
                    double maxCornerY = Math.max(Math.abs(curSy - y), Math.abs(curSy - (y + h)));
                    double outerR = Math.hypot(maxCornerX, maxCornerY) + 64.0D;
                    if (outerR > curSr + 0.5D) {
                        boolean shrinking = st.mode() == BattleManager.MODE_SHRINKING;
                        float tr = shrinking ? 0.56f : 0.30f;
                        float tg = shrinking ? 0.08f : 0.13f;
                        float tb = shrinking ? 0.28f : 0.50f;
                        float ta = shrinking ? 0.30f : 0.24f;
                        int segs = computeCircleSegments(curSr);
                        drawAnnulus(mat, curSx, curSy, curSr, outerR, segs, tr, tg, tb, ta);
                    }
                }
            }

            // 2. 奥瑞利亚 12 转角城墙轮廓
            if (showLandmarks && !training) {
                double[] wx = new double[WALL_CORNERS.length];
                double[] wy = new double[WALL_CORNERS.length];
                for (int i = 0; i < WALL_CORNERS.length; i++) {
                    wx[i] = worldToScreenX(WALL_CORNERS[i][0], regionMinX, tileSize, scrollOffX);
                    wy[i] = worldToScreenY(WALL_CORNERS[i][1], regionMinZ, tileSize, scrollOffY);
                }
                // 暗底描边 + 暖金实线
                drawPolygonOutline(mat, wx, wy, 3.0D, 0.05f, 0.07f, 0.12f, 0.62f);
                drawPolygonOutline(mat, wx, wy, 1.5D, 0.96f, 0.80f, 0.30f, 0.90f);
            }

            // 3. 当前毒圈双层光环
            if (showStorm && battleActive && st.mode() != BattleManager.MODE_GRACE
                    && st.mode() != BattleManager.MODE_VICTORY && st.mode() != BattleManager.MODE_FINAL_CLOSED
                    && curR > 0.5D && curSr >= 1.0D) {
                boolean shrinking = st.mode() == BattleManager.MODE_SHRINKING;
                float pulse = shrinking ? (0.86f + 0.14f * (float) Math.sin((System.currentTimeMillis() % 1100L) / 1100.0D * Math.PI * 2.0D)) : 1.0f;
                float rr = shrinking ? 1.00f : 0.55f;
                float rg = shrinking ? 0.23f : 0.42f;
                float rb = shrinking ? 0.56f : 1.00f;
                int segs = computeCircleSegments(curSr);
                // 外层柔和辉光
                drawAnnulus(mat, curSx, curSy, Math.max(0.0D, curSr - 3.0D), curSr + 3.0D, segs, rr, rg, rb, 0.28f * pulse);
                // 核心高亮实线
                drawAnnulus(mat, curSx, curSy, Math.max(0.0D, curSr - 1.15D), curSr + 1.15D, segs, rr, rg, rb, 0.96f);
            }

            // 4. 下一安全区虚线圆 + 玩家进圈指引虚线
            boolean hasNextCircle = showStorm && battleActive
                && (st.mode() == BattleManager.MODE_WAITING || st.mode() == BattleManager.MODE_SHRINKING)
                && st.nextR() > 0.5D;
            double nextSx = 0.0D, nextSy = 0.0D, nextSr = 0.0D;
            boolean hasGuideLine = false;
            double guideMidX = 0.0D, guideMidY = 0.0D, guideDistM = 0.0D;

            if (hasNextCircle) {
                nextSx = worldToScreenX(st.nextX(), regionMinX, tileSize, scrollOffX);
                nextSy = worldToScreenY(st.nextZ(), regionMinZ, tileSize, scrollOffY);
                nextSr = st.nextR() * pixelsPerBlock;
                if (nextSr >= 1.5D) {
                    drawDashedRing(mat, nextSx, nextSy, nextSr, 8.0D, 5.0D, 3.2D, 0.04f, 0.07f, 0.12f, 0.65f);
                    drawDashedRing(mat, nextSx, nextSy, nextSr, 8.0D, 5.0D, 1.65D, 0.92f, 0.98f, 1.00f, 0.96f);
                }

                // 玩家 -> 下一安全区最近边缘指引虚线
                LocalPlayer p = mc.player;
                if (p != null && p.level().dimension() == Level.OVERWORLD) {
                    double refX = p.getX();
                    double refZ = p.getZ();
                    if (SpectateClient.isAttachedActive() && mc.gameRenderer != null) {
                        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
                        refX = cam.x;
                        refZ = cam.z;
                    }
                    double dx = refX - st.nextX();
                    double dz = refZ - st.nextZ();
                    double distToCenter = Math.hypot(dx, dz);
                    if (distToCenter > st.nextR() + 3.0D) {
                        double edgeWorldX = st.nextX() + dx * (st.nextR() / distToCenter);
                        double edgeWorldZ = st.nextZ() + dz * (st.nextR() / distToCenter);
                        double pSx = worldToScreenX(refX, regionMinX, tileSize, scrollOffX);
                        double pSy = worldToScreenY(refZ, regionMinZ, tileSize, scrollOffY);
                        double eSx = worldToScreenX(edgeWorldX, regionMinX, tileSize, scrollOffX);
                        double eSy = worldToScreenY(edgeWorldZ, regionMinZ, tileSize, scrollOffY);
                        double screenLen = Math.hypot(eSx - pSx, eSy - pSy);
                        if (screenLen >= 6.0D) {
                            drawDashedLine(mat, pSx, pSy, eSx, eSy, 6.0D, 5.0D, 2.8D, 0.04f, 0.08f, 0.14f, 0.60f);
                            drawDashedLine(mat, pSx, pSy, eSx, eSy, 6.0D, 5.0D, 1.4D, 0.42f, 0.94f, 1.00f, 0.92f);
                            if (screenLen >= 42.0D) {
                                hasGuideLine = true;
                                guideMidX = (pSx + eSx) * 0.5D;
                                guideMidY = (pSy + eSy) * 0.5D;
                                guideDistM = Math.max(1.0D, distToCenter - st.nextR());
                            }
                        }
                    }
                }
            }

            // 5. 地标与 BOSS 刷新点几何标记（BOSS 附带竞技场范围预警环 + 脉冲光环）
            if (showLandmarks) {
                float bossPulse = 0.72f + 0.28f * (float) Math.sin((System.currentTimeMillis() % 1400L) / 1400.0D * Math.PI * 2.0D);
                for (MapPoi poi : (training ? TRAINING : POIS)) {
                    if (poi.kind == 4 && pixelsPerBlock < (training ? 0.47D : 0.24D)) continue;
                    if (poi.kind == 2 && pixelsPerBlock < 0.14D) continue;
                    double px = worldToScreenX(poi.x, regionMinX, tileSize, scrollOffX);
                    double py = worldToScreenY(poi.z, regionMinZ, tileSize, scrollOffY);
                    double arenaSr = poi.arenaRadius * pixelsPerBlock;
                    double cullPad = Math.max(28.0D, arenaSr + 12.0D);
                    if (px < x - cullPad || px > x + w + cullPad || py < y - cullPad || py > y + h + cullPad) continue;

                    float cr = ((poi.accentColor >> 16) & 0xFF) / 255.0f;
                    float cg = ((poi.accentColor >> 8) & 0xFF) / 255.0f;
                    float cb = (poi.accentColor & 0xFF) / 255.0f;

                    if (poi.kind == 3) {
                        // BOSS 竞技场范围环（放大后清晰呈现真实场地范围）
                        if (arenaSr >= 6.0D) {
                            drawAnnulus(mat, px, py, 0.0D, arenaSr, 48, cr, cg * 0.6f, cb * 0.6f, 0.14f);
                            drawDashedRing(mat, px, py, arenaSr, 5.0D, 4.0D, 2.4D, 0.06f, 0.03f, 0.05f, 0.60f);
                            drawDashedRing(mat, px, py, arenaSr, 5.0D, 4.0D, 1.3D, cr, cg, cb, 0.88f);
                        }
                        // BOSS 专属赤红脉冲外环 + 双层大菱形 + 金心
                        drawAnnulus(mat, px, py, 5.2D, 7.8D, 24, cr, cg, cb, 0.42f * bossPulse);
                        drawDiamond(mat, px, py, 5.8D, 0.06f, 0.02f, 0.04f, 0.94f);
                        drawDiamond(mat, px, py, 4.4D, cr, cg, cb, 0.98f);
                        drawDiamond(mat, px, py, 1.7D, 1.00f, 0.92f, 0.55f, 1.00f);
                    } else {
                        double r = poi.kind == 0 ? 4.2D : (poi.kind == 1 ? 3.5D : 2.6D);
                        drawDiamond(mat, px, py, r + 1.3D, 0.05f, 0.07f, 0.12f, 0.90f);
                        drawDiamond(mat, px, py, r, cr, cg, cb, 0.98f);
                    }
                }
            }

            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

            // 6. 文本标签层（优先安全区 & 指引距离，其次白昼圣殿，再其次六大标志战区与五座城门；自动防重叠）
            if (hasNextCircle && nextSr >= 16.0D) {
                String safeLabel = String.format("下圈安全区 R=%.0fm", st.nextR());
                int labelX = (int) Math.round(nextSx);
                int labelY = (int) Math.round(nextSy - nextSr) - 13;
                if (labelY < y + 8) {
                    labelY = (int) Math.round(nextSy) - 6;
                }
                drawPillLabelIfFree(gg, font, safeLabel, labelX, labelY, 0xFF56CCF2, 0xFFFFFFFF, x, y, w, h, occupiedRects);
            }

            if (hasGuideLine) {
                String distLabel = String.format("进圈 %.0fm", guideDistM);
                drawPillLabelIfFree(gg, font, distLabel, (int) Math.round(guideMidX), (int) Math.round(guideMidY) - 6,
                    0xFF22D3EE, 0xFFE0F9FF, x, y, w, h, occupiedRects);
            }

            if (showLandmarks && pixelsPerBlock >= 0.075D) {
                boolean useFullNames = pixelsPerBlock >= 0.24D;
                for (MapPoi poi : (training ? TRAINING : POIS)) {
                    if (poi.kind == 4 && pixelsPerBlock < (training ? 0.47D : 0.24D)) continue;
                    if (poi.kind == 2 && pixelsPerBlock < 0.16D) continue;
                    double px = worldToScreenX(poi.x, regionMinX, tileSize, scrollOffX);
                    double py = worldToScreenY(poi.z, regionMinZ, tileSize, scrollOffY);
                    if (px < x - 48 || px > x + w + 48 || py < y - 24 || py > y + h + 24) continue;

                    String prefix = poi.kind == 0 ? "✦ " : (poi.kind == 3 ? "☠ " : "");
                    String text = prefix + (useFullNames ? poi.fullName : poi.shortName);
                    int textColor = switch (poi.kind) {
                        case 0 -> 0xFFFDE047;
                        case 3 -> 0xFFFFD6DC;
                        case 1 -> 0xFFF8FAFC;
                        default -> 0xFFE5E7EB;
                    };
                    int bgColor = poi.kind == 3 ? 0xD6210B12 : 0xC40D111A;
                    int offsetY = poi.shortName.equals("黑石要塞") ? -17 : (!training && poi.kind==4 && !poi.shortName.equals("灰庭南门")) ? 25 : poi.kind == 2 ? -15 : (poi.kind == 3 ? 8 : 6);
                    drawPillLabelIfFree(gg, font, text, (int) Math.round(px), (int) Math.round(py) + offsetY,
                        poi.accentColor, textColor, bgColor, x, y, w, h, occupiedRects);
                }
            }

            if(!training && AirDropClient.visible()){
                var p=AirDropClient.marker.pos();
                int sx=(int)Math.round(worldToScreenX(p.getX()+.5,regionMinX,tileSize,scrollOffX));
                int sy=(int)Math.round(worldToScreenY(p.getZ()+.5,regionMinZ,tileSize,scrollOffY));
                if(sx>=x && sy>=y && sx<x+w && sy<y+h) AirDropClient.drawMap(gg,font,sx,sy);
            }
            // 7. 右上角紧凑战术图例与毒圈状态卡
            drawLegendCard(gg, font, st, battleActive, showStorm, showLandmarks, training, legendX, legendY, legendW);
        } finally {
            gg.disableScissor();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void drawLegendCard(GuiGraphics gg, Font font, PvpBattleMod.S2CSyncBattlePacket st,
                                       boolean battleActive, boolean showStorm, boolean showLandmarks, boolean training,
                                       int lx, int ly, int lw) {
        List<String> lines = new ArrayList<>();
        int accent = 0xFFE5B842;
        String header;

        if (training) {
            header="§e✦ 白石训练营";accent=0xFF9CDADB;
            lines.add("§b◆ §7演武场   §e✦ §7白石学院");
            lines.add("§7学院：南门进入，北门离院");
            lines.add("§7放大查看六馆与训练点");
        } else if (battleActive && showStorm) {
            header = "§6✦ 战场实时毒圈";
            String stage = switch (st.mode()) {
                case BattleManager.MODE_GRACE -> "§a发育缓冲期";
                case BattleManager.MODE_WAITING -> "§e第 " + st.phase() + "/" + st.maxPhases() + " 圈 · 待缩圈";
                case BattleManager.MODE_SHRINKING -> "§c第 " + st.phase() + "/" + st.maxPhases() + " 圈 · 缩圈中";
                case BattleManager.MODE_FINAL_CLOSED -> "§c☠ 终局闭合 · 全域毒圈";
                case BattleManager.MODE_VICTORY -> "§6胜利结算";
                default -> "空闲";
            };
            if (st.mode() == BattleManager.MODE_SHRINKING) accent = 0xFFFF3B8D;
            else if (st.mode() == BattleManager.MODE_WAITING) accent = 0xFF8B6BFF;
            else if (st.mode() == BattleManager.MODE_FINAL_CLOSED) accent = 0xFFDC2626;
            else if (st.mode() == BattleManager.MODE_GRACE) accent = 0xFF4BE08A;

            lines.add(stage);
            if (st.mode() == BattleManager.MODE_FINAL_CLOSED) {
                lines.add(String.format("§c毒伤 -%.1f/s §7| §e%d人存活", st.stormDps(), st.aliveTotal()));
            } else {
                lines.add("§7倒计时 §f" + PvpBattleClient.formatCountdown(st.ticksRemaining())
                    + String.format(" §7| §c-%.1f/s", st.stormDps()));
            }
            if (st.mode() == BattleManager.MODE_WAITING || st.mode() == BattleManager.MODE_SHRINKING) {
                double curR = PvpBattleClient.currentInterpR(st);
                lines.add(String.format("§7半径 §b%.0fm §7→ §f%.0fm", curR, st.nextR()));
            }
            lines.add("§d━ §7毒圈  §f┅ §7下圈安全区");
            if (showLandmarks) {
                lines.add("§e━ §7城墙 §b◆ §7战区 §c☠ §7BOSS");
            }
        } else {
            header = "§6✦ 奥瑞利亚战场";
            lines.add("§e━ §7城墙活动边界");
            lines.add("§e✦ §7白昼圣殿  §b◆ §7六大战区");
            lines.add("§c☠ §7白夜、祖蓝、玛尔迦");
        }

        int pad = 5;
        int headerH = 15;
        int rowH = 11;
        int totalH = headerH + 3 + lines.size() * rowH + 3;

        gg.fill(lx, ly, lx + lw, ly + totalH, 0xD20E121B);
        gg.fill(lx, ly, lx + lw, ly + 2, accent);
        gg.fill(lx, ly + totalH - 1, lx + lw, ly + totalH, 0x994B5563);
        gg.fill(lx, ly, lx + 1, ly + totalH, 0x994B5563);
        gg.fill(lx + lw - 1, ly, lx + lw, ly + totalH, 0x994B5563);

        gg.fill(lx + 1, ly + 2, lx + lw - 1, ly + headerH, 0xCC182032);
        gg.drawString(font, header, lx + pad, ly + 4, 0xFFFFFFFF, true);

        int ry = ly + headerH + 3;
        for (String line : lines) {
            gg.drawString(font, line, lx + pad, ry, 0xFFFFFFFF, false);
            ry += rowH;
        }
    }

    private static void drawPillLabelIfFree(GuiGraphics gg, Font font, String text, int centerX, int topY,
                                            int accentColor, int textColor, int clipX, int clipY, int clipW, int clipH,
                                            List<int[]> occupiedRects) {
        drawPillLabelIfFree(gg, font, text, centerX, topY, accentColor, textColor, 0xC40D111A, clipX, clipY, clipW, clipH, occupiedRects);
    }

    private static void drawPillLabelIfFree(GuiGraphics gg, Font font, String text, int centerX, int topY,
                                            int accentColor, int textColor, int bgColor,
                                            int clipX, int clipY, int clipW, int clipH,
                                            List<int[]> occupiedRects) {
        int tw = font.width(text);
        int pw = tw + 8;
        int ph = 11;
        int rx0 = centerX - pw / 2;
        int ry0 = topY;
        int rx1 = rx0 + pw;
        int ry1 = ry0 + ph;

        if (rx1 < clipX + 2 || rx0 > clipX + clipW - 2 || ry1 < clipY + 2 || ry0 > clipY + clipH - 2) {
            return;
        }
        for (int[] r : occupiedRects) {
            if (rx0 < r[2] + 2 && rx1 > r[0] - 2 && ry0 < r[3] + 2 && ry1 > r[1] - 2) {
                return;
            }
        }
        occupiedRects.add(new int[] { rx0, ry0, rx1, ry1 });

        gg.fill(rx0, ry0, rx1, ry1, bgColor);
        gg.fill(rx0, ry0, rx0 + 2, ry1, accentColor);
        gg.drawString(font, text, rx0 + 5, ry0 + 2, textColor, true);
    }

    private static double worldToScreenX(double wx, int regionMinX, int tileSize, double scrollOffX) {
        return (wx / 512.0D - regionMinX) * tileSize - scrollOffX;
    }

    private static double worldToScreenY(double wz, int regionMinZ, int tileSize, double scrollOffY) {
        return (wz / 512.0D - regionMinZ) * tileSize - scrollOffY;
    }

    private static int computeCircleSegments(double screenRadius) {
        return Mth.clamp((int) Math.ceil(screenRadius * 0.35D), 72, 360);
    }

    private static void drawRectQuad(Matrix4f mat, float x0, float y0, float x1, float y1,
                                     float r, float g, float b, float a) {
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        bb.vertex(mat, x0, y1, 0.0F).color(r, g, b, a).endVertex();
        bb.vertex(mat, x1, y1, 0.0F).color(r, g, b, a).endVertex();
        bb.vertex(mat, x1, y0, 0.0F).color(r, g, b, a).endVertex();
        bb.vertex(mat, x0, y0, 0.0F).color(r, g, b, a).endVertex();
        BufferUploader.drawWithShader(bb.end());
    }

    private static void drawAnnulus(Matrix4f mat, double cx, double cy, double innerR, double outerR, int segs,
                                    float r, float g, float b, float a) {
        if (outerR <= innerR || segs < 8) return;
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        double step = (Math.PI * 2.0D) / segs;
        for (int i = 0; i < segs; i++) {
            double a0 = i * step;
            double a1 = (i + 1) * step;
            double c0 = Math.cos(a0), s0 = Math.sin(a0);
            double c1 = Math.cos(a1), s1 = Math.sin(a1);

            float ix0 = (float) (cx + c0 * innerR);
            float iy0 = (float) (cy + s0 * innerR);
            float ox0 = (float) (cx + c0 * outerR);
            float oy0 = (float) (cy + s0 * outerR);
            float ox1 = (float) (cx + c1 * outerR);
            float oy1 = (float) (cy + s1 * outerR);
            float ix1 = (float) (cx + c1 * innerR);
            float iy1 = (float) (cy + s1 * innerR);

            bb.vertex(mat, ix0, iy0, 0.0F).color(r, g, b, a).endVertex();
            bb.vertex(mat, ox0, oy0, 0.0F).color(r, g, b, a).endVertex();
            bb.vertex(mat, ox1, oy1, 0.0F).color(r, g, b, a).endVertex();
            bb.vertex(mat, ix1, iy1, 0.0F).color(r, g, b, a).endVertex();
        }
        BufferUploader.drawWithShader(bb.end());
    }

    private static void drawDashedRing(Matrix4f mat, double cx, double cy, double radius,
                                       double dashPx, double gapPx, double thickness,
                                       float r, float g, float b, float a) {
        double circumference = Math.PI * 2.0D * radius;
        if (circumference < 8.0D) return;
        double period = Math.max(4.0D, dashPx + gapPx);
        int dashes = Mth.clamp((int) Math.round(circumference / period), 12, 360);
        double fullAngle = (Math.PI * 2.0D) / dashes;
        double dashAngle = fullAngle * (dashPx / period);
        double halfT = thickness * 0.5D;
        double innerR = Math.max(0.0D, radius - halfT);
        double outerR = radius + halfT;

        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < dashes; i++) {
            double start = i * fullAngle;
            double end = start + dashAngle;
            int subSegs = Math.max(1, (int) Math.ceil((radius * dashAngle) / 10.0D));
            for (int s = 0; s < subSegs; s++) {
                double a0 = start + (end - start) * (s / (double) subSegs);
                double a1 = start + (end - start) * ((s + 1) / (double) subSegs);
                double c0 = Math.cos(a0), sn0 = Math.sin(a0);
                double c1 = Math.cos(a1), sn1 = Math.sin(a1);
                bb.vertex(mat, (float) (cx + c0 * innerR), (float) (cy + sn0 * innerR), 0.0F).color(r, g, b, a).endVertex();
                bb.vertex(mat, (float) (cx + c0 * outerR), (float) (cy + sn0 * outerR), 0.0F).color(r, g, b, a).endVertex();
                bb.vertex(mat, (float) (cx + c1 * outerR), (float) (cy + sn1 * outerR), 0.0F).color(r, g, b, a).endVertex();
                bb.vertex(mat, (float) (cx + c1 * innerR), (float) (cy + sn1 * innerR), 0.0F).color(r, g, b, a).endVertex();
            }
        }
        BufferUploader.drawWithShader(bb.end());
    }

    private static void drawPolygonOutline(Matrix4f mat, double[] xs, double[] ys, double thickness,
                                           float r, float g, float b, float a) {
        int n = xs.length;
        if (n < 2) return;
        double halfT = thickness * 0.5D;
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            emitSegmentQuad(bb, mat, xs[i], ys[i], xs[j], ys[j], halfT, r, g, b, a);
        }
        BufferUploader.drawWithShader(bb.end());
    }

    private static void drawDashedLine(Matrix4f mat, double x0, double y0, double x1, double y1,
                                       double dashPx, double gapPx, double thickness,
                                       float r, float g, float b, float a) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double len = Math.hypot(dx, dy);
        if (len < 1.0D) return;
        double ux = dx / len;
        double uy = dy / len;
        double period = Math.max(4.0D, dashPx + gapPx);
        double halfT = thickness * 0.5D;

        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (double d = 0.0D; d < len; d += period) {
            double dEnd = Math.min(len, d + dashPx);
            emitSegmentQuad(bb, mat, x0 + ux * d, y0 + uy * d, x0 + ux * dEnd, y0 + uy * dEnd, halfT, r, g, b, a);
        }
        BufferUploader.drawWithShader(bb.end());
    }

    private static void emitSegmentQuad(BufferBuilder bb, Matrix4f mat, double x0, double y0, double x1, double y1,
                                        double halfT, float r, float g, float b, float a) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double len = Math.hypot(dx, dy);
        if (len < 1e-4D) return;
        double nx = -dy / len * halfT;
        double ny = dx / len * halfT;
        // 稍微向两端延伸 0.45*halfT 让直角拐点严丝合缝
        double ex = dx / len * (halfT * 0.45D);
        double ey = dy / len * (halfT * 0.45D);

        bb.vertex(mat, (float) (x0 - ex + nx), (float) (y0 - ey + ny), 0.0F).color(r, g, b, a).endVertex();
        bb.vertex(mat, (float) (x0 - ex - nx), (float) (y0 - ey - ny), 0.0F).color(r, g, b, a).endVertex();
        bb.vertex(mat, (float) (x1 + ex - nx), (float) (y1 + ey - ny), 0.0F).color(r, g, b, a).endVertex();
        bb.vertex(mat, (float) (x1 + ex + nx), (float) (y1 + ey + ny), 0.0F).color(r, g, b, a).endVertex();
    }

    private static void drawDiamond(Matrix4f mat, double cx, double cy, double r,
                                    float cr, float cg, float cb, float ca) {
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        bb.vertex(mat, (float) cx, (float) (cy - r), 0.0F).color(cr, cg, cb, ca).endVertex();
        bb.vertex(mat, (float) (cx - r), (float) cy, 0.0F).color(cr, cg, cb, ca).endVertex();
        bb.vertex(mat, (float) cx, (float) (cy + r), 0.0F).color(cr, cg, cb, ca).endVertex();
        bb.vertex(mat, (float) (cx + r), (float) cy, 0.0F).color(cr, cg, cb, ca).endVertex();
        BufferUploader.drawWithShader(bb.end());
    }

    private static boolean isStormOverlayEnabled() {
        try {
            return PvpBattleConfig.SHOW_STORM_ON_LARGE_MAP.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    static boolean isLandmarkOverlayEnabled() {
        try {
            return PvpBattleConfig.SHOW_LANDMARKS_ON_LARGE_MAP.get();
        } catch (Throwable ignored) {
            return true;
        }
    }
}
