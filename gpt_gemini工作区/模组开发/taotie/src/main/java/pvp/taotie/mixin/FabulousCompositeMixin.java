package pvp.taotie.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.taotie.TaotieAaaBridge;

/**
 * 阶段 2（priority=1100，紧跟在 AAA Particles 的默认 priority=1000 之后）：
 * 在 Fabulous 极佳画质下，AAA Particles 于 transparencyChain 合成之后才将 Effekseer 绘制进 particlesTarget；
 * 本 Mixin 以预乘混合 (ONE, ONE_MINUS_SRC_ALPHA) 将 particlesTarget 合成到主帧缓冲，使所有 Effekseer 特效正常显示。
 */
@Mixin(value = LevelRenderer.class, priority = 1100)
public abstract class FabulousCompositeMixin {
    @Inject(method = { "renderLevel", "m_109599_" }, at = @At("RETURN"), remap = false)
    private void taotie$compositeAaaParticlesTarget(CallbackInfo ci) {
        if (!TaotieAaaBridge.consumeFabulousNeedsComposite()) return;

        LevelRenderer self = (LevelRenderer) (Object) this;
        RenderTarget particles = self.getParticlesTarget();
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (particles == null) return;

        main.bindWrite(false);

        RenderSystem.backupProjectionMatrix();
        Matrix4f ortho = new Matrix4f().setOrtho(0.0F, 1.0F, 0.0F, 1.0F, -1.0F, 1.0F);
        RenderSystem.setProjectionMatrix(ortho, VertexSorting.ORTHOGRAPHIC_Z);
        RenderSystem.getModelViewStack().pushPose();
        RenderSystem.getModelViewStack().setIdentity();
        RenderSystem.applyModelViewMatrix();

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        // 预乘混合同时精确还原普通 Alpha 叠层与 Additive 发光叠层
        RenderSystem.blendFuncSeparate(
            GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA
        );
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, particles.getColorTextureId());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buf.vertex(0.0, 0.0, 0.0).uv(0.0F, 0.0F).endVertex();
        buf.vertex(1.0, 0.0, 0.0).uv(1.0F, 0.0F).endVertex();
        buf.vertex(1.0, 1.0, 0.0).uv(1.0F, 1.0F).endVertex();
        buf.vertex(0.0, 1.0, 0.0).uv(0.0F, 1.0F).endVertex();
        BufferUploader.drawWithShader(buf.end());

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.getModelViewStack().popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
    }
}
