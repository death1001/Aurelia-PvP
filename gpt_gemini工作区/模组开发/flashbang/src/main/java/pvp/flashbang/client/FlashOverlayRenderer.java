package pvp.flashbang.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.joml.Matrix4f;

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

        // Flush any queued HUD batches (e.g. ImmediatelyFast hud_batching) before issuing direct GL state + draw.
        guiGraphics.flush();

        ResourceLocation texture = FlashOverlayState.getCurrentTexture();
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);

        Matrix4f pose = guiGraphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.vertex(pose, 0.0F, (float) screenHeight, 0.0F).uv(0.0F, 1.0F).color(255, 255, 255, a).endVertex();
        buffer.vertex(pose, (float) screenWidth, (float) screenHeight, 0.0F).uv(1.0F, 1.0F).color(255, 255, 255, a).endVertex();
        buffer.vertex(pose, (float) screenWidth, 0.0F, 0.0F).uv(1.0F, 0.0F).color(255, 255, 255, a).endVertex();
        buffer.vertex(pose, 0.0F, 0.0F, 0.0F).uv(0.0F, 0.0F).color(255, 255, 255, a).endVertex();
        BufferUploader.drawWithShader(buffer.end());

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }
}
