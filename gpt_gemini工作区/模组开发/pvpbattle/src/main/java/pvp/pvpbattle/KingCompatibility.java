package pvp.pvpbattle;

/** Audited production King ABIs, shared by the loader and all optional runtime bridges.
 * Unknown versions deliberately keep the native King behavior without optional hooks.
 * Before extending, test the release JAR with tools/Test-KingBellAbi.ps1. */
public final class KingCompatibility {
    private KingCompatibility(){}
    public static boolean supports(String v){
        return "1.0.5".equals(v)||"1.0.6".equals(v)||"1.0.7".equals(v)||"1.0.8".equals(v);
    }
}