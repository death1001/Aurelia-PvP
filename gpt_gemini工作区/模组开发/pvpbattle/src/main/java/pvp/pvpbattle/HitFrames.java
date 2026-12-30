package pvp.pvpbattle;
import java.util.ArrayDeque;

/** Nested hurt calls on one entity may settle in the same tick. Attribute each delta once. */
public final class HitFrames {
    private final ArrayDeque<float[]> stack=new ArrayDeque<>();
    public boolean open(){return !stack.isEmpty();}
    public void enter(float hp,float shield){stack.push(new float[]{hp,shield,0,0});}
    public record Loss(float hp,float shield){}
    public Loss exit(float hpAfter,float shieldAfter){
        float[] f=stack.pop();float hp=f[0]-hpAfter,shield=f[1]-shieldAfter;
        if(!stack.isEmpty()){float[] parent=stack.peek();parent[2]+=hp;parent[3]+=shield;}
        return new Loss(Math.max(0,hp-f[2]),Math.max(0,shield-f[3]));
    }
}
