package pvp.eclipseking;

import net.minecraft.gametest.framework.*;
import net.minecraftforge.gametest.*;

@GameTestHolder("eclipseking") @PrefixGameTestTemplate(false)
public final class DuelEdgeChecks {
    @GameTest(template="eclipsekit") public static void duelAndCargo(GameTestHelper h) {
        KingAuditProbe.run(h.getLevel().getServer(),TrialChecks.actor(h));
        h.succeed();
    }
}
