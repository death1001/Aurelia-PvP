package pvp.malga;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static pvp.malga.Art.*;

/** Horizontal openwork decal inside the synchronized impact footprint. */
final class ForgeSeal {
    static void draw(BufferBuilder buf, Matrix4f matrix, Vec3 eye, float sub, java.util.List<Duke> actors){
        boolean begun=false;
        for(Duke b:actors){
            var t=b.cast();
            if(of(t)!=QUAKE)continue;
            double dt=b.age()+sub-QUAKE.hit;
            if(dt< -12||dt>=9)continue;
            Vec3 c=vec(t,"center").subtract(eye).add(0,.042,0);
            if(c.lengthSqr()>48*48)continue;
            if(!begun){
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0,Malga.id("effeks/ducal_seal.png"));
                buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
                begun=true;
            }
            double r=t.getDouble("r")*.93;
            int alpha=(int)(235*Math.min(1,Math.min((dt+12)/6,(9-dt)/8)));
            Vec3 u=Arena.ray(dt*.034).scale(r),v=new Vec3(-u.z,0,u.x);
            for(int i=0;i<4;i++){
                int x=i==1||i==2?1:0,z=i>=2?1:0;
                Vec3 q=c.add(u.scale(2*x-1)).add(v.scale(2*z-1));
                buf.vertex(matrix,(float)q.x,(float)q.y,(float)q.z).uv(x,z).color(255,255,255,alpha).endVertex();
            }
        }
        if(begun)BufferUploader.drawWithShader(buf.end());
    }
}
