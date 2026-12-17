package pvp.bounds;

import java.util.Arrays;
import java.util.Comparator;

public final class Arena {
    private Arena() {}
    public static boolean inside(double x, double y, double z) {
        return y >= -64 && y < 2032 && insideXZ((int)Math.floor(x), (int)Math.floor(z));
    }
    public static boolean insideXZ(int x, int z) {
        if (z < -3357 || z > -1347) return false;
        int west = z <= -3190 ? 13667 : z <= -2814 ? 13579 : 13299;
        int east = z <= -2371 ? 15309 : z <= -1699 ? 15061 : 14733;
        return x >= west && x <= east;
    }
    // The arena widens only on the west as Z increases and narrows only on the east.
    public static boolean inset(int x,int z,int margin) {
        return margin>=0 && insideXZ(x-margin,z-margin) && insideXZ(x+margin,z+margin);
    }
    public record Tower(int x, int z, int deck, int roof) {
        double distance(double px,double pz) {
            double dx=x+0.5-px,dz=z+0.5-pz;
            return dx*dx+dz*dz;
        }
    }
    public static Tower[] nearest(double x,double z) {
        Tower[] list=TOWERS.clone();
        Arrays.sort(list,Comparator.comparingDouble(t -> t.distance(x,z)));
        return list;
    }
    private static final Tower[] TOWERS = {
        new Tower(15296,-3344,174,197),
        new Tower(14521,-3344,283,298),
        new Tower(14084,-3344,231,246),
        new Tower(14185,-3344,249,272),
        new Tower(14618,-3344,266,281),
        new Tower(15102,-3344,182,197),
        new Tower(13680,-3344,159,182),
        new Tower(13781,-3344,177,192),
        new Tower(15199,-3344,191,206),
        new Tower(14231,-3344,254,277),
        new Tower(14328,-3344,271,286),
        new Tower(14425,-3344,288,303),
        new Tower(13882,-3344,195,210),
        new Tower(14715,-3344,249,264),
        new Tower(14812,-3344,232,247),
        new Tower(14909,-3344,215,230),
        new Tower(15006,-3344,198,213),
        new Tower(13983,-3344,213,228),
        new Tower(15296,-2903,152,175),
        new Tower(15296,-3124,139,154),
        new Tower(15296,-2384,153,176),
        new Tower(15296,-2479,170,185),
        new Tower(15296,-2573,168,183),
        new Tower(15296,-2668,152,167),
        new Tower(15296,-2762,159,174),
        new Tower(15296,-2857,153,176),
        new Tower(15296,-3013,156,171),
        new Tower(15296,-3234,154,169),
        new Tower(15048,-2384,158,181),
        new Tower(15131,-2384,159,174),
        new Tower(15213,-2384,153,168),
        new Tower(15048,-2288,142,157),
        new Tower(15048,-1712,119,142),
        new Tower(15048,-2192,140,155),
        new Tower(15048,-2096,128,143),
        new Tower(15048,-2000,119,134),
        new Tower(15048,-1904,119,134),
        new Tower(15048,-1808,119,134),
        new Tower(14720,-1712,119,142),
        new Tower(14820,-1712,119,134),
        new Tower(14921,-1712,119,142),
        new Tower(14967,-1712,119,142),
        new Tower(14720,-1536,120,135),
        new Tower(14720,-1624,122,137),
        new Tower(14720,-1360,119,142),
        new Tower(14720,-1448,122,137),
        new Tower(13312,-1360,162,185),
        new Tower(13409,-1360,179,194),
        new Tower(13506,-1360,169,184),
        new Tower(13603,-1360,152,167),
        new Tower(13700,-1360,135,150),
        new Tower(13797,-1360,132,147),
        new Tower(13894,-1360,135,150),
        new Tower(13991,-1360,132,147),
        new Tower(14185,-1360,138,161),
        new Tower(14088,-1360,125,140),
        new Tower(14231,-1360,134,157),
        new Tower(14329,-1360,129,144),
        new Tower(14427,-1360,131,146),
        new Tower(14524,-1360,119,134),
        new Tower(14622,-1360,119,134),
        new Tower(13312,-1565,158,173),
        new Tower(13312,-2076,166,181),
        new Tower(13312,-2327,127,150),
        new Tower(13312,-2422,126,141),
        new Tower(13312,-1974,184,199),
        new Tower(13312,-2516,122,137),
        new Tower(13312,-2611,139,154),
        new Tower(13312,-1462,163,178),
        new Tower(13312,-2705,135,150),
        new Tower(13312,-2800,151,174),
        new Tower(13312,-1872,167,182),
        new Tower(13312,-1667,160,175),
        new Tower(13312,-2281,129,152),
        new Tower(13312,-1769,148,163),
        new Tower(13312,-2179,147,162),
        new Tower(13592,-2800,137,160),
        new Tower(13499,-2800,151,166),
        new Tower(13405,-2800,167,182),
        new Tower(13592,-2894,153,168),
        new Tower(13592,-2988,169,184),
        new Tower(13592,-3082,185,200),
        new Tower(13592,-3176,169,192),
        new Tower(13680,-3176,154,177),
        new Tower(13680,-3260,145,160),
    };
}
