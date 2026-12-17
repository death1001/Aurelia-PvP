package pvp.damagepop;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

@Mod.EventBusSubscriber(modid = DamagePopMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DamagePopRenderer {
    private static final int MAX_ACTIVE = 64;
    private static final int OUTLINE_RGB = 0x0B0F17;
    private static final float OUTLINE_OFFSET_PX = 0.65f;
    private static final float BASE_WORLD_SCALE = 0.022f;

    private static final class ActivePopup {
        final int targetEntityId;
        final String text;
        final int rgb;
        final DamageKind kind;
        final boolean critical;
        final boolean selfFeedback;
        final boolean firstPersonAnchored;
        final int maxTicks;

        int ageTicks;
        double x, y, z;
        double prevX, prevY, prevZ;
        double vx, vy, vz;
        final double gravity;
        final double drag;

        ActivePopup(
            int targetEntityId,
            String text,
            int rgb,
            DamageKind kind,
            boolean critical,
            boolean selfFeedback,
            boolean firstPersonAnchored,
            int maxTicks,
            double x,
            double y,
            double z,
            double vx,
            double vy,
            double vz,
            double gravity,
            double drag
        ) {
            this.targetEntityId = targetEntityId;
            this.text = text;
            this.rgb = rgb;
            this.kind = kind;
            this.critical = critical;
            this.selfFeedback = selfFeedback;
            this.firstPersonAnchored = firstPersonAnchored;
            this.maxTicks = Math.max(8, maxTicks);
            this.x = x;
            this.y = y;
            this.z = z;
            this.prevX = x;
            this.prevY = y;
            this.prevZ = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.gravity = gravity;
            this.drag = drag;
        }

        void tick() {
            prevX = x;
            prevY = y;
            prevZ = z;
            x += vx;
            y += vy;
            z += vz;
            vx *= drag;
            vz *= drag;
            vy = vy * drag - gravity;
            ageTicks++;
        }
    }

    private static final List<ActivePopup> ACTIVE = new ArrayList<>();
    private static ClientLevel trackedLevel;

    private DamagePopRenderer() {}

    public static void clear() {
        ACTIVE.clear();
    }

    private static void syncLevel(ClientLevel level) {
        if (trackedLevel != level) {
            ACTIVE.clear();
            trackedLevel = level;
        }
    }

    public static void onPopup(DamagePopNetwork.S2CPopupPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        syncLevel(mc.level);
        if (trackedLevel == null || mc.player == null) {
            return;
        }

        DamageKind kind = pkt.kind();
        boolean critical = pkt.critical();
        String text = buildDisplayText(kind, pkt.amount(), critical);
        int rgb = kind.displayRgb(critical);

        float lifeMul = DamagePopConfig.lifetimeScale();
        int baseLife = switch (kind) {
            case HEAL, BLOCK -> 20;
            default -> critical ? 26 : 22;
        };
        int maxTicks = Math.max(8, Math.round(baseLife * lifeMul));

        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 camPos = camera.getPosition();
        Vector3f lookF = camera.getLookVector();
        Vector3f leftF = camera.getLeftVector();
        Vector3f upF = camera.getUpVector();

        Vec3 forward = new Vec3(lookF.x(), lookF.y(), lookF.z());
        Vec3 right = new Vec3(-leftF.x(), -leftF.y(), -leftF.z());
        Vec3 up = new Vec3(upF.x(), upF.y(), upF.z());

        int recentSameTarget = countRecentForTarget(pkt.targetEntityId());
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        boolean firstPersonSelf = pkt.selfFeedback() && mc.options.getCameraType().isFirstPerson();
        double sx, sy, sz;
        double vx, vy, vz;
        double gravity;
        double drag;

        if (firstPersonSelf) {
            double slotOffsetY = (recentSameTarget % 3) * 0.11D;
            double slotOffsetR = ((recentSameTarget % 2 == 0) ? 0.0D : 0.14D) + rng.nextDouble(-0.03D, 0.03D);
            Vec3 base = camPos
                .add(forward.scale(1.32D))
                .add(right.scale(0.50D + slotOffsetR))
                .add(up.scale(-0.20D + slotOffsetY));
            sx = base.x;
            sy = base.y;
            sz = base.z;
            vx = right.x * 0.005D;
            vy = 0.015D;
            vz = right.z * 0.005D;
            gravity = 0.0004D;
            drag = 0.94D;
        } else {
            // 轻微向摄像机方向偏移，防止文字埋在大型实体碰撞箱内部被深度裁剪
            double toCamX = camPos.x - pkt.x();
            double toCamZ = camPos.z - pkt.z();
            double horizLen = Math.sqrt(toCamX * toCamX + toCamZ * toCamZ);
            double nudgeX = horizLen > 0.001D ? (toCamX / horizLen) * 0.28D : 0.0D;
            double nudgeZ = horizLen > 0.001D ? (toCamZ / horizLen) * 0.28D : 0.0D;

            // 多段连击按交替左右扇形错位，保持画面清爽不重叠
            int side = (recentSameTarget % 2 == 0) ? 1 : -1;
            int tier = recentSameTarget / 2;
            double lateralSpread = side * (0.14D + Math.min(tier, 3) * 0.11D) + rng.nextDouble(-0.05D, 0.05D);
            double verticalStagger = (recentSameTarget % 4) * 0.13D + rng.nextDouble(-0.04D, 0.06D);

            sx = pkt.x() + nudgeX + right.x * lateralSpread;
            sy = pkt.y() + verticalStagger;
            sz = pkt.z() + nudgeZ + right.z * lateralSpread;

            double lateralVel = side * (0.018D + rng.nextDouble(0.004D, 0.014D));
            vx = right.x * lateralVel;
            vz = right.z * lateralVel;
            vy = (kind == DamageKind.HEAL || kind == DamageKind.BLOCK)
                ? 0.058D + rng.nextDouble(0.0D, 0.010D)
                : (critical ? 0.086D : 0.072D) + rng.nextDouble(0.0D, 0.012D);
            gravity = (kind == DamageKind.HEAL || kind == DamageKind.BLOCK) ? 0.0026D : 0.0042D;
            drag = 0.945D;
        }

        if (ACTIVE.size() >= MAX_ACTIVE) {
            ACTIVE.remove(0);
        }
        ACTIVE.add(new ActivePopup(
            pkt.targetEntityId(),
            text,
            rgb,
            kind,
            critical,
            pkt.selfFeedback(),
            firstPersonSelf,
            maxTicks,
            sx, sy, sz,
            vx, vy, vz,
            gravity,
            drag
        ));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        syncLevel(mc.level);
        if (trackedLevel == null || mc.isPaused() || ACTIVE.isEmpty()) {
            return;
        }
        Iterator<ActivePopup> it = ACTIVE.iterator();
        while (it.hasNext()) {
            ActivePopup popup = it.next();
            popup.tick();
            if (popup.ageTicks >= popup.maxTicks) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        syncLevel(mc.level);
        if (ACTIVE.isEmpty() || !DamagePopClient.isEnabled()) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        Font font = mc.font;
        float partialTick = event.getPartialTick();

        float userScale = DamagePopConfig.textScale();
        boolean outlined = DamagePopConfig.outlinedText();
        Font.DisplayMode displayMode = DamagePopConfig.seeThroughWalls()
            ? Font.DisplayMode.SEE_THROUGH
            : Font.DisplayMode.NORMAL;

        for (ActivePopup popup : ACTIVE) {
            float age = popup.ageTicks + partialTick;
            float progress = age / popup.maxTicks;
            if (progress >= 1.0f) {
                continue;
            }

            float alpha = computeAlpha(progress);
            int alphaByte = Math.round(alpha * 255.0f);
            // 低于 8 时直接跳过，避免原版 Font.adjustColor 把极低 alpha 强制回退成完全不透明闪烁
            if (alphaByte < 8) {
                continue;
            }

            double rx = Mth.lerp(partialTick, popup.prevX, popup.x);
            double ry = Mth.lerp(partialTick, popup.prevY, popup.y);
            double rz = Mth.lerp(partialTick, popup.prevZ, popup.z);

            double dx = rx - camPos.x;
            double dy = ry - camPos.y;
            double dz = rz - camPos.z;
            double dist = Math.max(0.75D, Math.sqrt(dx * dx + dy * dy + dz * dz));

            float distComp = popup.firstPersonAnchored
                ? 0.56f
                : (float) Mth.clamp(Math.sqrt(dist / 6.5D), 0.78D, 2.25D);
            float animScale = computePopScale(age, popup.kind, popup.critical);
            float worldScale = BASE_WORLD_SCALE * userScale * animScale * distComp;

            int mainColor = (alphaByte << 24) | (popup.rgb & 0x00FFFFFF);
            int outlineAlphaByte = Math.round(alpha * 0.78f * 255.0f);
            int outlineColor = (outlineAlphaByte << 24) | OUTLINE_RGB;

            float xCenter = -font.width(popup.text) * 0.5f;
            float yCenter = -font.lineHeight * 0.5f;

            poseStack.pushPose();
            poseStack.translate(dx, dy, dz);
            poseStack.mulPose(camera.rotation());
            poseStack.scale(-worldScale, -worldScale, worldScale);

            if (outlined && outlineAlphaByte >= 8) {
                Matrix4f outlineMatrix = poseStack.last().pose();
                font.drawInBatch(popup.text, xCenter - OUTLINE_OFFSET_PX, yCenter, outlineColor, false, outlineMatrix, bufferSource, displayMode, 0, LightTexture.FULL_BRIGHT);
                font.drawInBatch(popup.text, xCenter + OUTLINE_OFFSET_PX, yCenter, outlineColor, false, outlineMatrix, bufferSource, displayMode, 0, LightTexture.FULL_BRIGHT);
                font.drawInBatch(popup.text, xCenter, yCenter - OUTLINE_OFFSET_PX, outlineColor, false, outlineMatrix, bufferSource, displayMode, 0, LightTexture.FULL_BRIGHT);
                font.drawInBatch(popup.text, xCenter, yCenter + OUTLINE_OFFSET_PX, outlineColor, false, outlineMatrix, bufferSource, displayMode, 0, LightTexture.FULL_BRIGHT);

                // Camera.forwards 对应局部 +Z，故负向 Z 贴近摄像机，确保主体文字始终在描边前方、无 Z-fighting
                poseStack.translate(0.0f, 0.0f, -0.03f);
                Matrix4f mainMatrix = poseStack.last().pose();
                font.drawInBatch(popup.text, xCenter, yCenter, mainColor, false, mainMatrix, bufferSource, displayMode, 0, LightTexture.FULL_BRIGHT);
            } else {
                if (outlineAlphaByte >= 8) {
                    Matrix4f shadowMatrix = poseStack.last().pose();
                    font.drawInBatch(popup.text, xCenter + 0.85f, yCenter + 0.85f, outlineColor, false, shadowMatrix, bufferSource, displayMode, 0, LightTexture.FULL_BRIGHT);
                    poseStack.translate(0.0f, 0.0f, -0.03f);
                }
                Matrix4f mainMatrix = poseStack.last().pose();
                font.drawInBatch(popup.text, xCenter, yCenter, mainColor, false, mainMatrix, bufferSource, displayMode, 0, LightTexture.FULL_BRIGHT);
            }

            poseStack.popPose();
        }

        bufferSource.endBatch();
    }

    private static int countRecentForTarget(int targetEntityId) {
        int count = 0;
        for (ActivePopup popup : ACTIVE) {
            if (popup.targetEntityId == targetEntityId && popup.ageTicks < 10) {
                count++;
            }
        }
        return count;
    }

    private static String buildDisplayText(DamageKind kind, float amount, boolean critical) {
        if (kind == DamageKind.BLOCK) {
            return Component.translatable("damagepop.text.blocked").getString();
        }
        String formatted = formatNumber(amount, DamagePopConfig.showDecimals());
        if (kind == DamageKind.HEAL) {
            return "+" + formatted;
        }
        if (critical && DamagePopConfig.critPrefix()) {
            return "\u2726 " + formatted;
        }
        return formatted;
    }

    private static String formatNumber(float value, boolean allowDecimals) {
        float safe = Math.max(0.1f, value);
        if (!allowDecimals) {
            return Integer.toString(Math.max(1, Math.round(safe)));
        }
        float roundedTenths = Math.round(safe * 10.0f) / 10.0f;
        int nearestInt = Math.round(roundedTenths);
        if (Math.abs(roundedTenths - nearestInt) < 0.05f) {
            return Integer.toString(Math.max(1, nearestInt));
        }
        return String.format(Locale.ROOT, "%.1f", roundedTenths);
    }

    private static float computeAlpha(float progress) {
        if (progress <= 0.65f) {
            return 1.0f;
        }
        float fade = (progress - 0.65f) / 0.35f;
        float clamped = Mth.clamp(fade, 0.0f, 1.0f);
        return 1.0f - clamped * clamped;
    }

    private static float computePopScale(float ageTicks, DamageKind kind, boolean critical) {
        float settle = (kind == DamageKind.HEAL || kind == DamageKind.BLOCK)
            ? 0.88f
            : (critical ? 1.16f : 1.00f);
        float peak = (kind == DamageKind.HEAL || kind == DamageKind.BLOCK)
            ? 0.95f
            : (critical ? 1.32f : 1.07f);
        float start = (kind == DamageKind.HEAL || kind == DamageKind.BLOCK)
            ? 0.70f
            : (critical ? 0.76f : 0.68f);

        if (ageTicks < 2.2f) {
            float u = ageTicks / 2.2f;
            float ease = 1.0f - (1.0f - u) * (1.0f - u);
            return Mth.lerp(ease, start, peak);
        }
        if (ageTicks < 5.0f) {
            float u = (ageTicks - 2.2f) / 2.8f;
            float ease = 1.0f - (1.0f - u) * (1.0f - u);
            return Mth.lerp(ease, peak, settle);
        }
        return settle;
    }
}
