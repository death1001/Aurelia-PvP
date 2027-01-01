package pvp.pvpbattle;

import com.mojang.blaze3d.Blaze3D;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.SmoothDouble;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 客户端背后跟随观战控制器：
 * - 支持两种后置弹簧臂视角（按 V 键无缝切换）：
 *   0 = 背后自由环视（移动鼠标 360° 观察战局，滚轮调节视距 2.5~7.0 格）
 *   1 = 背后过肩跟随（平滑阻尼跟随目标朝向 + 右肩防穿墙微偏移）
 * - 左键/右键切下一个/上一个存活玩家，Shift 脱离进入自由飞行，自由飞行时按 V 快速重新附着。
 */
@Mod.EventBusSubscriber(modid = PvpBattleMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SpectateClient {
    public static final int VIEW_FREE_ORBIT = 0;
    public static final int VIEW_SHOULDER_FOLLOW = 1;

    private static final net.minecraftforge.client.settings.IKeyConflictContext VIEW_CONTEXT = new net.minecraftforge.client.settings.IKeyConflictContext(){
        public boolean isActive(){return Minecraft.getInstance().screen==null && hasSession();}
        public boolean conflicts(net.minecraftforge.client.settings.IKeyConflictContext other){return other==this;}
    };
    static final KeyMapping KEY_TOGGLE_VIEW = new KeyMapping(
        "key.pvpbattle.spectate_mode",VIEW_CONTEXT,
        com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V,
        "key.categories.pvpbattle"
    );

    private static PvpBattleMod.S2CSpectateSyncPacket syncState = null;
    private static int awaitingModeTicks;
    private static int viewMode = VIEW_FREE_ORBIT;
    private static int lastTargetEntityId = -1;
    private static float orbitYaw = 0.0F;
    private static float orbitPitch = 16.0F;
    private static float followYaw = 0.0F;
    private static float followPitch = 14.0F;
    private static float activeYaw = 0.0F;
    private static float activePitch = 14.0F;
    private static double zoomDistance = 4.2D;
    private static boolean zoomInitialized = false;
    private static long lastFrameNanos = 0L;
    private static boolean cameraOverriddenThisFrame = false;

    private SpectateClient() {}

    public static void handleSync(PvpBattleMod.S2CSpectateSyncPacket pkt) {
        if (pkt == null || !pkt.active()) {
            resetState();
            return;
        }
        if (!zoomInitialized) {
            zoomDistance = Mth.clamp(PvpBattleConfig.SPECTATE_DEFAULT_DISTANCE.get(), 2.5D, 7.0D);
            zoomInitialized = true;
        }
        if (!pkt.attached()) {
            lastTargetEntityId = -1;
            cameraOverriddenThisFrame = false;
        }
        if (syncState == null) awaitingModeTicks = 40;
        syncState = pkt;
    }

    public static void resetState() {
        syncState = null;
        awaitingModeTicks = 0;
        lastTargetEntityId = -1;
        lastFrameNanos = 0L;
        cameraOverriddenThisFrame = false;
    }

    public static int getViewMode() {
        return viewMode;
    }

    public static void setViewMode(int mode) {
        viewMode = (mode == VIEW_SHOULDER_FOLLOW) ? VIEW_SHOULDER_FOLLOW : VIEW_FREE_ORBIT;
        orbitYaw = activeYaw;
        orbitPitch = Mth.clamp(activePitch, -65.0F, 80.0F);
        followYaw = activeYaw;
        followPitch = Mth.clamp(activePitch, -65.0F, 75.0F);
    }

    public static void setZoomDistance(double dist) {
        zoomDistance = Mth.clamp(dist, 2.5D, 7.0D);
        zoomInitialized = true;
    }

    public static double getZoomDistance() {
        return zoomDistance;
    }

    public static boolean isAttachedActive() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isSpectator()) return false;
        PvpBattleMod.S2CSpectateSyncPacket st = syncState;
        if (st == null || !st.active() || !st.attached() || st.targetEntityId() < 0) return false;
        Entity cam = mc.getCameraEntity();
        return cam != null && cam != mc.player && cam.getId() == st.targetEntityId();
    }

    // Input follows the authorized session immediately, even before the target's spawn/camera packet.
    private static boolean hasSession() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.isSpectator() && syncState != null && syncState.active();
    }
    private static boolean wantsAttached() {
        return hasSession() && syncState.attached() && syncState.targetEntityId() >= 0;
    }
    public static boolean isFreeRoamActive() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isSpectator()) return false;
        PvpBattleMod.S2CSpectateSyncPacket st = syncState;
        return st != null && st.active() && !st.attached();
    }

    public static boolean applyCameraSetup(Camera camera, BlockGetter level, Entity entity, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isSpectator()) {
            cameraOverriddenThisFrame = false;
            return false;
        }
        PvpBattleMod.S2CSpectateSyncPacket st = syncState;
        if (st == null || !st.active() || !st.attached() || st.targetEntityId() < 0) {
            cameraOverriddenThisFrame = false;
            return false;
        }
        if (entity == null || entity == mc.player || entity.getId() != st.targetEntityId()) {
            cameraOverriddenThisFrame = false;
            return false;
        }
        if (!CameraAccess.READY) {
            cameraOverriddenThisFrame = false;
            return false;
        }

        if (!zoomInitialized) {
            zoomDistance = Mth.clamp(PvpBattleConfig.SPECTATE_DEFAULT_DISTANCE.get(), 2.5D, 7.0D);
            zoomInitialized = true;
        }

        long now = System.nanoTime();
        double dt = lastFrameNanos == 0L
            ? (1.0D / 60.0D)
            : Math.max(0.0005D, Math.min(0.1D, (now - lastFrameNanos) * 1.0e-9D));
        lastFrameNanos = now;

        // 切换到新目标时，立刻将后置相机对齐到目标正后方，避免跨地图甩镜
        if (entity.getId() != lastTargetEntityId) {
            lastTargetEntityId = entity.getId();
            float initYaw = entity.getViewYRot(partialTick);
            float initPitch = Mth.clamp(entity.getViewXRot(partialTick) * 0.35F + 14.0F, -15.0F, 35.0F);
            orbitYaw = initYaw;
            orbitPitch = initPitch;
            followYaw = initYaw;
            followPitch = Mth.clamp(entity.getViewXRot(partialTick), -55.0F, 65.0F);
        }

        if (viewMode == VIEW_FREE_ORBIT) {
            activeYaw = orbitYaw;
            activePitch = orbitPitch;
        } else {
            float targetYaw = entity.getViewYRot(partialTick);
            float targetPitch = Mth.clamp(entity.getViewXRot(partialTick), -60.0F, 70.0F);
            double smooth = PvpBattleConfig.SPECTATE_SHOULDER_SMOOTHING.get();
            float alpha = (float) (1.0D - Math.exp(-smooth * dt));
            followYaw = Mth.wrapDegrees(followYaw + Mth.wrapDegrees(targetYaw - followYaw) * alpha);
            followPitch = Mth.clamp(followPitch + (targetPitch - followPitch) * alpha, -65.0F, 75.0F);
            activeYaw = followYaw;
            activePitch = followPitch;
        }

        CameraAccess.setInitialized(camera, true);
        CameraAccess.setLevel(camera, level);
        CameraAccess.setEntity(camera, entity);
        CameraAccess.setDetached(camera, true);
        CameraAccess.setRotation(camera, activeYaw, activePitch);

        float eyeH = Mth.lerp(partialTick, CameraAccess.getEyeHeightOld(camera), CameraAccess.getEyeHeight(camera));
        if (eyeH <= 0.05F) {
            eyeH = entity.getEyeHeight();
        }
        double px = Mth.lerp(partialTick, entity.xo, entity.getX());
        double py = Mth.lerp(partialTick, entity.yo, entity.getY()) + eyeH + 0.14D;
        double pz = Mth.lerp(partialTick, entity.zo, entity.getZ());
        CameraAccess.setPosition(camera, px, py, pz);

        if (viewMode == VIEW_SHOULDER_FOLLOW) {
            double safeRight = computeSafeRightOffset(level, camera, entity, 0.46D);
            CameraAccess.move(camera, 0.0D, 0.12D, -safeRight);
        }

        double maxZoom = CameraAccess.getMaxZoom(camera, zoomDistance);
        CameraAccess.move(camera, -maxZoom, 0.0D, 0.0D);
        cameraOverriddenThisFrame = true;
        return true;
    }

    private static double computeSafeRightOffset(BlockGetter level, Camera camera, Entity entity, double desired) {
        Vec3 origin = camera.getPosition();
        Vector3f left = camera.getLeftVector();
        Vec3 rightEnd = origin.add(-left.x() * desired, -left.y() * desired, -left.z() * desired);
        HitResult hit = level.clip(new ClipContext(origin, rightEnd, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
        if (hit.getType() != HitResult.Type.MISS) {
            double dist = hit.getLocation().distanceTo(origin);
            return Math.max(0.0D, dist - 0.18D);
        }
        return desired;
    }

    public static boolean handleMouseTurn(MouseHandler mouse) {
        if (!isAttachedActive() || !MouseAccess.READY) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        double now = Blaze3D.getTime();
        MouseAccess.setLastMouseEventTime(mouse, now);

        double accX = MouseAccess.getAndResetDX(mouse);
        double accY = MouseAccess.getAndResetDY(mouse);
        MouseAccess.resetSmooth(mouse);

        if (!mouse.isMouseGrabbed() || !mc.isWindowActive()) {
            return true;
        }
        if (viewMode != VIEW_FREE_ORBIT) {
            return true;
        }

        double sens = mc.options.sensitivity().get() * 0.6D + 0.2D;
        double factor = sens * sens * sens * 8.0D;
        double dx = accX * factor;
        double dy = accY * factor * (mc.options.invertYMouse().get() ? -1.0D : 1.0D);

        orbitYaw = Mth.wrapDegrees(orbitYaw + (float) (dx * 0.15D));
        orbitPitch = Mth.clamp(orbitPitch + (float) (dy * 0.15D), -65.0F, 80.0F);
        return true;
    }

    private static void sendAction(int action) {
        PvpBattleMod.NET.sendToServer(new PvpBattleMod.C2SSpectateActionPacket(action, null));
    }

    private static void playClick(float pitch) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.42F, pitch);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (cameraOverriddenThisFrame && isAttachedActive()) {
            event.setYaw(activeYaw);
            event.setPitch(activePitch);
            event.setRoll(0.0F);
        }
    }

    private static void toggleView(LocalPlayer p) {
        if (wantsAttached()) {
            int next = viewMode == VIEW_FREE_ORBIT ? VIEW_SHOULDER_FOLLOW : VIEW_FREE_ORBIT;
            setViewMode(next);
            playClick(next == VIEW_FREE_ORBIT ? 1.12F : 1.28F);
            p.displayClientMessage(Component.literal(next == VIEW_FREE_ORBIT
                ? "§b[观战视角] §e自由环视" : "§b[观战视角] §e过肩跟随"), true);
        } else if (isFreeRoamActive()) {
            sendAction(SpectateManager.ACTION_REATTACH);
            playClick(1.15F);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKey(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !hasSession() || event.getAction() != GLFW.GLFW_PRESS) return;
        // Use the actual press edge: a shared V mapping may not receive the vanilla click counter.
        if (KEY_TOGGLE_VIEW.matches(event.getKey(), event.getScanCode())) {
            toggleView(mc.player);
        } else if (wantsAttached() && mc.options.keyShift.matches(event.getKey(), event.getScanCode())) {
            sendAction(SpectateManager.ACTION_DETACH);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !hasSession() || event.getAction() != GLFW.GLFW_PRESS) return;
        int button = event.getButton();
        if (KEY_TOGGLE_VIEW.matchesMouse(button)) {
            event.setCanceled(true);
            toggleView(mc.player);
        } else if (wantsAttached() && mc.options.keyShift.matchesMouse(button)) {
            event.setCanceled(true);
            sendAction(SpectateManager.ACTION_DETACH);
        } else if (wantsAttached() && (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)) {
            event.setCanceled(true);
            sendAction(button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? SpectateManager.ACTION_NEXT : SpectateManager.ACTION_PREV);
            playClick(button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? 1.18F : 0.96F);
        }
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isCanceled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !wantsAttached()) return;
        if (event.isAttack() || event.isUseItem()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (event.isCanceled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !wantsAttached()) return;
        double delta = event.getScrollDelta();
        if (delta == 0.0D) return;
        event.setCanceled(true);
        zoomDistance = Mth.clamp(zoomDistance - delta * 0.45D, 2.5D, 7.0D);
        zoomInitialized = true;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        // The edge handler above is the only dispatcher; consume vanilla counters so a repeat can never toggle twice.
        while (KEY_TOGGLE_VIEW.consumeClick()) { }
        if (syncState == null) return;
        if (mc.player == null || !mc.player.isSpectator()) {
            // Vanilla game-mode / respawn packets and the Forge session need not be processed on the same tick.
            if (awaitingModeTicks > 0) { --awaitingModeTicks; return; }
            resetState();
            return;
        }
        awaitingModeTicks = 0;
        if (wantsAttached() && mc.level != null && !isAttachedActive()) {
            // A vanilla camera packet can arrive before its target is tracked (notably right after respawn).
            // Restore only the currently authorized UUID, never an arbitrary/recycled local entity.
            Entity target = mc.level.getEntity(syncState.targetEntityId());
            if (target != null && target != mc.player && !target.isRemoved()
                && syncState.targetUuid() != null && syncState.targetUuid().equals(target.getUUID())) {
                mc.setCameraEntity(target);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        resetState();
    }

    static final IGuiOverlay SPECTATE_HUD_OVERLAY = (ForgeGui gui, GuiGraphics gg, float partialTick, int screenWidth, int screenHeight) -> {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        PvpBattleMod.S2CSpectateSyncPacket st = syncState;
        if (p == null || !p.isSpectator() || mc.options.hideGui || st == null || !st.active()) return;

        Font font = mc.font;
        String keyLabel = KEY_TOGGLE_VIEW.getTranslatedKeyMessage().getString().toUpperCase();

        if (st.attached() && st.targetEntityId() >= 0) {
            final int w = 236;
            final int h = 44;
            final int x = (screenWidth - w) / 2;
            final int y = screenHeight - h - 10;
            final int pad = 7;
            final int accent = PvpBattleClient.teamAccentColor(st.targetTeamIdx());

            // 暗色玻璃卡片与队色顶边
            gg.fill(x, y, x + w, y + h, 0xCC0E121B);
            gg.fill(x, y, x + w, y + 2, accent);
            gg.fill(x, y + h - 1, x + w, y + h, 0x994B5563);
            gg.fill(x, y, x + 1, y + h, 0x994B5563);
            gg.fill(x + w - 1, y, x + w, y + h, 0x994B5563);

            // 第一行：目标队色 + 名字 + 职业 | 索引 + 击杀
            String teamTag = st.targetTeamIdx() >= 1 && st.targetTeamIdx() <= 4
                ? PvpBattleClient.teamColor(st.targetTeamIdx()) + "[" + PvpBattleClient.teamShortName(st.targetTeamIdx()) + "] "
                : "§e[自由] ";
            String classTag = (st.targetClassShort() == null || st.targetClassShort().isEmpty())
                ? ""
                : " " + PvpBattleClient.formatClassBadge(st.targetClassShort());
            String rightMeta = String.format("§7(%d/%d) §6⚔%d", st.targetIndex(), Math.max(1, st.aliveCount()), st.targetKills());
            int rightW = font.width(rightMeta);
            int maxNameW = w - pad * 2 - font.width("§f● ") - font.width(teamTag) - font.width(classTag) - rightW - 6;
            String namePart = PvpBattleClient.truncateToWidth(font, st.targetName(), Math.max(24, maxNameW));
            String topLeft = "§f● " + teamTag + "§f" + namePart + classTag;
            gg.drawString(font, topLeft, x + pad, y + 5, 0xFFFFFFFF, true);
            gg.drawString(font, rightMeta, x + w - pad - rightW, y + 5, 0xFFFFFFFF, false);

            // 第二行：血条 + 护盾 + 模式/视距标签
            String modeBadge = (viewMode == VIEW_FREE_ORBIT ? "§b环视 " : "§d过肩 ") + String.format("§7%.1fm", zoomDistance);
            int modeW = font.width(modeBadge);
            float maxHp = Math.max(1.0F, st.targetMaxHealth());
            float hp = Mth.clamp(st.targetHealth(), 0.0F, maxHp);
            String hpText = st.targetAbsorption() >= 0.5F
                ? String.format("§f%.0f§e+%.0f", hp, st.targetAbsorption())
                : String.format("§f%.0f/%.0f", hp, maxHp);
            int hpTextW = font.width(hpText);

            int barX = x + pad;
            int barY = y + 18;
            int barW = Math.max(54, w - pad * 2 - hpTextW - modeW - 14);
            int barH = 6;
            gg.fill(barX, barY, barX + barW, barY + barH, 0xCC1F2937);
            float ratio = hp / maxHp;
            if (ratio > 0.0F) {
                int fillW = Math.max(1, Math.round(barW * ratio));
                int hpCol = ratio > 0.55F ? 0xFF22C55E : (ratio > 0.28F ? 0xFFF59E0B : 0xFFEF4444);
                gg.fill(barX, barY, barX + fillW, barY + barH, hpCol);
            }
            if (st.targetAbsorption() > 0.05F) {
                float absRatio = Math.min(1.0F, st.targetAbsorption() / maxHp);
                int absW = Math.max(1, Math.round(barW * absRatio));
                gg.fill(barX, barY, barX + absW, barY + 2, 0xFFFACC15);
            }
            gg.drawString(font, hpText, barX + barW + 5, barY - 1, 0xFFFFFFFF, false);
            gg.drawString(font, modeBadge, x + w - pad - modeW, barY - 1, 0xFFFFFFFF, false);

            // 第三行：操作键位提示
            String hint = st.allowFreeRoam()
                ? "§e左/右§7切人 §8| §e" + keyLabel + "§7换视角 §8| §e滚轮§7调距 §8| §e" + mc.options.keyShift.getTranslatedKeyMessage().getString() + "§7自由飞"
                : "§e左/右§7切人 §8| §e" + keyLabel + "§7换视角 §8| §e滚轮§7调距";
            int hintW = font.width(hint);
            gg.drawString(font, hint, x + (w - hintW) / 2, y + 31, 0xFFD1D5DB, false);
        } else {
            // 自由飞行观战提示条
            String line = st.aliveCount() > 0
                ? "§b✦ 自由飞行观战 §7(存活 §e" + st.aliveCount() + "§7 人) §8| §f按 §e" + keyLabel + " §f附着存活玩家背后"
                : "§7✦ 自由飞行观战中";
            int tw = font.width(line);
            int w = tw + 16;
            int h = 18;
            int x = (screenWidth - w) / 2;
            int y = screenHeight - h - 14;
            gg.fill(x, y, x + w, y + h, 0xCC0E121B);
            gg.fill(x, y, x + w, y + 2, 0xFF38BDF8);
            gg.fill(x, y + h - 1, x + w, y + h, 0x994B5563);
            gg.fill(x, y, x + 1, y + h, 0x994B5563);
            gg.fill(x + w - 1, y, x + w, y + h, 0x994B5563);
            gg.drawString(font, line, x + 8, y + 6, 0xFFFFFFFF, true);
        }
    };

    private static final class CameraAccess {
        static final boolean READY;
        private static final Field F_INITIALIZED;
        private static final Field F_LEVEL;
        private static final Field F_ENTITY;
        private static final Field F_DETACHED;
        private static final Field F_EYE_HEIGHT;
        private static final Field F_EYE_HEIGHT_OLD;
        private static final Method M_SET_ROTATION;
        private static final Method M_SET_POSITION;
        private static final Method M_MOVE;
        private static final Method M_GET_MAX_ZOOM;

        static {
            Field fInit = null, fLevel = null, fEntity = null, fDetached = null, fEye = null, fEyeOld = null;
            Method mRot = null, mPos = null, mMove = null, mZoom = null;
            boolean ok = false;
            try {
                fInit = ObfuscationReflectionHelper.findField(Camera.class, "f_90549_");
                fLevel = ObfuscationReflectionHelper.findField(Camera.class, "f_90550_");
                fEntity = ObfuscationReflectionHelper.findField(Camera.class, "f_90551_");
                fDetached = ObfuscationReflectionHelper.findField(Camera.class, "f_90560_");
                fEye = ObfuscationReflectionHelper.findField(Camera.class, "f_90562_");
                fEyeOld = ObfuscationReflectionHelper.findField(Camera.class, "f_90563_");
                mRot = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90572_", float.class, float.class);
                mPos = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90584_", double.class, double.class, double.class);
                mMove = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90568_", double.class, double.class, double.class);
                mZoom = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90566_", double.class);
                ok = true;
            } catch (Throwable ignored) {
                ok = false;
            }
            F_INITIALIZED = fInit;
            F_LEVEL = fLevel;
            F_ENTITY = fEntity;
            F_DETACHED = fDetached;
            F_EYE_HEIGHT = fEye;
            F_EYE_HEIGHT_OLD = fEyeOld;
            M_SET_ROTATION = mRot;
            M_SET_POSITION = mPos;
            M_MOVE = mMove;
            M_GET_MAX_ZOOM = mZoom;
            READY = ok;
        }

        static void setInitialized(Camera c, boolean v) {
            try { F_INITIALIZED.setBoolean(c, v); } catch (Throwable ignored) {}
        }
        static void setLevel(Camera c, BlockGetter v) {
            try { F_LEVEL.set(c, v); } catch (Throwable ignored) {}
        }
        static void setEntity(Camera c, Entity v) {
            try { F_ENTITY.set(c, v); } catch (Throwable ignored) {}
        }
        static void setDetached(Camera c, boolean v) {
            try { F_DETACHED.setBoolean(c, v); } catch (Throwable ignored) {}
        }
        static float getEyeHeight(Camera c) {
            try { return F_EYE_HEIGHT.getFloat(c); } catch (Throwable ignored) { return 1.62F; }
        }
        static float getEyeHeightOld(Camera c) {
            try { return F_EYE_HEIGHT_OLD.getFloat(c); } catch (Throwable ignored) { return 1.62F; }
        }
        static void setRotation(Camera c, float yaw, float pitch) {
            try { M_SET_ROTATION.invoke(c, yaw, pitch); } catch (Throwable ignored) {}
        }
        static void setPosition(Camera c, double x, double y, double z) {
            try { M_SET_POSITION.invoke(c, x, y, z); } catch (Throwable ignored) {}
        }
        static void move(Camera c, double fwd, double up, double left) {
            try { M_MOVE.invoke(c, fwd, up, left); } catch (Throwable ignored) {}
        }
        static double getMaxZoom(Camera c, double dist) {
            try { return (Double) M_GET_MAX_ZOOM.invoke(c, dist); } catch (Throwable ignored) { return dist; }
        }
    }

    private static final class MouseAccess {
        static final boolean READY;
        private static final Field F_SMOOTH_X;
        private static final Field F_SMOOTH_Y;
        private static final Field F_ACC_DX;
        private static final Field F_ACC_DY;
        private static final Field F_LAST_TIME;

        static {
            Field sx = null, sy = null, dx = null, dy = null, lt = null;
            boolean ok = false;
            try {
                sx = ObfuscationReflectionHelper.findField(MouseHandler.class, "f_91514_");
                sy = ObfuscationReflectionHelper.findField(MouseHandler.class, "f_91515_");
                dx = ObfuscationReflectionHelper.findField(MouseHandler.class, "f_91516_");
                dy = ObfuscationReflectionHelper.findField(MouseHandler.class, "f_91517_");
                lt = ObfuscationReflectionHelper.findField(MouseHandler.class, "f_91519_");
                ok = true;
            } catch (Throwable ignored) {
                ok = false;
            }
            F_SMOOTH_X = sx;
            F_SMOOTH_Y = sy;
            F_ACC_DX = dx;
            F_ACC_DY = dy;
            F_LAST_TIME = lt;
            READY = ok;
        }

        static void setLastMouseEventTime(MouseHandler m, double t) {
            try { F_LAST_TIME.setDouble(m, t); } catch (Throwable ignored) {}
        }
        static double getAndResetDX(MouseHandler m) {
            try {
                double v = F_ACC_DX.getDouble(m);
                F_ACC_DX.setDouble(m, 0.0D);
                return v;
            } catch (Throwable ignored) {
                return 0.0D;
            }
        }
        static double getAndResetDY(MouseHandler m) {
            try {
                double v = F_ACC_DY.getDouble(m);
                F_ACC_DY.setDouble(m, 0.0D);
                return v;
            } catch (Throwable ignored) {
                return 0.0D;
            }
        }
        static void resetSmooth(MouseHandler m) {
            try {
                ((SmoothDouble) F_SMOOTH_X.get(m)).reset();
                ((SmoothDouble) F_SMOOTH_Y.get(m)).reset();
            } catch (Throwable ignored) {}
        }
    }
}
