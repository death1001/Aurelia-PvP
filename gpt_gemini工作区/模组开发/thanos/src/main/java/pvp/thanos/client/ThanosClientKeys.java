package pvp.thanos.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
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

/** Context-sensitive Z/X/C; V/B/R stay on ClassSkills. Never consumes vanilla hotbar or swap inputs. */
public final class ThanosClientKeys {

    private static final IKeyConflictContext THANOS_CTX = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            ClientThanosState.Entry e = ClientThanosState.local();
            return e != null && e.transformed && !e.untransforming && !weaponOwnsExtraKeys();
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

    public static boolean weaponOwnsExtraKeys() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && pvp.thanos.ability.WeaponSkillRoute.owns(p);
    }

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
        if (entry == null || !entry.transformed || weaponOwnsExtraKeys()) return;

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
            header = "§a预知生效 " + sec + "s";
        } else {
            header = "§d灭霸宝石";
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
        private static boolean routeDeviceUse(Minecraft mc, boolean vanillaReachedOffhand) {
            LocalPlayer p = mc.player;
            if (p == null || p.isSpectator() || mc.screen != null || !mc.isWindowActive()) return false;
            InteractionHand hand = p.getMainHandItem().is(ThanosMod.MORPHER.get()) ? InteractionHand.MAIN_HAND
                    : (p.getMainHandItem().isEmpty() || vanillaReachedOffhand || p.isShiftKeyDown()) && p.getOffhandItem().is(ThanosMod.MORPHER.get()) ? InteractionHand.OFF_HAND : null;
            if (hand == null) return false;
            if (!useLatch) {
                useLatch = true;
                ModPackets.CHANNEL.sendToServer(new ThanosUntransformPacket(hand,
                        ClientThanosState.isTransformed(p.getUUID())));
            }
            return true;
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
        public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
            Minecraft mc = Minecraft.getInstance();
            if (event.isUseItem() && routeDeviceUse(mc, !event.isCanceled() && event.getHand() == InteractionHand.OFF_HAND)) {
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
                routeDeviceUse(mc, false);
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

            if (mc.screen != null || mc.isPaused() || !entry.transformed || entry.untransforming || weaponOwnsExtraKeys()) {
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

    }
}
