package pvp.pvpbattle;

import java.util.UUID;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="pvpbattle")
public final class RaidDamage {
    static UUID owner(Entity e) {
        for(int depth=0;e!=null && depth<5;depth++) {
            if(e instanceof Player) return e.getUUID();
            if(e instanceof Projectile p) e=p.getOwner();
            else if(e instanceof OwnableEntity pet) return pet.getOwnerUUID();
            else if(e instanceof PrimedTnt t) e=t.getOwner();
            else if(e instanceof AreaEffectCloud cloud) e=cloud.getOwner();
            else if(e instanceof net.minecraft.world.entity.monster.Vex v) e=v.getOwner();
            else return null;
        }
        return null;
    }
    static UUID responsible(DamageSource source){UUID a=owner(source.getEntity());return a!=null?a:owner(source.getDirectEntity());}
    static boolean blocked(Entity source,Entity victim) {
        if(victim.level().isClientSide || !BattleManager.raidActive()) return false;
        UUID a=owner(source),b=owner(victim);
        if(a==null || b==null || a.equals(b)) return false;
        return Judgment.split(a,b) || BattleManager.raidSettled() || BattleManager.raidRelation(a,b)!=-1 || BattleManager.isEliminated(a) || BattleManager.isEliminated(b);
    }
    private static boolean friendly(DamageSource src,Entity victim) {
        return Judgment.blocked(src,victim) || blocked(src.getEntity(),victim) || blocked(src.getDirectEntity(),victim);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void attack(AttackEntityEvent e) {
        if(blocked(e.getEntity(),e.getTarget())) e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void impact(ProjectileImpactEvent e) {
        if(e.getRayTraceResult() instanceof EntityHitResult hit && blocked(e.getProjectile(),hit.getEntity()))
            e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void incoming(LivingAttackEvent e) {
        if(friendly(e.getSource(),e.getEntity())) e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hurt(LivingHurtEvent e) {
        if(friendly(e.getSource(),e.getEntity())) e.setCanceled(true);
    }
}
