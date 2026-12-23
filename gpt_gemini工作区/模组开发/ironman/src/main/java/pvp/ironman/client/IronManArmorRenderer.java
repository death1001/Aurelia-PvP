package pvp.ironman.client;

import pvp.ironman.item.IronManArmorItem;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

/** 把钢铁侠 Geckolib 建模直接渲染到玩家身上（变身强制穿全套战甲时生效）。 */
public final class IronManArmorRenderer extends GeoArmorRenderer<IronManArmorItem> {
    public IronManArmorRenderer() {
        super(new IronManArmorModel());
        // geo 坐标已是 1/16 方块像素单位，与 Geckolib 盔甲模型约定一致，无需额外缩放
        this.withScale(1.0f);
    }
}
