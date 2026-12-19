package pvp.spiderman.ability;

import net.minecraft.core.BlockPos;

/** 单个玩家的蛛丝摆荡状态（服务端维护）。 */
public class GrappleState {
    public final BlockPos anchor;   // 锚点方块
    public double rope;       // 绳长（发射瞬间玩家眼睛到锚点的距离）
    public final boolean pullMode;  // true=持续收绳（把玩家拉向锚点）

    public GrappleState(BlockPos anchor, double rope, boolean pullMode) {
        this.anchor = anchor;
        this.rope = rope;
        this.pullMode = pullMode;
    }
}
