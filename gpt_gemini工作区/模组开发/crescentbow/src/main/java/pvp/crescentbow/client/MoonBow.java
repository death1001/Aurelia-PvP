package pvp.crescentbow.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;

public final class MoonBow extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation[] ICONS = java.util.stream.Stream.of("crescent_bow","nock","draw","perfect","overdraw")
        .map(name -> new ResourceLocation("crescentbow","textures/item/"+name+".png")).toArray(ResourceLocation[]::new);
    public MoonBow(){
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override public void renderByItem(ItemStack stack,ItemDisplayContext view,PoseStack p,
                                       MultiBufferSource buffers,int light,int overlay){
        if(view==ItemDisplayContext.GUI){
            int icon = MoonFx.state(stack).phase();
            new MoonMesh(p,buffers.getBuffer(RenderType.entityCutoutNoCull(ICONS[icon]))).quad(0,0,1,1,0xffffff);
            return;
        }
        var state=MoonFx.state(stack);
        double t=MoonFx.time();
        MoonMesh m=new MoonMesh(p,buffers.getBuffer(RenderType.entityCutoutNoCull(MoonMesh.WHITE)));
        MoonRig.draw(m,view,light,state.phase(),state.pull(),state.kick(),t);
    }
}
