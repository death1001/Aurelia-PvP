package pvp.spiderman.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.spiderman.SpidermanMod;

/**
 * 技能 HUD：仅变身状态显示，屏幕右下角两个图标
 *  - 蛛网图标：G 蛛丝摆荡（按住收绳 / 松开甩出）
 *  - 上升箭头：R 超级跳
 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AbilityHud {
    private static final ResourceLocation ICON_GRAPPLE =
            new ResourceLocation(SpidermanMod.MODID, "textures/gui/skill_grapple.png");
    private static final ResourceLocation ICON_JUMP =
            new ResourceLocation(SpidermanMod.MODID, "textures/gui/skill_jump.png");
    private static final int ICON = 32;
    private static final int GAP = 6;

    private AbilityHud() {}

    @SubscribeEvent
    public static void register(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("ability_hud", AbilityHud::render);
    }

    private static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        if (!ClientAbilityState.localTransformed()) return;

        int x = width - ICON * 2 - GAP - 10;
        int y = height - ICON - 10;
        g.blit(ICON_GRAPPLE, x, y, 0, 0, ICON, ICON, ICON, ICON);
        g.blit(ICON_JUMP, x + ICON + GAP, y, 0, 0, ICON, ICON, ICON, ICON);
        g.drawString(mc.font, "G", x + ICON - 10, y + ICON - 11, 0xFFFFFFFF, true);
        g.drawString(mc.font, "R", x + ICON * 2 + GAP - 10, y + ICON - 11, 0xFFFFFFFF, true);
    }
}
