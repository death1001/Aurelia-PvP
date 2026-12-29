package pvp.pvpbattle;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.gui.RegionMapPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import java.util.List;

/** Read-only public survey plates. Native waypoints/player/claims remain owned by FTB. */
public final class PublicMapSurvey {
    private PublicMapSurvey(){}
    private record Sheet(int x,int z,int w,int h,ResourceLocation texture) {
        Sheet(int x,int z,int w,int h,String id){this(x,z,w,h,new ResourceLocation("pvpbattle","textures/map_survey/"+id+".png"));}
    }
    private static final List<Sheet> TRAINING=List.of(new Sheet(-304,-370,834,630,"training"));
    private static final List<Sheet> GATES=List.of(new Sheet(13807,-2772,35,41,"court_south"),new Sheet(13723,-2859,23,23,"court_west"),new Sheet(13903,-2859,23,23,"court_east"));
    public static void draw(GuiGraphics g,LargeMapScreen map,RegionMapPanel panel,int minX,int minZ,int x,int y,int w,int h){
        if(!FtbMapOverlayRenderer.isLandmarkOverlayEnabled()||w<=0||h<=0)return;
        boolean training=FtbMapOverlayRenderer.training(map); int tile=map.getRegionTileSize();
        if(tile<=0||(!training&&(!Level.OVERWORLD.equals(map.currentDimension())||tile<128)))return;
        Minecraft mc=Minecraft.getInstance();
        if(!training&&(mc.player==null||!Level.OVERWORLD.equals(mc.player.level().dimension())||mc.player.getY()>190))return;
        double scale=tile/512d, ox=panel.getScrollX()-panel.getX(), oz=panel.getScrollY()-panel.getY();
        g.flush();g.enableScissor(x,y,x+w,y+h);RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        try{
            for(Sheet a:training?TRAINING:GATES){
                double sx=(a.x/512d-minX)*tile-ox, sy=(a.z/512d-minZ)*tile-oz;
                if(sx>=x+w||sy>=y+h||sx+a.w*scale<=x||sy+a.h*scale<=y)continue;
                g.pose().pushPose();
                try{g.pose().translate(sx,sy,0);g.pose().scale((float)scale,(float)scale,1);
                    g.blit(a.texture,0,0,0f,0f,a.w,a.h,a.w,a.h);
                }finally{g.pose().popPose();}
            }g.flush();
        }finally{g.disableScissor();RenderSystem.disableBlend();RenderSystem.setShaderColor(1,1,1,1);}
    }
}
