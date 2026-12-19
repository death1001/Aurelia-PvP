package pvp.spiderman.item;

import net.minecraft.world.item.Item;

/**
 * 滚木辣条：像素风辣条道具。
 * 右键蜘蛛侠的交互逻辑集中在 SpiderManEntity#mobInteract 中处理：
 *  - 未招募：消耗 1 个招募蜘蛛侠
 *  - 已招募且属于自己的：消耗 1 个为其回血
 */
public class LatiaoItem extends Item {
    public LatiaoItem() {
        super(new Item.Properties().stacksTo(64));
    }
}
