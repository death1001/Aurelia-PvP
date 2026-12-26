package pvp.taotie.mixin;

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
import pvp.taotie.TaotieAaaBridge;

/**
 * 与 FabulousCompositeMixin 配合，修复 AAA Particles 2.2.3 在「极佳画质 (graphicsMode=2 / Fabulous)」
 * 且装有 Oculus（未开光影）时所有 Effekseer (.efkefc) 特效完全隐身的问题。
 *
 * 阶段 1（priority=900，早于 AAA Particles 的默认 priority=1000）：
 * 1) 在 transparencyChain.process() 之前快照主深度缓冲；
 * 2) 在 renderLevel() RETURN 前恢复真实 3D 世界深度缓冲并清空已合成完毕的 particlesTarget 颜色通道，
 *    使 AAA Particles 在 priority=1000 时能带正确深度遮挡绘制到干净的 particlesTarget 中。
 */
@Mixin(value = LevelRenderer.class, priority = 900)
public abstract class FabulousDepthFixMixin {
    @Unique @Nullable private TextureTarget taotie$fabulousDepth;
    @Unique private boolean taotie$depthCaptured;

    @Inject(method = { "renderWorldBorder", "m_173012_" }, at = @At("TAIL"), remap = false)
    private void taotie$captureDepthBeforeFabulousComposite(CallbackInfo ci) {
        this.taotie$depthCaptured = false;
        if (!TaotieAaaBridge.available()) return;
        LevelRenderer self = (LevelRenderer) (Object) this;
        if (!Minecraft.useShaderTransparency() || self.getParticlesTarget() == null) return;

        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int w = main.width;
        int h = main.height;
        if (w <= 0 || h <= 0) return;

        if (this.taotie$fabulousDepth == null
            || this.taotie$fabulousDepth.width != w
            || this.taotie$fabulousDepth.height != h) {
            if (this.taotie$fabulousDepth != null) {
                this.taotie$fabulousDepth.destroyBuffers();
            }
            this.taotie$fabulousDepth = new TextureTarget(w, h, true, Minecraft.ON_OSX);
        }

        taotie$blitDepth(main.frameBufferId, this.taotie$fabulousDepth.frameBufferId, w, h);
        this.taotie$depthCaptured = true;
    }

    @Inject(method = { "renderLevel", "m_109599_" }, at = @At("RETURN"), remap = false)
    private void taotie$prepareParticlesTargetForAaa(CallbackInfo ci) {
        if (!this.taotie$depthCaptured || this.taotie$fabulousDepth == null) return;
        this.taotie$depthCaptured = false;

        LevelRenderer self = (LevelRenderer) (Object) this;
        RenderTarget particles = self.getParticlesTarget();
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (particles == null || main.width != this.taotie$fabulousDepth.width || main.height != this.taotie$fabulousDepth.height) {
            return;
        }

        // 1. 恢复真实 3D 世界深度缓冲到主目标（供 AAA Particles 复制深度做正确方块遮挡）
        taotie$blitDepth(this.taotie$fabulousDepth.frameBufferId, main.frameBufferId, main.width, main.height);

        // 2. 清空已由 transparencyChain 合成完毕的 particlesTarget 颜色通道，避免原版粒子被二次叠加
        particles.bindWrite(false);
        GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        main.bindWrite(false);

        TaotieAaaBridge.markFabulousNeedsComposite();
    }

    @Inject(method = "close", at = @At("TAIL"), remap = false)
    private void taotie$cleanupFabulousDepth(CallbackInfo ci) {
        if (this.taotie$fabulousDepth != null) {
            this.taotie$fabulousDepth.destroyBuffers();
            this.taotie$fabulousDepth = null;
        }
    }

    @Unique
    private static void taotie$blitDepth(int srcFbo, int dstFbo, int w, int h) {
        int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, srcFbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, dstFbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
    }
}
