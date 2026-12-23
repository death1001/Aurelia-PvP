package pvp.ironman.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

// Texture sheet with cutout silhouettes. Test depth against terrain, never write it.
final class ShowLayer extends RenderType {
    private ShowLayer(String n,VertexFormat f,VertexFormat.Mode m,int size,boolean crumbling,
                      boolean sort,Runnable start,Runnable end) {
        super(n,f,m,size,crumbling,sort,start,end);
    }
    static final RenderType TYPE=create("ironman_show",DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS,65536,false,true,CompositeState.builder()
            .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath("ironman","textures/entity/show.png"),false,false))
            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false));
}
