package pvp.zulantitan.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.zulantitan.client.ZulanAaaBridge;

/**
 * 极佳画质（Fabulous / graphicsMode=2）+ Oculus 无光影环境下修复 AAA Particles 2.2.3 深度与离屏合成。
 * 若同服已加载 taotie，则自动让渡给 taotie 的同类 Mixin，避免双重复合。
 */
@Mixin(value = LevelRenderer.class, priority = 900)
public abstract class ZulanFabulousDepthFixMixin {
    @Unique @Nullable private TextureTarget zulan$fabulousDepth;
    @Unique private boolean zulan$depthCaptured;

    @Inject(method = { "renderWorldBorder", "m_173012_" }, at = @At("TAIL"), remap = false)
    private void zulan$captureDepthBeforeFabulousComposite(CallbackInfo ci) {
        this.zulan$depthCaptured = false;
        if (!ZulanAaaBridge.shouldHandleFabulousFix()) return;
        LevelRenderer self = (LevelRenderer) (Object) this;
        if (!Minecraft.useShaderTransparency() || self.getParticlesTarget() == null) return;

        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int w = main.width;
        int h = main.height;
        if (w <= 0 || h <= 0) return;

        if (this.zulan$fabulousDepth == null
            || this.zulan$fabulousDepth.width != w
            || this.zulan$fabulousDepth.height != h) {
            if (this.zulan$fabulousDepth != null) {
                this.zulan$fabulousDepth.destroyBuffers();
            }
            this.zulan$fabulousDepth = new TextureTarget(w, h, true, Minecraft.ON_OSX);
        }

        zulan$blitDepth(main.frameBufferId, this.zulan$fabulousDepth.frameBufferId, w, h);
        this.zulan$depthCaptured = true;
    }

    @Inject(method = { "renderLevel", "m_109599_" }, at = @At("RETURN"), remap = false)
    private void zulan$prepareParticlesTargetForAaa(CallbackInfo ci) {
        if (!this.zulan$depthCaptured || this.zulan$fabulousDepth == null) return;
        this.zulan$depthCaptured = false;

        LevelRenderer self = (LevelRenderer) (Object) this;
        RenderTarget particles = self.getParticlesTarget();
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (particles == null || main.width != this.zulan$fabulousDepth.width || main.height != this.zulan$fabulousDepth.height) {
            return;
        }

        zulan$blitDepth(this.zulan$fabulousDepth.frameBufferId, main.frameBufferId, main.width, main.height);

        particles.bindWrite(false);
        GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        main.bindWrite(false);

        ZulanAaaBridge.markFabulousNeedsComposite();
    }

    @Inject(method = "close", at = @At("TAIL"), remap = false)
    private void zulan$cleanupFabulousDepth(CallbackInfo ci) {
        if (this.zulan$fabulousDepth != null) {
            this.zulan$fabulousDepth.destroyBuffers();
            this.zulan$fabulousDepth = null;
        }
    }

    @Unique
    private static void zulan$blitDepth(int srcFbo, int dstFbo, int w, int h) {
        int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, srcFbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, dstFbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
    }
}
