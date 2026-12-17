package pvp.pvploot;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = PvpLootMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PvpLootClient {
    private record Highlight(LootTier tier, long expireMs, long fadeMs) {}

    private static final Map<BlockPos, Highlight> HIGHLIGHTS = new ConcurrentHashMap<>();

    private static java.util.List<PlayerCompass.Mark> marks=java.util.List.of();
    private static long last;
    static void radar(PlayerCompass.Radar packet){marks=packet.marks();last=System.nanoTime();}
    private PvpLootClient() {}

    public static void applyHighlights(PvpLootMod.S2CHighlightChestsPacket pkt) {
        HIGHLIGHTS.clear();
        long now = System.currentTimeMillis();
        long durMs = Math.max(500L, pkt.durationTicks() * 50L);
        long fadeMs = Math.min(1500L, durMs / 3L);
        long expire = now + durMs;
        for (LootChestSavedData.ScanHit h : pkt.hits()) {
            HIGHLIGHTS.put(h.pos().immutable(), new Highlight(h.tier(), expire, fadeMs));
        }
    }

    public static void removeHighlight(BlockPos pos) {
        if (pos != null) HIGHLIGHTS.remove(pos);
    }

    public static void clearHighlights() {
        HIGHLIGHTS.clear();
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        marks=java.util.List.of();
        HIGHLIGHTS.clear();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (HIGHLIGHTS.isEmpty() && marks.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            HIGHLIGHTS.clear();
            return;
        }

        long now = System.currentTimeMillis();
        // 先清理已过期的条目
        Iterator<Map.Entry<BlockPos, Highlight>> it = HIGHLIGHTS.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().expireMs() <= now) {
                it.remove();
            }
        }
        if (HIGHLIGHTS.isEmpty() && marks.isEmpty()) return;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = poseStack.last().pose();

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.lineWidth(2.5F);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder bb = tess.getBuilder();
        bb.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);

        // 轻微脉动呼吸感
        float pulse = 0.85f + 0.15f * (float) Math.sin((now % 1200L) / 1200.0 * Math.PI * 2.0);

        // 安全视锥投影上限：即使客户端视距较低，128 格宝箱与全图超远距离敌人依然不会被远裁剪面吞掉
        final double maxSafeDist = 72.0D;

        for (Map.Entry<BlockPos, Highlight> en : HIGHLIGHTS.entrySet()) {
            BlockPos pos = en.getKey();
            Highlight h = en.getValue();
            long left = h.expireMs() - now;
            if (left <= 0) continue;

            float alpha = left < h.fadeMs() ? (float) left / (float) h.fadeMs() : 1.0f;
            alpha = Math.max(0.05f, Math.min(1.0f, alpha * pulse));

            float r = h.tier().r;
            float g = h.tier().g;
            float b = h.tier().b;

            double wx = pos.getX() + 0.5D;
            double wy = pos.getY() + 0.5D;
            double wz = pos.getZ() + 0.5D;
            double dist = Math.sqrt((wx - cam.x) * (wx - cam.x) + (wy - cam.y) * (wy - cam.y) + (wz - cam.z) * (wz - cam.z));
            float cx, cy, cz, half, cross;
            if (dist > maxSafeDist && dist > 1e-4D) {
                double s = maxSafeDist / dist;
                cx = (float) (cam.x + (wx - cam.x) * s);
                cy = (float) (cam.y + (wy - cam.y) * s);
                cz = (float) (cam.z + (wz - cam.z) * s);
                // 保持与真实世界一致的透视视角，同时给远距离箱子一个清晰最小可视尺寸
                half = (float) Math.max(0.28D, 0.48D * s);
                cross = (float) Math.max(0.22D, 0.24D * s);
            } else {
                cx = (float) wx;
                cy = (float) wy;
                cz = (float) wz;
                half = 0.48f;
                cross = 0.24f;
            }

            // 外框立方体（穿墙发光轮廓）
            drawBox(bb, mat, cx - half, cy - half, cz - half, cx + half, cy + half, cz + half, r, g, b, alpha);

            // 中心高对比度十字菱标（远距离更易辨认）
            line(bb, mat, cx - cross, cy, cz, cx + cross, cy, cz, 1.0f, 1.0f, 1.0f, alpha * 0.9f);
            line(bb, mat, cx, cy - cross, cz, cx, cy + cross, cz, 1.0f, 1.0f, 1.0f, alpha * 0.9f);
            line(bb, mat, cx, cy, cz - cross, cx, cy, cz + cross, 1.0f, 1.0f, 1.0f, alpha * 0.9f);
        }

        if (System.nanoTime() - last < 1000000000L) {
            for (var mark : marks) {
                var entity = mc.level.getEntity(mark.id());
                Vec3 v = entity == null ? new Vec3(mark.x(), mark.y(), mark.z()) : entity.getPosition(event.getPartialTick());
                float h = entity == null ? 1.8f : entity.getBbHeight();
                float r = mark.friend() ? 0.13f : 1f, g = mark.friend() ? 1f : 0.18f, b = mark.friend() ? 0.94f : 0.17f;

                double dist = cam.distanceTo(v);
                float x, y, z, bw, bh, size;
                if (dist > maxSafeDist && dist > 1e-4D) {
                    double s = maxSafeDist / dist;
                    x = (float) (cam.x + (v.x - cam.x) * s);
                    y = (float) (cam.y + (v.y - cam.y) * s);
                    z = (float) (cam.z + (v.z - cam.z) * s);
                    // 超远距离投影到安全视锥面，同时放大轮廓与头顶菱标（全图 2000+ 格清晰可见）
                    bw = (float) Math.max(0.45D, 0.34D * s);
                    bh = (float) Math.max(1.25D, h * s);
                    size = (float) (maxSafeDist * 0.026D);
                } else {
                    x = (float) v.x;
                    y = (float) v.y;
                    z = (float) v.z;
                    bw = 0.34f;
                    bh = h;
                    size = Math.max(0.32f, (float) dist * 0.022f);
                }
                drawBox(bb, mat, x - bw, y, z - bw, x + bw, y + bh, z + bw, r, g, b, 0.95f);
                for (int j = 0; j < 4; j++) {
                    float dx = j == 0 ? size : j == 1 ? -size : 0;
                    float dz = j == 2 ? size : j == 3 ? -size : 0;
                    for (int k = 0; k < 2; k++) {
                        line(bb, mat, x, y + bh + 0.25f + 2 * k * size, z, x + dx, y + bh + 0.25f + size, z + dz, r, g, b, 1f);
                    }
                }
            }
        }
        BufferUploader.drawWithShader(bb.end());

        RenderSystem.lineWidth(1.0F);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        poseStack.popPose();
    }

    private static void drawBox(BufferBuilder bb, Matrix4f m,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float r, float g, float b, float a) {
        // 底面 4 边
        line(bb, m, x0, y0, z0, x1, y0, z0, r, g, b, a);
        line(bb, m, x1, y0, z0, x1, y0, z1, r, g, b, a);
        line(bb, m, x1, y0, z1, x0, y0, z1, r, g, b, a);
        line(bb, m, x0, y0, z1, x0, y0, z0, r, g, b, a);
        // 顶面 4 边
        line(bb, m, x0, y1, z0, x1, y1, z0, r, g, b, a);
        line(bb, m, x1, y1, z0, x1, y1, z1, r, g, b, a);
        line(bb, m, x1, y1, z1, x0, y1, z1, r, g, b, a);
        line(bb, m, x0, y1, z1, x0, y1, z0, r, g, b, a);
        // 4 条竖边
        line(bb, m, x0, y0, z0, x0, y1, z0, r, g, b, a);
        line(bb, m, x1, y0, z0, x1, y1, z0, r, g, b, a);
        line(bb, m, x1, y0, z1, x1, y1, z1, r, g, b, a);
        line(bb, m, x0, y0, z1, x0, y1, z1, r, g, b, a);
    }

    private static void line(BufferBuilder bb, Matrix4f m,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float r, float g, float b, float a) {
        bb.vertex(m, x0, y0, z0).color(r, g, b, a).endVertex();
        bb.vertex(m, x1, y1, z1).color(r, g, b, a).endVertex();
    }
}
