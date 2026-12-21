package pvp.spiderman.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

/** Depth test against terrain but never mask later translucent effects. */
final class SilkLayer extends RenderType {
    private SilkLayer(String name,VertexFormat format,VertexFormat.Mode mode,int size,
                      boolean crumbling,boolean sort,Runnable start,Runnable end) {
        super(name,format,mode,size,crumbling,sort,start,end);
    }

    static final RenderType TYPE=create("spiderman_silk",DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,65536,false,true,CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));
}
