package battleblockguard.mixin;

import battleblockguard.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets="swordmagic.LanDao", remap=false)
abstract class LanDaoMixin extends SwordItem {
    protected LanDaoMixin(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
    }
    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return !player.isCreative() && !Guard.blocks(player)
            && super.canAttackBlock(state, level, pos, player);
    }
}
