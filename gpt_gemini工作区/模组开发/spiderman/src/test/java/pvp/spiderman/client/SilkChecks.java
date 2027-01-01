package pvp.spiderman.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.lang.reflect.Proxy;
import java.util.*;
import java.io.*;

public class SilkChecks {
    static final List<Vec3> quad=new ArrayList<>();
    static int count, color, opacity;
    static PrintWriter out;
    static Vec3 eye;
    static Silk setup(Vec3 camera) {
        eye=camera;
        VertexConsumer sink=(VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
            new Class<?>[]{VertexConsumer.class},(proxy,method,args)->{
                switch(method.getName()) {
                    case "vertex" -> quad.add(new Vec3((float)args[1],(float)args[2],(float)args[3]));
                    case "color" -> {
                        color=((int)args[0]<<16)|((int)args[1]<<8)|(int)args[2];
                        opacity+=(int)args[3];
                    }
                    case "endVertex" -> {
                        if(quad.size()==4) {
                            Vec3 a=quad.get(0);
                            double facing=quad.get(1).subtract(a).cross(quad.get(2).subtract(a)).dot(eye.subtract(a));
                            if(!(facing>0)) throw new AssertionError("Back face "+quad);
                            count++;
                            if(out!=null) {
                                out.print(color+" "+opacity/4);
                                for(Vec3 v:quad) out.print(" "+v.x+" "+v.y+" "+v.z);
                                out.println();
                            }
                            quad.clear();
                            opacity=0;
                        }
                    }
                }
                return proxy;
            });
        return new Silk(sink,new Matrix4f(),eye);
    }

    public static void main(String[] args) throws Exception {
        for(int i=0;i<72;i++) {
            Silk s=setup(Silk.radial(i*Math.PI/36,6,i%2==0?2:-2));
            s.line(Vec3.ZERO,new Vec3(.6,1,0),.03,Silk.ICE,210);
        }
        if(count!=216) throw new AssertionError("Missing geometry");
        // Non-homing cosmetic marks remain visible across yaw/pitch; zero motion never yields NaNs.
        for(int i=0;i<24;i++){
            var cam=Silk.radial(i*Math.PI/12,8,2.5);
            var draw=setup(cam);
            int before=count;
            draw.badge(Vec3.ZERO,.28,Silk.ICE,203);
            draw.tug(Vec3.ZERO,new Vec3(.5,1,.2),Silk.GOLD,181);
            if(count<=before)throw new AssertionError("No visual cue");
            before=count;
            draw.tug(Vec3.ZERO,Vec3.ZERO,Silk.ICE,200);
            if(count!=before)throw new AssertionError("Degenerate directional trail");
        }
        Silk dom=setup(new Vec3(2,12,25)); int start=count;
        ClientDomainHandler.dome(dom,Vec3.ZERO,18,420,false);
        int full=count-start; start=count;
        ClientDomainHandler.dome(dom,Vec3.ZERO,18,420,true);
        int reduced=count-start;
        if(reduced<=0 || reduced*2>=full)throw new AssertionError("Reduced particles did not cut visual cost");
        int done=count;
        ClientDomainHandler.dome(dom,Vec3.ZERO,18,0,true);
        if(count!=done)throw new AssertionError("Expired domain should emit nothing");
        try(PrintWriter file=new PrintWriter("build/silk-geometry.txt")) {
            out=file;
            Silk s=setup(new Vec3(0,0,6));
            s.bloom(Vec3.ZERO,1.1,.19,Silk.ICE,214);
            out.println("pull");
            s.cable(new Vec3(-1.6,-.65,0),new Vec3(1,.35,0),5,.15,true);
            s.bloom(new Vec3(1,.35,0),.51,.2,Silk.RED,210);
            out.println("domain");
            s=setup(new Vec3(0,10,26));
            ClientDomainHandler.dome(s,Vec3.ZERO,12,420);
        }
        if(count<1000 || !quad.isEmpty()) throw new AssertionError("Incomplete geometry");
        System.out.println("SilkChecks: "+count+" front-facing quads verified");
    }
}
