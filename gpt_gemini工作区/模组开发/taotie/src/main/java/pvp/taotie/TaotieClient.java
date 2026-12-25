package pvp.taotie;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.resources.ResourceLocation;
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

    private static final ResourceLocation[] CLAW_ICONS = {
        new ResourceLocation(TaotieMod.MOD_ID, "textures/gui/skills/rending_dash.png"),
        new ResourceLocation(TaotieMod.MOD_ID, "textures/gui/skills/claw_waves.png"),
        new ResourceLocation(TaotieMod.MOD_ID, "textures/gui/skills/inferno_flurry.png")
    };

    private static final int[] CLAW_TOTAL_CDS = {
        ClawSkills.TOTAL_CD_Z,
        ClawSkills.TOTAL_CD_X,
        ClawSkills.TOTAL_CD_C
    };

    @Mod.EventBusSubscriber(modid = TaotieMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBusEvents {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent e) {
            for (KeyMapping km : CLAW_KEYS) e.register(km);
        }

        @SubscribeEvent
        public static void registerOverlays(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("taotie_hud", (gui, g, pt, w, h) -> renderHud(g, pt, w, h));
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

    private static String shortKeyLabel(KeyMapping key) {
        String s = key.getTranslatedKeyMessage().getString();
        if (s == null || s.isEmpty()) return "?";
        if (s.length() <= 3) return s.toUpperCase();
        if (s.contains("Button ")) return "M" + s.replaceAll("[^0-9]", "");
        return s.substring(0, 3).toUpperCase();
    }

    private static void renderHud(GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.player == null || mc.options.hideGui) return;

        // 右下角显示饕餮吞噬层数与炼狱爪 Z/X/C 技能图标槽
        int slotSize = 24;
        int gap = 5;
        int step = slotSize + gap;
        int rowW = slotSize * 3 + gap * 2;
        String title = "魔武饕餮 · 吞噬 " + stacks + "/" + TaotieStats.MAX_DEVOUR_STACKS;
        int panelW = Math.max(rowW, mc.font.width(title)) + 10;
        int baseX = width - panelW - 8;
        int baseY = height - 48;

        g.fill(baseX, baseY, baseX + panelW, baseY + 42, 0x9914060A);
        g.fill(baseX, baseY, baseX + panelW, baseY + 1, 0xB0C93B3B);
        g.drawString(mc.font, title, baseX + 5, baseY + 3, 0xFFFF6666, true);

        boolean clawHeld = mc.player.getMainHandItem().getItem() instanceof InfernoClawItem;
        int slotsX = baseX + (panelW - rowW) / 2;
        int slotsY = baseY + 14;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        for (int i = 0; i < 3; i++) {
            int x = slotsX + i * step;
            int y = slotsY;
            int rem = clawCds[i];
            int tot = Math.max(1, CLAW_TOTAL_CDS[i]);
            int border = (rem == 0 && clawHeld) ? 0xFFE5534B : (rem == 0 ? 0xAA9E5A5A : 0x88525866);

            g.fill(x, y, x + slotSize, y + slotSize, 0xCC12090D);
            g.fill(x, y, x + slotSize, y + 1, border);
            g.fill(x, y + slotSize - 1, x + slotSize, y + slotSize, border);
            g.fill(x, y, x + 1, y + slotSize, border);
            g.fill(x + slotSize - 1, y, x + slotSize, y + slotSize, border);

            g.blit(CLAW_ICONS[i], x + 2, y + 2, 0, 0, 20, 20, 20, 20);

            if (!clawHeld && rem == 0) {
                g.fill(x + 1, y + 1, x + slotSize - 1, y + slotSize - 1, 0x55000000);
            }
            if (rem > 0) {
                float ratio = Math.min(1.0F, Math.max(0.0F, (rem - partialTick) / (float) tot));
                int maskH = Math.max(1, (int) Math.ceil((slotSize - 2) * ratio));
                g.fill(x + 1, y + slotSize - 1 - maskH, x + slotSize - 1, y + slotSize - 1, 0xB8000000);
                String cdText = rem >= 20
                    ? String.valueOf((int) Math.ceil(rem / 20.0))
                    : String.format("%.1f", rem / 20.0F);
                int tw = mc.font.width(cdText);
                g.drawString(mc.font, cdText, x + (slotSize - tw) / 2, y + 8, 0xFFFFFFFF, true);
            }

            String keyLabel = shortKeyLabel(CLAW_KEYS[i]);
            int kw = mc.font.width(keyLabel);
            g.fill(x + slotSize - kw - 3, y + slotSize - 9, x + slotSize - 1, y + slotSize - 1, 0xCC0B0D12);
            g.drawString(mc.font, keyLabel, x + slotSize - kw - 1, y + slotSize - 8,
                (rem == 0 && clawHeld) ? 0xFFFFFFFF : 0xFFB0B7C3, false);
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
