package pvp.ironman.entity;
import pvp.ironman.entity.IronManEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
public class FlyGoal extends Goal {
    private final IronManEntity mob; private final double speed;
    public FlyGoal(IronManEntity m, double s){this.mob=m;this.speed=s;}
    @Override public boolean canUse(){return mob.isFlying();}
    @Override public void tick(){
        var t=mob.getTarget();
        if(t!=null){Vec3 d=t.position().subtract(mob.position()).normalize();
            mob.setDeltaMovement(mob.getDeltaMovement().add(d.scale(speed*0.03)));}
    }
}
