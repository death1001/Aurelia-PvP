package pvp.taotie;

import software.bernie.geckolib.renderer.GeoArmorRenderer;

/** 将「焚纹兽铠」3D 几何按 8 组标准人形盔甲骨骼直接渲染到穿着者身上。 */
public final class TaotieArmorRenderer extends GeoArmorRenderer<TaotieMod.TaotieArmorItem> {
    public TaotieArmorRenderer() {
        super(new TaotieArmorModel());
        this.withScale(1.0F);
    }
}
