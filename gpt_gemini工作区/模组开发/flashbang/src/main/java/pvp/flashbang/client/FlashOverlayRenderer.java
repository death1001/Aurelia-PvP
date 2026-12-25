package pvp.flashbang.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.gui.overlay.ForgeGui;

public final class FlashOverlayRenderer {
    private FlashOverlayRenderer() {}

    public static void render(ForgeGui gui, GuiGraphics guiGraphics, float partialTick, int screenWidth, int screenHeight) {
        if (!FlashOverlayState.isActive()) {
            return;
        }
        float alpha = FlashOverlayState.getCurrentAlpha(partialTick);
        if (alpha <= 0.004F) {
            return;
        }

        ResourceLocation texture = FlashOverlayState.getCurrentTexture();

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);

        // uWidth=1, vHeight=1, textureWidth=1, textureHeight=1 maps full [0,1]x[0,1] UV regardless of PNG resolution.
        guiGraphics.blit(texture, 0, 0, screenWidth, screenHeight, 0.0F, 0.0F, 1, 1, 1, 1);

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }
}
