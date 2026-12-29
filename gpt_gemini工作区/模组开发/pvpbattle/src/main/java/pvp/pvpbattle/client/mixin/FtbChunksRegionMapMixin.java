package pvp.pvpbattle.client.mixin;

import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.gui.RegionMapPanel;
import dev.ftb.mods.ftblibrary.ui.Theme;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.FtbMapOverlayRenderer;

/**
 * 在 FTB Chunks M 键大地图 RegionMapPanel.draw 尾部叠加实时毒圈、下一安全区、进圈指引线、
 * 奥瑞利亚城墙边界与标志性战斗地标；位于地图瓦片之上、工具栏按钮与悬浮提示之下。
 */
@Mixin(value = RegionMapPanel.class, remap = false)
abstract class FtbChunksRegionMapMixin {
    @Shadow(remap = false)
    @Final
    LargeMapScreen largeMap;

    @Shadow(remap = false)
    int regionMinX;

    @Shadow(remap = false)
    int regionMinZ;

    @Inject(method="draw(Lnet/minecraft/client/gui/GuiGraphics;Ldev/ftb/mods/ftblibrary/ui/Theme;IIII)V", at=@At(value="INVOKE",target="Ldev/ftb/mods/ftblibrary/ui/Panel;draw(Lnet/minecraft/client/gui/GuiGraphics;Ldev/ftb/mods/ftblibrary/ui/Theme;IIII)V",shift=At.Shift.AFTER),remap=false,require=1)
    private void pvpbattle$surveyUnderIcons(GuiGraphics g, Theme theme, int x,int y,int w,int h,CallbackInfo ci){
        pvp.pvpbattle.PublicMapSurvey.draw(g,largeMap,(RegionMapPanel)(Object)this,regionMinX,regionMinZ,x,y,w,h);
    }

    @Inject(
        method = "draw(Lnet/minecraft/client/gui/GuiGraphics;Ldev/ftb/mods/ftblibrary/ui/Theme;IIII)V",
        at = @At("TAIL"),
        remap = false,
        require = 1
    )
    private void pvpbattle$drawBattleOverlay(GuiGraphics graphics, Theme theme, int x, int y, int w, int h, CallbackInfo ci) {
        FtbMapOverlayRenderer.render(graphics, largeMap, (RegionMapPanel) (Object) this, regionMinX, regionMinZ, x, y, w, h);
    }
}
