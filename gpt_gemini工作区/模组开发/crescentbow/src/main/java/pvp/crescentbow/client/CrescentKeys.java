package pvp.crescentbow.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import pvp.crescentbow.BowHand;
import pvp.crescentbow.CrescentBowMod;
import pvp.crescentbow.CrescentNet;
import pvp.crescentbow.HoldInput;

/**
 * Client keybinds and Epic Fight / Vanilla dual-mode input bridge.
 * Left-click fires Flowing Cloud fan repel shot without triggering Epic Fight punches.
 * Right-click draw is started from CrescentBowItem.use() (preserving interactive blocks)
 * and kept alive / released cleanly via physical keyUse tracking.
 */
@Mod.EventBusSubscriber(modid = CrescentBowMod.ID, value = Dist.CLIENT)
public final class CrescentKeys {
    private static final String CATEGORY = "key.categories.crescentbow";
    public static final String[] NAMES = {"leap", "ricochet", "starfall"};

    private static final IKeyConflictContext CONTEXT = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return active();
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this || other == KeyConflictContext.IN_GAME;
        }
    };

    public static final KeyMapping[] KEYS = {
        key(0, GLFW.GLFW_KEY_Z),
        key(1, GLFW.GLFW_KEY_X),
        key(2, GLFW.GLFW_KEY_C)
    };

    private static final HoldInput DRAW_HOLD = new HoldInput();
    private static boolean drawArmed;
    private static long clientTicks;
    private static ClientLevel lastLevel;

    private CrescentKeys() {}

    private static KeyMapping key(int idx, int code) {
        return new KeyMapping("key.crescentbow." + NAMES[idx], CONTEXT, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null
            && mc.screen == null
            && mc.isWindowActive()
            && !mc.isPaused()
            && mc.player != null
            && !mc.player.isUsingItem()
            && BowHand.active(mc.player);
    }

    /** Called by CrescentBowItem.use() on client when right-click did not interact with a block. */
    public static void beginDraw() {
        if (!active()) return;
        if(!drawArmed) CrescentHud.begin();
        drawArmed = true;
        emitDraw(true, true);
    }

    @Mod.EventBusSubscriber(modid = CrescentBowMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent e) {
            for (KeyMapping k : KEYS) e.register(k);
        }

        @SubscribeEvent
        public static void registerHud(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("crescentbow_hud", (gui, graphics, partial, w, h) -> CrescentHud.draw(graphics, w, h));
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(CrescentBowMod.CRESCENT_ARROW.get(), CrescentArrowRenderer::new);
        }
    }

    private static void emitDraw(boolean canHold, boolean down) {
        int action = DRAW_HOLD.sample(canHold, down, clientTicks);
        if (action == HoldInput.STOP) {
            CrescentHud.stop();
            drawArmed = false;
        }
        if (action != HoldInput.NONE && Minecraft.getInstance().getConnection() != null) {
            CrescentNet.NET.sendToServer(new CrescentNet.C2SDrawPacket(action == HoldInput.START_OR_REFRESH, !canHold));
        }
    }

    private static boolean physicalKeyDown(Minecraft mc, KeyMapping bind) {
        InputConstants.Key k = bind.getKey();
        int val = k.getValue();
        if (bind.isUnbound() || !bind.getKeyModifier().isActive(bind.getKeyConflictContext())) {
            return false;
        }
        long win = mc.getWindow().getWindow();
        if (k.getType() == InputConstants.Type.MOUSE) {
            return val >= 0 && val <= GLFW.GLFW_MOUSE_BUTTON_LAST
                && GLFW.glfwGetMouseButton(win, val) == GLFW.GLFW_PRESS;
        }
        return val >= GLFW.GLFW_KEY_SPACE && val <= GLFW.GLFW_KEY_LAST && InputConstants.isKeyDown(win, val);
    }

    private static boolean matches(KeyMapping k, InputConstants.Key physical) {
        return !k.isUnbound()
            && k.getKey().equals(physical)
            && k.getKeyModifier().isActive(k.getKeyConflictContext());
    }

    private static void dispatchSkill(InputConstants.Key key, int action) {
        if (action != GLFW.GLFW_PRESS || !active()) return;
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < 3; i++) {
            if (matches(KEYS[i], key)) {
                byte fwd = 0;
                byte strafe = 0;
                if (i == 0) {
                    if (mc.options.keyUp.isDown()) fwd += 1;
                    if (mc.options.keyDown.isDown()) fwd -= 1;
                    if (mc.options.keyLeft.isDown()) strafe += 1;
                    if (mc.options.keyRight.isDown()) strafe -= 1;
                }
                CrescentNet.NET.sendToServer(new CrescentNet.C2SSkillPacket((byte) (i + 1), fwd, strafe));
                return;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMousePre(InputEvent.MouseButton.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        int btn = e.getButton();
        if (btn < 0) return;
        InputConstants.Key key = InputConstants.Type.MOUSE.getOrCreate(btn);
        boolean here = active();

        if (matches(mc.options.keyAttack, key) && here) {
            if (e.getAction() == GLFW.GLFW_PRESS && mc.getConnection() != null) {
                CrescentNet.NET.sendToServer(new CrescentNet.C2SAttackPacket());
            }
            if (e.getAction() == GLFW.GLFW_PRESS) {
                e.setCanceled(true);
                return;
            }
        }
        if (matches(mc.options.keyUse, key) && drawArmed && e.getAction() == GLFW.GLFW_RELEASE) {
            emitDraw(here, false);
        }
        dispatchSkill(key, e.getAction());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyboard(InputEvent.Key e) {
        Minecraft mc = Minecraft.getInstance();
        InputConstants.Key key = InputConstants.getKey(e.getKey(), e.getScanCode());
        boolean here = active();

        if (matches(mc.options.keyAttack, key) && here) {
            if (e.getAction() == GLFW.GLFW_PRESS) {
                for (KeyMapping mapping : mc.options.keyMappings) {
                    String name = mapping.getName();
                    if ((mapping == mc.options.keyAttack
                        || name.equals("key.epicfight.attack")
                        || name.equals("key.epicfight.weapon_innate_skill"))
                        && matches(mapping, key)) {
                        while (mapping.consumeClick()) {}
                        mapping.setDown(false);
                    }
                }
                if (mc.getConnection() != null) {
                    CrescentNet.NET.sendToServer(new CrescentNet.C2SAttackPacket());
                }
            }
            return;
        }
        if (matches(mc.options.keyUse, key) && drawArmed && e.getAction() == GLFW.GLFW_RELEASE) {
            emitDraw(here, false);
        }
        dispatchSkill(key, e.getAction());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onInteractionTriggered(InputEvent.InteractionKeyMappingTriggered e) {
        if (e.isAttack() && active()) {
            e.setCanceled(true);
            e.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        clientTicks++;
        if (mc.level != lastLevel) {
            CrescentHud.clear();
            MoonFx.clear();
            lastLevel = mc.level;
            DRAW_HOLD.reset();
            drawArmed = false;
        }
        for (KeyMapping k : KEYS) {
            while (k.consumeClick()) {}
        }
        if (lastLevel == null) return;
        if (drawArmed) {
            emitDraw(active(), physicalKeyDown(mc, mc.options.keyUse));
        }
        if (!mc.isPaused()) {
            CrescentHud.tick();
            MoonFx.tick();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        MoonFx.clear();
        lastLevel = null;
        DRAW_HOLD.reset();
        drawArmed = false;
        CrescentHud.clear();
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        if (!e.getItemStack().is(CrescentBowMod.CRESCENT_BOW.get())) return;
        for (int i = 0; i < 3; i++) {
            e.getToolTip().add(Component.literal("[").withStyle(ChatFormatting.GOLD)
                .append(KEYS[i].getTranslatedKeyMessage())
                .append("] ")
                .append(Component.translatable("skill.crescentbow." + NAMES[i]).withStyle(ChatFormatting.WHITE)));
        }
    }
}
