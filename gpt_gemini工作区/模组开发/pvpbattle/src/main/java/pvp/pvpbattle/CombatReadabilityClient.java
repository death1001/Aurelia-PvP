package pvp.pvpbattle;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
/** Public client-side visual API; no server authority or targeting implications. */
public final class CombatReadabilityClient {
    private CombatReadabilityClient(){}
    public static boolean friendly(Entity source){
        var m=Minecraft.getInstance();if(m.player==null||source==null||source==m.player||source.level()!=m.player.level()||!source.isAlive())return false;
        if(!(source instanceof Player p))return false; // Require a real player identity, not a cosmetic clone.
        var s=PvpBattleClient.currentBattleState();
        if(s==null||s.mode()==BattleManager.MODE_IDLE||s.mode()==BattleManager.MODE_VICTORY||s.myTeamIdx()<1||s.myTeamIdx()>4)return false;
        if(!m.player.isAlliedTo(p)||!p.isAlliedTo(m.player))return false; // Conservative during roster changes.
        return s.squadMates()!=null&&s.squadMates().stream().anyMatch(q->q.status()==0&&q.hasPos()&&q.name().equals(p.getGameProfile().getName()));
    }
    public static boolean showWarnings(){return !PvpBattleConfig.CLIENT_SPEC.isLoaded()||PvpBattleConfig.SHOW_DANGER.get();}
    public static float allyVfxOpacity(){return PvpBattleConfig.CLIENT_SPEC.isLoaded()?PvpBattleConfig.ALLY_VFX_OPACITY.get().floatValue():.4f;}
    public static float opacity(Entity source){return friendly(source)?allyVfxOpacity():1f;}
}

