package pvp.eastaff.client;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import pvp.eastaff.GateSword;
import static pvp.eastaff.client.Fx.*;
public final class GateSwordRenderer extends EntityRenderer<GateSword> {
    private static final ResourceLocation GATE=new ResourceLocation("eastaff","textures/effect/gate.png");
    public GateSwordRenderer(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=0;}
    public ResourceLocation getTextureLocation(GateSword e){return GATE;}
    public void render(GateSword e,float yaw,float pt,PoseStack stack,MultiBufferSource buf,int light){
        double age=e.age()+pt; if(age<0 || age>44)return;
        boolean inGate=age<e.delay()+.5;
        var face=Vec3.directionFromRotation(0,e.facing());var right=face.cross(Y).normalize();
        if(inGate){
            double a=(age*.13+e.slot()*.6)*(e.slot()%2==0?1:-1),r=.56*Math.min(1,(age+1)/3.0);
            var d=new Draw(buf.getBuffer(MAT[0]),stack.last(),Vec3.ZERO);
            d.sprite(Vec3.ZERO,right.scale(Math.cos(a)*r).add(Y.scale(Math.sin(a)*r)),Y.scale(Math.cos(a)*r).subtract(right.scale(Math.sin(a)*r)),0xffd578,.95f);
        }
        Vec3 motion=e.position().subtract(e.xOld,e.yOld,e.zOld);
        var axis=!inGate&&motion.lengthSqr()>.00001?motion.normalize():face;
        Vec3 side=axis.cross(Y);if(side.lengthSqr()<.001)side=right;side=side.normalize();var normal=side.cross(axis).normalize();
        var d=new Draw(buf.getBuffer(Effects.LIGHT),stack.last(),Vec3.ZERO);
        double gain=inGate?Math.min(1,(age+1)/4):1;var heel=axis.scale(-.32*gain);var tip=axis.scale(.78*gain);
        Treasury.segment(d,heel,axis.scale(.41*gain),side,normal,.085,.061,0xffae35,1);
        Treasury.segment(d,axis.scale(.41*gain),tip,side,normal,.061,.003,0xffe268,1);
        Treasury.segment(d,heel.subtract(side.scale(.17)),heel.add(side.scale(.17)),axis,normal,.04,.025,0xff9b24,1);
        Treasury.segment(d,heel.subtract(axis.scale(.23)),heel,side,normal,.035,.045,0xff992d,1);
    }
}