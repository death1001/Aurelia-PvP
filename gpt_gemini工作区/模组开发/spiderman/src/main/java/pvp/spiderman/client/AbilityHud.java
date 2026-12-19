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

/** 技能 HUD：仅变身时在职业技能栏位置替换显示 3 个图标——V 蛛丝缓慢 / B 蛛丝拉取 / R 领域。 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AbilityHud {
    private static final ResourceLocation[] ICONS = {
            new ResourceLocation(SpidermanMod.MODID, "textures/gui/skill_z.png"),
            new ResourceLocation(SpidermanMod.MODID, "textures/gui/skill_x.png"),
            new ResourceLocation(SpidermanMod.MODID, "textures/gui/skill_c.png"),
    };
    private static final String[] ACTIONS = {"slow", "pull", "domain"};
    private static final String[] KEYS = {"V", "B", "R"};
    private static final int ICON = 24;
    private static final int GAP = 4;

    private AbilityHud() {}

    @SubscribeEvent
    public static void register(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("ability_hud", AbilityHud::render);
    }

    private static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        if (!ClientAbilityState.localTransformed()) return;

        int startX = width / 2 + 98;
        int y = height - 28;
        g.drawString(mc.font, "蜘蛛侠技能", startX, y - 10, 0xFFFF5555, true);
        for (int i = 0; i < ICONS.length; i++) {
            int x = startX + i * (ICON + GAP);
            g.blit(ICONS[i], x, y, 0, 0, ICON, ICON, ICON, ICON);
            int left = ClientCooldowns.remainingSeconds(ACTIONS[i]);
            if (left > 0) {
                // 冷却中：图标压暗并显示倒计时（5 分钟显示 4:59 这类分秒）
                g.fill(x, y, x + ICON, y + ICON, 0xB0000000);
                String label = left >= 60 ? (left / 60) + ":" + String.format("%02d", left % 60)
                        : left + "s";
                g.drawString(mc.font, label,
                        x + (ICON - mc.font.width(label)) / 2, y + ICON / 2 - 4, 0xFFFF6666, true);
            }
            g.drawString(mc.font, KEYS[i], x + ICON - 8, y + ICON - 9, 0xFFFFFFFF, true);
        }
    }
}
