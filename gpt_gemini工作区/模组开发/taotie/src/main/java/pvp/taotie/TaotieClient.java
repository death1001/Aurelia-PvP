package pvp.taotie;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * 魔武饕餮客户端交互：
 * - 炼狱爪武器技能键 Z / X / C（仅手持炼狱爪且已变身时激活，与其它武器零按键冲突）
 * - 按住右键吞噬自制模组武器状态同步
 * - 简洁 HUD：显示吞噬层数、吞噬进度条与炼狱爪 Z/X/C 冷却（后续 GPT 可美化贴图图标）
 */
@Mod.EventBusSubscriber(modid = TaotieMod.MOD_ID, value = Dist.CLIENT)
public final class TaotieClient {
    private TaotieClient() {}

    private static boolean active = false;
    private static int stacks = 0;
    private static int devourTicks = 0;
    private static final int[] clawCds = new int[3];
    private static boolean lastDevourHolding = false;

    private static boolean holdingClawAndActive() {
        Minecraft mc = Minecraft.getInstance();
        return mc.screen == null && mc.player != null && active
            && mc.player.getMainHandItem().getItem() instanceof InfernoClawItem;
    }

    private static final IKeyConflictContext CLAW_CTX = new IKeyConflictContext() {
        @Override public boolean isActive() { return holdingClawAndActive(); }
        @Override public boolean conflicts(IKeyConflictContext other) {
            return other == this || other == KeyConflictContext.IN_GAME;
        }
    };

    private static final KeyMapping[] CLAW_KEYS = {
        new KeyMapping("key.taotie.claw_z", CLAW_CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.taotie"),
        new KeyMapping("key.taotie.claw_x", CLAW_CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.taotie"),
        new KeyMapping("key.taotie.claw_c", CLAW_CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.taotie")
    };

    @Mod.EventBusSubscriber(modid = TaotieMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBusEvents {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent e) {
            for (KeyMapping km : CLAW_KEYS) e.register(km);
        }

        @SubscribeEvent
        public static void registerOverlays(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("taotie_hud", (gui, g, pt, w, h) -> renderHud(g, w, h));
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
            // TODO [GPT ART]: 后续可替换为自定义 3D 剑气波渲染器
            e.registerEntityRenderer(TaotieMod.CLAW_WAVE.get(), NoopRenderer::new);
        }
    }

    public static void onHudSync(TaotieNet.HudSyncS2C msg) {
        active = msg.active();
        stacks = msg.stacks();
        devourTicks = msg.devourTicks();
        clawCds[0] = msg.cdZ();
        clawCds[1] = msg.cdX();
        clawCds[2] = msg.cdC();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        // 1. 轮询炼狱爪 Z/X/C 按键
        boolean canCastClaw = holdingClawAndActive();
        for (int i = 0; i < CLAW_KEYS.length; i++) {
            boolean pressed = false;
            while (CLAW_KEYS[i].consumeClick()) pressed = true;
            if (pressed && canCastClaw) {
                TaotieNet.BUS.sendToServer(new TaotieNet.ClawCastC2S(i + 1));
            }
        }

        // 2. 监听按住右键吞噬自制模组武器
        boolean holdingNow = active
            && mc.screen == null
            && mc.options.keyUse.isDown()
            && TaotieManager.isDevourableCustomWeapon(mc.player.getMainHandItem());
        if (holdingNow != lastDevourHolding) {
            lastDevourHolding = holdingNow;
            TaotieNet.BUS.sendToServer(new TaotieNet.DevourHoldC2S(holdingNow));
        }

        // 3. 本地平滑倒计时
        if (!mc.isPaused()) {
            for (int i = 0; i < clawCds.length; i++) {
                if (clawCds[i] > 0) clawCds[i]--;
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        active = false;
        stacks = 0;
        devourTicks = 0;
        lastDevourHolding = false;
        clawCds[0] = clawCds[1] = clawCds[2] = 0;
    }

    private static void renderHud(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.player == null || mc.options.hideGui) return;

        // 右下角显示饕餮吞噬层数与炼狱爪 Z/X/C 冷却
        int baseX = width - 132;
        int baseY = height - 66;
        g.fill(baseX - 4, baseY - 4, width - 8, height - 10, 0x8814060A);
        g.drawString(mc.font, "魔武饕餮 · 吞噬 " + stacks + "/" + TaotieStats.MAX_DEVOUR_STACKS, baseX, baseY, 0xFFFF5555, true);

        String[] labels = { "[Z] 裂爪", "[X] 贯空", "[C] 乱舞" };
        for (int i = 0; i < 3; i++) {
            int y = baseY + 14 + i * 12;
            String cdText = clawCds[i] > 0 ? String.format("%.1fs", clawCds[i] / 20.0F) : "就绪";
            int color = clawCds[i] > 0 ? 0xFFAAAAAA : 0xFF55FFAA;
            g.drawString(mc.font, labels[i] + ": " + cdText, baseX, y, color, true);
        }

        // 屏幕中央下方显示吞噬引导进度条
        if (devourTicks > 0) {
            int barW = 110;
            int barH = 6;
            int bx = (width - barW) / 2;
            int by = height / 2 + 24;
            float ratio = Math.min(1.0F, devourTicks / (float) TaotieStats.DEVOUR_CHANNEL_TICKS);
            g.fill(bx - 1, by - 1, bx + barW + 1, by + barH + 1, 0xCC000000);
            g.fill(bx, by, bx + (int) (barW * ratio), by + barH, 0xFFD91E36);
            g.drawCenteredString(mc.font, "正在吞噬魔兵...", width / 2, by - 11, 0xFFFF7788);
        }
    }
}
