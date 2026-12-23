package pvp.captainamerica.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import pvp.captainamerica.CaptainAmericaMod;
import pvp.captainamerica.network.ModPackets;
import pvp.captainamerica.network.ShieldSkillPacket;

/**
 * 振金盾牌 Z/X/C 技能键（仅变身后手持盾牌时激活，与 EpicFight 武器输入共存）：
 * 客户端按键只发包，冷却与效果全部由服务端裁定。
 */
@Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID, value = Dist.CLIENT)
public final class ShieldKeys {
    public static final String[] NAMES = {"throw", "wall", "bounce"};
    public static final int[] COOLDOWN_SECONDS = {30, 14, 18};
    private static final ResourceLocation[] ICONS = {
            CaptainAmericaMod.rl("textures/gui/shield_throw.png"),
            CaptainAmericaMod.rl("textures/gui/shield_wall.png"),
            CaptainAmericaMod.rl("textures/gui/shield_bounce.png")
    };
    private static final int[] CLIENT_CD = new int[3];

    private static final IKeyConflictContext CTX = new IKeyConflictContext() {
        @Override public boolean isActive() { return usable(); }
        @Override public boolean conflicts(IKeyConflictContext other) {
            return other == this || other == KeyConflictContext.IN_GAME;
        }
    };

    public static final KeyMapping[] KEYS = {
        new KeyMapping("key.captainamerica.throw", CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z,
                "key.categories.captainamerica.shield"),
        new KeyMapping("key.captainamerica.wall", CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X,
                "key.categories.captainamerica.shield"),
        new KeyMapping("key.captainamerica.bounce", CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C,
                "key.categories.captainamerica.shield")
    };

    private ShieldKeys() {}

    public static boolean usable() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.screen == null && mc.player != null
                && ClientAbilityState.localTransformed()
                && mc.player.getMainHandItem().is(CaptainAmericaMod.SHIELD.get());
    }

    @Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Reg {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            for (KeyMapping k : KEYS) e.register(k);
        }
        @SubscribeEvent
        public static void hud(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("captainamerica_shield_hud",
                    (gui, g, pt, w, h) -> draw(g, w, h));
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        boolean allowed = usable();
        for (int i = 0; i < 3; i++) {
            boolean pressed = false;
            while (KEYS[i].consumeClick()) pressed = true;
            if (pressed && allowed) {
                ModPackets.CHANNEL.sendToServer(new ShieldSkillPacket(i + 1));
                // 不在此预设满冷却，等服务端 ShieldCooldownPacket 同步真实剩余冷却
            }
            if (CLIENT_CD[i] > 0) CLIENT_CD[i]--;
        }
    }

    /** 由服务端 ShieldCooldownPacket 同步真实剩余冷却（秒）。 */
    public static void setCooldowns(int throwSec, int wallSec, int bounceSec) {
        CLIENT_CD[0] = Math.max(0, throwSec) * 20;
        CLIENT_CD[1] = Math.max(0, wallSec) * 20;
        CLIENT_CD[2] = Math.max(0, bounceSec) * 20;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        for (int i = 0; i < 3; i++) CLIENT_CD[i] = 0;
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        if (!e.getItemStack().is(CaptainAmericaMod.SHIELD.get())) return;
        e.getToolTip().add(Component.literal("§6[Z] 回旋飞盾  [X] 壁垒护盾  [C] 振金弹跳")
                .withStyle(ChatFormatting.GOLD));
    }

    private static void draw(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !usable()) return;
        int x = w - 90, y = h - 42;
        for (int i = 0; i < 3; i++, x += 28) {
            boolean cd = CLIENT_CD[i] > 0;
            int border = cd ? 0xFF556070 : 0xFF3B82D6;
            g.fill(x - 1, y - 1, x + 23, y + 23, border);
            g.blit(ICONS[i], x, y, 0, 0, 22, 22, 22, 22);
            if (cd) {
                int total = COOLDOWN_SECONDS[i] * 20;
                int maskH = Math.min(22, Math.max(1, (int) Math.ceil(22.0 * CLIENT_CD[i] / total)));
                g.fill(x, y + (22 - maskH), x + 22, y + 22, 0xAA0A101C);
                g.drawCenteredString(mc.font, "" + ((CLIENT_CD[i] + 19) / 20), x + 11, y + 7, 0xFFFFEE88);
            }
            g.drawCenteredString(mc.font, KEYS[i].getTranslatedKeyMessage().getString(), x + 11, y + 24, 0xFFE6F0FF);
        }
    }
}
