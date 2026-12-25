package pvp.pvploot;

import java.util.List;
import java.util.function.IntUnaryOperator;

/** An independent bonus slot on FIRST OPEN of a generated match chest, not an ordinary weighted item. */
final class BonusScrollRoll {
    private BonusScrollRoll() {}
    static final List<String> IDS=List.of("pvpbattle:teleport_scroll","pvpbattle:revival_scroll",
                                           "pvpbattle:binding_scroll","pvpbattle:demon_scroll",
                                           "pvpbattle:swap_scroll");
    static int percent(LootTier tier) {
        return switch(tier) { case COMMON -> 5; case RARE -> 12; case LEGENDARY -> 22; };
    }
    static String pick(LootTier tier, boolean hasSpareSlot, IntUnaryOperator nextInt) {
        if (!hasSpareSlot || nextInt.applyAsInt(100) >= percent(tier)) return null;
        return IDS.get(nextInt.applyAsInt(IDS.size()));
    }
}
