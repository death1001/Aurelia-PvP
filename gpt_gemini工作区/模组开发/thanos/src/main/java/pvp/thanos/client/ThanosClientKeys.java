package pvp.thanos.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import pvp.thanos.item.ThanosMorphStorage;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import pvp.thanos.ThanosMod;
import pvp.thanos.ability.SkillCooldowns;
import pvp.thanos.network.ModPackets;
import pvp.thanos.network.ThanosCastExtraPacket;
import pvp.thanos.network.ThanosUntransformPacket;

/**
 * 灭霸变身客户端专属键位、快捷栏锁定与第二排 3 格技能 HUD：
 *  - Z：现实宝石（20s CD）
 *  - X：六宝石射线（30s CD）
 *  - C：打响指（5 分钟 CD，使用后显著标记“已使用”）
 *  - 使用手中变身器：解除灭霸变身（1 秒还原过渡）
 *  - V / B / R 仍由 ClassSkillsAPI 职业技能栏原生处理，本 HUD 在其正上方绘制同风格第二排 3 格
 *  - 变身及过渡期间本地同步拦截 1~9 快捷栏数字键与 F 副手交换键，并给出动作栏提示 + 音效
 */
public final class ThanosClientKeys {

    private static final IKeyConflictContext THANOS_CTX = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            ClientThanosState.Entry e = ClientThanosState.local();
            return e != null && e.transformed;
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this;
        }
    };

    public static final KeyMapping KEY_REALITY = new KeyMapping(
            "key.thanos.reality", THANOS_CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.thanos");
    public static final KeyMapping KEY_BEAM = new KeyMapping(
            "key.thanos.beam", THANOS_CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.thanos");
    public static final KeyMapping KEY_SNAP = new KeyMapping(
            "key.thanos.snap", THANOS_CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.thanos");

    private static final ResourceLocation ICON_REALITY = ThanosMod.rl("textures/gui/reality_stone.png");
    private static final ResourceLocation ICON_BEAM    = ThanosMod.rl("textures/gui/six_beam.png");
    private static final ResourceLocation ICON_SNAP    = ThanosMod.rl("textures/gui/snap.png");

    private static long lastClientBlockedMs = 0L;

    private ThanosClientKeys() {}

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_REALITY);
        event.register(KEY_BEAM);
        event.register(KEY_SNAP);
    }

    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "thanos_extra_skills", HUD_OVERLAY);
    }

    public static void onClientWeaponBlocked() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;
        long nowMs = System.currentTimeMillis();
        if (nowMs - lastClientBlockedMs < 400L) return;
        lastClientBlockedMs = nowMs;
        p.displayClientMessage(Component.literal("§d宝石形态下无法使用外置武器"), true);
        p.playSound(ThanosMod.SOUND_BLOCKED.get(), 0.75F, 0.95F);
    }

    private static String shortKeyLabel(KeyMapping key) {
        String s = key.getTranslatedKeyMessage().getString();
        if (s == null || s.isEmpty()) return "?";
        if (s.length() <= 3) return s.toUpperCase();
        return s.substring(0, 3).toUpperCase();
    }

    private static final IGuiOverlay HUD_OVERLAY = (ForgeGui gui, GuiGraphics gg, float partialTick, int sw, int sh) -> {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || mc.options.hideGui) return;
        ClientThanosState.Entry entry = ClientThanosState.get(player.getUUID());
        if (entry == null || !entry.transformed) return;

        long now = player.level().getGameTime();
        Font font = mc.font;
        int slotSize = 24;
        int gap = 4;
        int step = slotSize + gap;
        // 紧贴在 ClassSkills 职业技能栏正上方（x 对齐 sw/2 + 98，y 抬高 42px）
        int baseX = sw / 2 + 98;
        int baseY = sh - 70;
        int accent = 0xFFD99BFF;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // 顶部标题与状态徽章（时间预知 / 解除快捷键提示）
        String header;
        if (entry.untransforming) {
            header = "§e解除过渡中...";
        } else if (entry.isTimeForesightActive(now)) {
            int sec = (int) Math.ceil((entry.timeBuffEndTick - now) / 20.0D);
            header = "§a预知生效 " + sec + "s §7[" + mc.options.keyUse.getTranslatedKeyMessage().getString() + "解]";
        } else {
            header = "§d灭霸宝石 §7[" + mc.options.keyUse.getTranslatedKeyMessage().getString() + "解]";
        }
        gg.drawString(font, header, baseX, baseY - 10, accent, true);

        ResourceLocation[] icons = {ICON_REALITY, ICON_BEAM, ICON_SNAP};
        KeyMapping[] keys = {KEY_REALITY, KEY_BEAM, KEY_SNAP};
        long[] cdEnds = {entry.realityCdEndTick, entry.beamCdEndTick, entry.snapCdEndTick};
        int[] cdTotals = {SkillCooldowns.REALITY_TICKS, SkillCooldowns.BEAM_TICKS, SkillCooldowns.SNAP_TICKS};
        int[] borders = {0xFFFF5E6E, 0xFFFFD45C, 0xFFFF9C38};

        for (int i = 0; i < 3; i++) {
            int x = baseX + i * step;
            int y = baseY;
            int rem = (int) Math.max(0L, cdEnds[i] - now);
            int tot = cdTotals[i];

            boolean activeGlow = (i == 1 && entry.beamActive) || (i == 2 && entry.snapWindup);
            int bg = activeGlow ? 0xE6382210 : 0xC8161222;
            int border = activeGlow ? 0xFFFFFFFF : (rem == 0 ? borders[i] : 0xFF6B6575);

            gg.fill(x, y, x + slotSize, y + slotSize, bg);
            gg.fill(x, y, x + slotSize, y + 1, border);
            gg.fill(x, y + slotSize - 1, x + slotSize, y + slotSize, border);
            gg.fill(x, y, x + 1, y + slotSize, border);
            gg.fill(x + slotSize - 1, y, x + slotSize, y + slotSize, border);

            gg.blit(icons[i], x + 4, y + 4, 0, 0, 16, 16, 16, 16);

            if (rem > 0) {
                float ratio = Math.min(1.0F, Math.max(0.0F, (rem - partialTick) / (float) tot));
                int maskH = Math.max(1, (int) Math.ceil((slotSize - 2) * ratio));
                gg.fill(x + 1, y + slotSize - 1 - maskH, x + slotSize - 1, y + slotSize - 1, 0xC4000000);

                String cdText;
                if (rem >= 1200) {
                    int totalSec = (rem + 19) / 20;
                    cdText = (totalSec / 60) + "m";
                } else if (rem >= 20) {
                    cdText = String.valueOf((rem + 19) / 20);
                } else {
                    cdText = String.format("%.1f", rem / 20.0D);
                }
                int tw = font.width(cdText);
                gg.drawString(font, cdText, x + (slotSize - tw) / 2, y + 7, 0xFFFFFFFF, true);

                // 打响指 5 分钟冷却时额外明显标出“已用”
                if (i == 2) {
                    gg.pose().pushPose();
                    gg.pose().translate(x + slotSize / 2.0F, y + 1, 0);
                    gg.pose().scale(0.65F, 0.65F, 1.0F);
                    gg.drawCenteredString(font, "§6已用", 0, 0, 0xFFFFB84D);
                    gg.pose().popPose();
                }
            }

            String kl = shortKeyLabel(keys[i]);
            int kw = font.width(kl);
            gg.fill(x + slotSize - kw - 3, y + slotSize - 9, x + slotSize - 1, y + slotSize - 1, 0xCC0B0D12);
            gg.drawString(font, kl, x + slotSize - kw - 1, y + slotSize - 8, 0xFFFFFFFF, false);
        }
    };

    @Mod.EventBusSubscriber(modid = ThanosMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ForgeEvents {

        private static LocalPlayer lastPlayer;
        private static boolean useLatch;
        private static boolean routeDeviceUse(Minecraft mc) {
            LocalPlayer p = mc.player;
            if (p == null || p.isSpectator() || mc.screen != null || !mc.isWindowActive()) return false;
            InteractionHand hand = p.getMainHandItem().is(ThanosMod.MORPHER.get()) ? InteractionHand.MAIN_HAND
                    : p.getOffhandItem().is(ThanosMod.MORPHER.get()) ? InteractionHand.OFF_HAND : null;
            if (hand == null) return false;
            if (!useLatch) {
                useLatch = true;
                ModPackets.CHANNEL.sendToServer(new ThanosUntransformPacket(hand,
                        ThanosMorphStorage.isSessionMorpher(p.getItemInHand(hand))));
            }
            return true;
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
        public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
            Minecraft mc = Minecraft.getInstance();
            if (event.isUseItem() && routeDeviceUse(mc)) {
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (lastPlayer != p) { lastPlayer = p; useLatch = false; }
            if (p == null) return;
            if (!mc.options.keyUse.isDown()) useLatch = false;
            else if (!useLatch) {
                // Epic Fight may consume vanilla Use before the interaction event is fired.
                routeDeviceUse(mc);
                // Switching to the device while already holding Use is not a fresh press.
                useLatch = true;
            }

            ClientThanosState.Entry entry = ClientThanosState.get(p.getUUID());
            if (entry == null || (!entry.transformed && !entry.untransforming)) {
                while (KEY_REALITY.consumeClick()) {}
                while (KEY_BEAM.consumeClick()) {}
                while (KEY_SNAP.consumeClick()) {}
                return;
            }

            // 1. 强锁定本地选中槽位 + 吞掉 1~9 数字键与 F 副手交换键
            if (entry.lockedSlot >= 0) {
                boolean triedSwitch = false;
                for (int i = 0; i < mc.options.keyHotbarSlots.length; i++) {
                    while (mc.options.keyHotbarSlots[i].consumeClick()) {
                        if (i != entry.lockedSlot) triedSwitch = true;
                    }
                }
                while (mc.options.keySwapOffhand.consumeClick()) {
                    triedSwitch = true;
                }
                if (p.getInventory().selected != entry.lockedSlot) {
                    p.getInventory().selected = entry.lockedSlot;
                    triedSwitch = true;
                }
                if (triedSwitch && mc.screen == null) {
                    onClientWeaponBlocked();
                }
            }

            if (mc.screen != null || mc.isPaused() || !entry.transformed || entry.untransforming) {
                while (KEY_REALITY.consumeClick()) {}
                while (KEY_BEAM.consumeClick()) {}
                while (KEY_SNAP.consumeClick()) {}
                return;
            }

            // 2. 派发第二排 3 键技能
            while (KEY_REALITY.consumeClick()) {
                ModPackets.CHANNEL.sendToServer(new ThanosCastExtraPacket(ThanosCastExtraPacket.SLOT_REALITY));
            }
            while (KEY_BEAM.consumeClick()) {
                ModPackets.CHANNEL.sendToServer(new ThanosCastExtraPacket(ThanosCastExtraPacket.SLOT_BEAM));
            }
            while (KEY_SNAP.consumeClick()) {
                ModPackets.CHANNEL.sendToServer(new ThanosCastExtraPacket(ThanosCastExtraPacket.SLOT_SNAP));
            }
        }

        @SubscribeEvent
        public static void onKeyInput(InputEvent.Key event) {
            if (event.getAction() != InputConstants.PRESS) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) return;
            ClientThanosState.Entry entry = ClientThanosState.get(mc.player.getUUID());
            if (entry == null || (!entry.transformed && !entry.untransforming)) return;

            int key = event.getKey();
            if (key == mc.options.keySwapOffhand.getKey().getValue()) {
                onClientWeaponBlocked();
                return;
            }
            for (int i = 0; i < mc.options.keyHotbarSlots.length; i++) {
                if (i != entry.lockedSlot && key == mc.options.keyHotbarSlots[i].getKey().getValue()) {
                    onClientWeaponBlocked();
                    return;
                }
            }
        }
    }
}
