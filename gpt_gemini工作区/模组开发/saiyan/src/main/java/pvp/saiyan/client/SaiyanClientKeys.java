package pvp.saiyan.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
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
import pvp.saiyan.SaiyanForm;
import pvp.saiyan.SaiyanMod;
import pvp.saiyan.SaiyanSkillId;
import pvp.saiyan.item.SaiyanMorpherItem;
import pvp.saiyan.network.ModPackets;
import pvp.saiyan.network.SaiyanActionRequestPacket;

/**
 * 赛亚人客户端输入系统与第二排 Z/X/C 技能栏 HUD：
 *  - V / B / R 由 ClassSkillsAPI 职业栏原生管理
 *  - Z / X / C 使用形态作用域 IKeyConflictContext，仅变身期间激活，与其它模组零冲突，在职业栏正上方绘制同风格第二排
 *  - Ctrl + 右键切换变身器「变身/解除」模式（不触发使用）
 *  - 双击空格（300ms / 6t 窗口）触发限时飞行，同步按住上升状态
 *  - 变身期间左键触发赛亚人三连击（兼容普通模式与 Epic Fight 战斗模式）
 */
@Mod.EventBusSubscriber(modid = SaiyanMod.MODID, value = Dist.CLIENT)
public final class SaiyanClientKeys {
    private static final long DOUBLE_TAP_MS = 300L;

    private static final IKeyConflictContext SAIYAN_CTX = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            ClientSaiyanState.Entry e = ClientSaiyanState.local();
            return e != null && e.isTransformed();
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this;
        }
    };

    public static final KeyMapping KEY_Z = new KeyMapping(
            "key.saiyan.slot_z", SAIYAN_CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.saiyan");
    public static final KeyMapping KEY_X = new KeyMapping(
            "key.saiyan.slot_x", SAIYAN_CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.saiyan");
    public static final KeyMapping KEY_C = new KeyMapping(
            "key.saiyan.slot_c", SAIYAN_CTX, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.saiyan");

    private static long lastJumpPressMs = -1L;
    private static boolean attackHeld;
    private static int lastSwingTick = -1;

    private static void requestCombo(LocalPlayer player) {
        if (lastSwingTick == player.tickCount) return;
        lastSwingTick = player.tickCount;
        ModPackets.CHANNEL.sendToServer(new SaiyanActionRequestPacket(
                SaiyanActionRequestPacket.TYPE_COMBO_SWING, 0));
    }

    private static boolean barrageKeyHeld = false;

    private SaiyanClientKeys() {}

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_Z);
        event.register(KEY_X);
        event.register(KEY_C);
    }

    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "saiyan_extra_skills", EXTRA_SKILLS_OVERLAY);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "saiyan_rage_bar", SaiyanRageHud.OVERLAY);
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientSaiyanState.clear();
        SaiyanVfxRenderer.clear();
        attackHeld = false;
        lastSwingTick = -1;
        barrageKeyHeld = false;
        lastJumpPressMs = -1L;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null) return;

        ClientSaiyanState.Entry e = ClientSaiyanState.local();
        if (e == null || !e.isTransformed()) return;

        // 战斗模组可能消费原版空挥事件，按键上升沿补发一次。
        boolean down = mc.options.keyAttack.isDown();
        if (down && !attackHeld && !player.isUsingItem() && (mc.hitResult == null
                || mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.MISS)) requestCombo(player);
        attackHeld = down;

        while (KEY_Z.consumeClick()) {
            ModPackets.CHANNEL.sendToServer(new SaiyanActionRequestPacket(SaiyanActionRequestPacket.TYPE_CAST_EXTRA_SLOT, 3));
        }
        while (KEY_X.consumeClick()) {
            ModPackets.CHANNEL.sendToServer(new SaiyanActionRequestPacket(SaiyanActionRequestPacket.TYPE_CAST_EXTRA_SLOT, 4));
        }
        while (KEY_C.consumeClick()) {
            ModPackets.CHANNEL.sendToServer(new SaiyanActionRequestPacket(SaiyanActionRequestPacket.TYPE_CAST_EXTRA_SLOT, 5));
        }

        // 实时同步基础 B / 超一 V 连射按住状态
        KeyMapping barrageKey = e.form == SaiyanForm.BASE ? pvp.classskills.ClassSkillsClient.KEY_SLOT_2
                : (e.form == SaiyanForm.SSJ1 ? pvp.classskills.ClassSkillsClient.KEY_SLOT_1 : null);
        boolean downNow = barrageKey != null && barrageKey.isDown();
        if (downNow != barrageKeyHeld) {
            barrageKeyHeld = downNow;
            ModPackets.CHANNEL.sendToServer(new SaiyanActionRequestPacket(
                    SaiyanActionRequestPacket.TYPE_BARRAGE_HOLD, downNow ? 1 : 0));
        }
    }

    // Epic Fight 会在 vanilla startAttack 前吃掉空挥。按实际绑定截获一次按下，
    // 方块留给原版挖掘，界面内鼠标仍由容器处理。
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST, receiveCanceled = true)
    public static void onAttackMouse(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getAction() != GLFW.GLFW_PRESS || mc.screen != null || mc.player == null
                || !mc.options.keyAttack.matchesMouse(event.getButton()) || mc.player.isUsingItem()) return;
        ClientSaiyanState.Entry entry = ClientSaiyanState.local();
        if (entry == null || !entry.isTransformed() || mc.hitResult == null
                || mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        requestCombo(mc.player);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        ClientSaiyanState.Entry e = ClientSaiyanState.local();
        if (e == null) return;

        int action = event.getAction();
        int key = event.getKey();

        if (action == InputConstants.PRESS && e.isTransformed()
                && mc.options.keyAttack.matches(key, event.getScanCode()) && !mc.player.isUsingItem()
                && mc.hitResult != null && mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
            requestCombo(mc.player);
            attackHeld = true;
        }

        // 双击跳跃飞行 + 跳跃按住同步
        if (!e.isTransformed()) return;
        if (action != InputConstants.PRESS && action != InputConstants.RELEASE) return;
        if (key != mc.options.keyJump.getKey().getValue()) return;

        ModPackets.CHANNEL.sendToServer(new SaiyanActionRequestPacket(
                SaiyanActionRequestPacket.TYPE_JUMP_HOLD, action == InputConstants.PRESS ? 1 : 0));
        if (action == InputConstants.PRESS) {
            long now = System.currentTimeMillis();
            if (lastJumpPressMs > 0 && now - lastJumpPressMs <= DOUBLE_TAP_MS) {
                lastJumpPressMs = -1L;
                ModPackets.CHANNEL.sendToServer(new SaiyanActionRequestPacket(
                        SaiyanActionRequestPacket.TYPE_DOUBLE_JUMP_FLY, 0));
            } else {
                lastJumpPressMs = now;
            }
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST, receiveCanceled = true)
    public static void onInteractionTriggered(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null) return;

        // 1. Ctrl + 右键手持变身器 -> 仅切换「变身/解除」模式，不触发物品右键使用
        if (event.isUseItem() && Screen.hasControlDown()) {
            if (player.getItemInHand(event.getHand()).getItem() instanceof SaiyanMorpherItem) {
                ModPackets.CHANNEL.sendToServer(new SaiyanActionRequestPacket(
                        SaiyanActionRequestPacket.TYPE_TOGGLE_MORPHER, 0));
                event.setSwingHand(false);
                event.setCanceled(true);
                return;
            }
        }

        // 2. 赛亚人变身期间左键触发三连击（兼容普通模式与 Epic Fight 战斗模式）
        ClientSaiyanState.Entry e = ClientSaiyanState.local();
        if (e != null && e.isTransformed() && event.isAttack()) {
            if (mc.hitResult != null && mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                    && !pvp.saiyan.item.SaiyanMorphStorage.isWeapon(player.getMainHandItem())) return;
            requestCombo(player);
            attackHeld = true;
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    private static String shortKeyLabel(KeyMapping key) {
        String s = key.getTranslatedKeyMessage().getString();
        if (s == null || s.isEmpty()) return "?";
        return s.length() <= 3 ? s.toUpperCase() : s.substring(0, 3).toUpperCase();
    }

    private static final IGuiOverlay EXTRA_SKILLS_OVERLAY = (ForgeGui gui, GuiGraphics gg, float partialTick, int sw, int sh) -> {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || mc.options.hideGui) return;
        ClientSaiyanState.Entry entry = ClientSaiyanState.local();
        if (entry == null || !entry.isTransformed()) return;

        long now = player.level().getGameTime();
        Font font = mc.font;
        int slotSize = 24;
        int gap = 4;
        int step = slotSize + gap;
        // 对齐 ClassSkills 职业栏（sw/2 + 98）正上方，与灭霸第二排完全同风格且零遮挡
        int baseX = sw / 2 + 98;
        int baseY = sh - 70;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        String badge = "§6" + entry.form.displayName;
        if (entry.isKaioken()) badge += " §c[界王拳]";
        else if (entry.isSsj4Limit()) badge += " §c[极限爆发]";
        else if (entry.isSsj3Boost()) badge += " §e[爆气]";
        gg.drawString(font, badge, baseX, baseY - 10, entry.form.accentColor, true);

        KeyMapping[] keys = { KEY_Z, KEY_X, KEY_C };
        int[] borders = { 0xFF66D8FF, 0xFFFFB84D, 0xFFFF5E6E };

        for (int i = 0; i < 3; i++) {
            SaiyanSkillId sk = SaiyanSkillId.forFormSlot(entry.form, 3 + i);
            if (sk == null) continue;

            int x = baseX + i * step;
            int y = baseY;
            int rem = (int) Math.max(0L, entry.extraCdEnd[i] - now);
            int tot = Math.max(1, entry.extraCdTotal[i]);
            boolean usedOnce = (sk == SaiyanSkillId.SSJ4_X && entry.isSsj4LimitUsed());

            int border = (rem == 0 && !usedOnce) ? borders[i] : 0xFF666A78;
            gg.fill(x, y, x + slotSize, y + slotSize, 0xCC121622);
            gg.fill(x, y, x + slotSize, y + 1, border);
            gg.fill(x, y + slotSize - 1, x + slotSize, y + slotSize, border);
            gg.fill(x, y, x + 1, y + slotSize, border);
            gg.fill(x + slotSize - 1, y, x + slotSize, y + slotSize, border);

            ResourceLocation tex = ResourceLocation.tryParse(sk.iconTexture);
            if (tex != null) {
                gg.blit(tex, x + 4, y + 4, 0, 0, 16, 16, 16, 16);
            }

            if (usedOnce) {
                gg.fill(x + 1, y + 1, x + slotSize - 1, y + slotSize - 1, 0xB8000000);
                gg.drawCenteredString(font, "§7已用", x + slotSize / 2, y + 8, 0xFFCCCCCC);
            } else if (rem > 0) {
                float ratio = Math.min(1.0F, Math.max(0.0F, (rem - partialTick) / (float) tot));
                int maskH = Math.max(1, (int) Math.ceil((slotSize - 2) * ratio));
                gg.fill(x + 1, y + slotSize - 1 - maskH, x + slotSize - 1, y + slotSize - 1, 0xC4000000);

                String cdText = rem >= 1200
                        ? (((rem + 19) / 20) / 60) + "m"
                        : (rem >= 20 ? String.valueOf((rem + 19) / 20) : String.format("%.1f", rem / 20.0D));
                int tw = font.width(cdText);
                gg.drawString(font, cdText, x + (slotSize - tw) / 2, y + 7, 0xFFFFFFFF, true);
            }

            // 右下角按键角标
            String kLabel = shortKeyLabel(keys[i]);
            gg.pose().pushPose();
            gg.pose().translate(x + slotSize - 2, y + slotSize - 7, 0);
            gg.pose().scale(0.68F, 0.68F, 1.0F);
            gg.drawString(font, kLabel, -font.width(kLabel), 0, 0xFFF2F4F8, true);
            gg.pose().popPose();
        }
    };
}
