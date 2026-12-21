package pvp.joker.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import pvp.joker.entity.CardSweep;
import java.lang.reflect.Proxy;

public final class CarnivalChecks {
    private static int vertices,uvs,colors,checks;

    static void require(boolean pass,String label) {
        if(!pass) throw new AssertionError(label);
        checks++;
    }

    static void sweepChecks() {
        Vec3 start=new Vec3(0,1,0), end=new Vec3(60,1,0);
        AABB box=new AABB(19.7,0,-.3,20.3,1.8,.3);
        var hit=CardSweep.contact(start,end,box).orElseThrow();
        require(Math.abs(hit.x-19.45)<1e-6,"60 block sweep");
        require(CardSweep.contact(start,new Vec3(12,1,0),box).isEmpty(),"wall before target");
        require(CardSweep.contact(start,hit,box.move(12,0,0)).isEmpty(),"farther target excluded");
        require(CardSweep.contact(start,hit,box.move(-9,0,0)).isPresent(),"nearer target preferred");
        require(CardSweep.contact(start,end,box.move(0,0,2)).isEmpty(),"off axis");
        require(CardSweep.contact(start,end,box.move(-20,0,0)).orElseThrow().equals(start),"overlap");
        require(CardSweep.contact(start,start,box).isEmpty(),"zero distance");
        require(CardSweep.contact(end,start,box).isPresent(),"reverse");
        require(CardSweep.contact(start,new Vec3(0,4,0),box.move(-20,2,0)).isPresent(),"vertical");
        require(CardSweep.contact(start,new Vec3(3,1,3),box.move(-18,0,2)).isPresent(),"diagonal");
        for(int i=0;i<50;i++) {
            Vec3 a=start.add(i/3*3,0,0);
            require(CardSweep.contact(a,a.add(3,0,0),box.move(i-20,0,0)).isPresent(),"3 block sweep "+i);
        }
    }

    public static void main(String[] args) {
        sweepChecks();
        VertexConsumer sink=(VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
                new Class<?>[]{VertexConsumer.class},(proxy,method,v)->{
            switch(method.getName()) {
                case "vertex" -> {
                    for(int i=1;i<4;i++) if(!Float.isFinite((float)v[i])) throw new AssertionError("nonfinite");
                    vertices++;
                }
                case "uv" -> {
                    for(Object o:v) if(!((float)o>0 && (float)o<1)) throw new AssertionError("atlas");
                    uvs++;
                }
                case "color" -> {
                    for(Object o:v) if((int)o<0 || (int)o>255) throw new AssertionError("channel");
                    colors++;
                }
            }
            return proxy;
        });
        for(int i=0;i<24;i++) {
            Carnival art=new Carnival(sink,new Matrix4f(),Carnival.polar(i*Math.PI/12,i%2==0?5:52,i%3==0?1:9));
            int before=vertices;
            art.stage(Vec3.ZERO,12,i==0?0:i==23?599:i*21, i==23?1:600-i*21);
            require(vertices>before+300,"domain");
            before=vertices;
            art.flight(new Vec3(0,3,0),i%4,6);
            art.dance(Vec3.ZERO,i*8,210);
            art.confetti(Vec3.ZERO,.55,1,12,true);
            require(vertices>before+200,"card and dance");
        }
        require(vertices==colors && colors==uvs && vertices%4==0,"complete textured quads");
        System.out.println("CarnivalChecks: "+checks+" checks, "+vertices/4+" quads");
    }
}
