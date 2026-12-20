package pvp.starbolt.client;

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
import pvp.starbolt.CrossbowHand;
import pvp.starbolt.HoldInput;
import pvp.starbolt.StarboltMod;
import pvp.starbolt.StarboltNet;

/**
 * Client keybinds and Epic Fight combat/vanilla dual-mode attack input bridge.
 * Left-click hold fires rapid soft-homing bolts without triggering Epic Fight melee punches
 * or vanilla block breaking. Z/X/C trigger weapon skills only while holding Starbolt Repeater.
 */
@Mod.EventBusSubscriber(modid = StarboltMod.ID, value = Dist.CLIENT)
public final class StarboltKeys {
    private static final String CATEGORY = "key.categories.starbolt";
    public static final String[] NAMES = {"slide", "tether", "overdrive"};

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

    private static final HoldInput HOLD = new HoldInput();
    private static boolean scanDown;
    private static long clientTicks;
    private static ClientLevel lastLevel;

    private StarboltKeys() {}

    private static KeyMapping key(int idx, int code) {
        return new KeyMapping("key.starbolt." + NAMES[idx], CONTEXT, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null
            && mc.screen == null
            && mc.isWindowActive()
            && !mc.isPaused()
            && mc.player != null
            && !mc.player.isUsingItem()
            && CrossbowHand.active(mc.player);
    }

    @Mod.EventBusSubscriber(modid = StarboltMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent e) {
            for (KeyMapping k : KEYS) e.register(k);
        }

        @SubscribeEvent
        public static void registerHud(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("starbolt_hud", (gui, graphics, partial, w, h) -> StarboltHud.draw(graphics, w, h));
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(StarboltMod.STARBOLT_ARROW.get(), StarboltArrowRenderer::new);
        }
    }

    private static void emitHold(boolean canFire, boolean down) {
        int action = HOLD.sample(canFire, down, clientTicks);
        if (action != HoldInput.NONE && Minecraft.getInstance().getConnection() != null) {
            StarboltNet.NET.sendToServer(new StarboltNet.C2SHoldPacket(action == HoldInput.START_OR_REFRESH));
        }
    }

    private static boolean physicalAttackDown(Minecraft mc) {
        KeyMapping bind = mc.options.keyAttack;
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
        if (k.getType() == InputConstants.Type.SCANCODE) {
            return scanDown;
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
                StarboltNet.NET.sendToServer(new StarboltNet.C2SSkillPacket((byte) (i + 1), fwd, strafe));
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
        if (matches(mc.options.keyAttack, key)) {
            if (e.getAction() != GLFW.GLFW_REPEAT) {
                emitHold(here, e.getAction() == GLFW.GLFW_PRESS);
            }
            if (here && e.getAction() == GLFW.GLFW_PRESS) {
                // Upstream of both vanilla and Epic Fight 20.14.17 attack queues.
                e.setCanceled(true);
                return;
            }
        }
        dispatchSkill(key, e.getAction());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyboard(InputEvent.Key e) {
        Minecraft mc = Minecraft.getInstance();
        InputConstants.Key key = InputConstants.getKey(e.getKey(), e.getScanCode());
        if (matches(mc.options.keyAttack, key)) {
            scanDown = e.getAction() != GLFW.GLFW_RELEASE;
            if (active() && scanDown) {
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
            }
            if (e.getAction() != GLFW.GLFW_REPEAT) {
                emitHold(active(), scanDown);
            }
            if (active()) return;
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
            lastLevel = mc.level;
            HOLD.reset();
            scanDown = false;
            StarboltVfxRenderer.clear();
        }
        for (KeyMapping k : KEYS) {
            while (k.consumeClick()) {}
        }
        if (lastLevel == null) return;
        emitHold(active(), physicalAttackDown(mc));
        if (!mc.isPaused()) {
            StarboltHud.tick();
            StarboltVfxRenderer.tick();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        lastLevel = null;
        HOLD.reset();
        scanDown = false;
        StarboltHud.clear();
        StarboltVfxRenderer.clear();
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        if (!e.getItemStack().is(StarboltMod.STARBOLT_CROSSBOW.get())) return;
        for (int i = 0; i < 3; i++) {
            e.getToolTip().add(Component.literal("[").withStyle(ChatFormatting.AQUA)
                .append(KEYS[i].getTranslatedKeyMessage())
                .append("] ")
                .append(Component.translatable("skill.starbolt." + NAMES[i]).withStyle(ChatFormatting.WHITE)));
        }
    }
}
