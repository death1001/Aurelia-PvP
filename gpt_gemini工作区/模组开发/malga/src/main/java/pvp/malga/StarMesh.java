package pvp.malga;

import java.util.Random;
import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.util.Mth;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static pvp.malga.Art.*;
import static pvp.malga.Malga.id;

final class StarMesh {
    private record Hull(Vec3[] vertices,int[][] faces){}
    private static Hull load(String name){
        try(var in=StarMesh.class.getResourceAsStream("/assets/malga/star/"+name+".json")){
            var json=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonArray();
            var coords=json.get(0).getAsJsonArray();var faces=json.get(1).getAsJsonArray();
            Vec3[] v=new Vec3[coords.size()];int[][] f=new int[faces.size()][3];
            for(int i=0;i<v.length;i++){
                var p=coords.get(i).getAsJsonArray();
                v[i]=new Vec3(p.get(0).getAsDouble(),p.get(1).getAsDouble(),p.get(2).getAsDouble());
            }
            for(int i=0;i<f.length;i++)for(int j=0;j<3;j++)f[i][j]=faces.get(i).getAsJsonArray().get(j).getAsInt();
            return new Hull(v,f);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static final Vec3 UP=new Vec3(0,1,0);
    private static final Hull NEAR=load("near"),FAR=load("distant");
    private final BufferBuilder buf=Tesselator.getInstance().getBuilder();
    private final Matrix4f matrix;
    private final Vec3 eye,gate;
    private final boolean cave;
    final Vec3 center;
    final double radius,floor;
    private final float time;
    private final int seed;
    private final Hull hull;
    private double opacity;
    static double clamp(double x){return Mth.clamp(x,0,1);}
    StarMesh(CompoundTag t,float time,Matrix4f matrix,Vec3 eye){
        cave=t.getBoolean("court");this.eye=eye;this.matrix=matrix;this.time=time;seed=t.getInt("seed");
        floor=vec(t,"center").y;
        radius=t.getDouble("radius");
        gate=vec(t,"center").add(0,t.getDouble("sky"),0);
        hull=eye.distanceTo(vec(t,"center"))>88?FAR:NEAR;
        double height=t.getDouble("sky");
        double bottom=height-.34*radius;
        double y=time<=25?height+radius*(1.04-.85*clamp((time-10)/15))
            :time<=54?height+radius*(.19-.53*(time-25)/29)
            :bottom-(bottom-radius*1.015)*Math.pow(clamp((time-54)/18),2.1);
        center=vec(t,"center").add(0,y,0);
    }
    Vec3 hook(Vec3 direction,int i){
        Vec3 aim=direction.cross(UP).scale(i%2==0?.62:-.62).add(direction.scale(i<2?-.42:.42)).add(0,-.66,0);
        Vec3 best=hull.vertices[0];double dist=100;
        for(Vec3 v:hull.vertices){
            double d=v.distanceToSqr(aim);
            if(d<dist){best=v;dist=d;}
        }
        return center.add(best.scale(radius));
    }
    private int encode(double x){return (int)Math.round((.5+x/2.4)*255);}
    private void vertex(Vec3 p,Vec3 local,int mode,double light){
        if(cave&&mode==0)p=new Vec3(p.x,Mth.clamp(p.y,floor+.035,gate.y+.08),p.z);
        buf.vertex(matrix,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
            .color(encode(local.x),encode(local.y),encode(local.z),(int)(255*clamp(opacity)))
            .uv(mode,(float)light).endVertex();
    }
    private void tri(Vec3 a,Vec3 b,Vec3 c,double l){
        vertex(a,Vec3.ZERO,1,l);vertex(b,Vec3.ZERO,1,l);vertex(c,Vec3.ZERO,1,l);
    }
    private void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,double l){tri(a,b,c,l);tri(a,c,d,l);}
    private void ring(double r,double width,double y,int segments,int gaps,double rotation){
        for(int i=0;i<segments;i++){
            if(gaps!=0&&i%gaps==0)continue;
            Vec3 a=Arena.ray(rotation+Math.PI*2*i/segments),b=Arena.ray(rotation+Math.PI*2*(i+1)/segments);
            Vec3 o=gate.add(0,y,0),u=o.add(a.scale(r)),v=o.add(b.scale(r));
            quad(u,v,v.add(b.scale(width)),u.add(a.scale(width)),.9);
            quad(u,v,v.add(0,-width,0),u.add(0,-width,0),.34);
        }
    }
    private void stroke(Vec3 a,Vec3 b,double w){
        Vec3 d=b.subtract(a).cross(UP).normalize().scale(w);
        quad(a.add(d),b.add(d),b.subtract(d),a.subtract(d),.67);
    }
    private void inscriptions(double r){
        ring(r*1.27,r*.033,-r*.12,96,6,-time*.012);
        ring(r*1.48,r*.023,-r*.15,128,8,time*.009);
        ring(r*.87,r*.042,r*.14,96,4,time*.035);
        for(int i=0;i<24;i++){
            Vec3 d=Arena.ray(i*Math.PI/12-time*.012),x=d.cross(UP).scale(.058*r);
            Vec3 c=gate.add(d.scale(1.38*r)).add(0,-r*.14,0),y=d.scale(.071*r);
            stroke(c.subtract(y),c.add(y),r*.009);
            for(int k:new int[]{-1,1}){
                Vec3 q=c.add(x.scale(k));
                stroke(q,c.add(y),r*.008);
                if(i%3!=1)stroke(q,c.subtract(y),r*.008);
                if(i%3!=0)stroke(q,q.subtract(y),r*.008);
            }
        }
    }
    private void portal(){
        double spread=clamp(time/5)*clamp((78-time)/19);
        if(spread<=0)return;
        double r=radius*1.32*spread;
        double gape=.035+.965*Math.pow(clamp(time/13),1.65);
        opacity=clamp(time/6)*clamp((78-time)/9);
        for(int i=0;i<96;i++){
            Vec3 a=Arena.ray(i*Math.PI/48),b=Arena.ray((i+1)*Math.PI/48);
            // Paired jagged lips open along local Z. Depth comes from a recessed throat.
            double ra=r*(1+.055*Math.sin(i*Math.PI*11/48+time*.23));
            double rb=r*(1+.055*Math.sin((i+1)*Math.PI*11/48+time*.23));
            Vec3 x=gate.add(a.x*ra,0,a.z*ra*gape),y=gate.add(b.x*rb,0,b.z*rb*gape);
            Vec3 u=x.add(0,-(.4+.9*Math.pow(Math.sin(i*.785398),4))*gape,0);
            Vec3 v=y.add(0,-(.4+.9*Math.pow(Math.sin((i+1)*.785398),4))*gape,0);
            quad(x,y,v,u,.65+.3*Math.cos(i*.392699+time*.2));
            vertex(gate.add(0,4*gape,0),Vec3.ZERO,2,1);
            vertex(x,a,2,1);
            vertex(y,b,2,1);
        }
        opacity*=clamp((time-6)/7);
        if(opacity<=0)return;
        for(int j=0;j<48;j++){
            double theta=j*Math.PI/24+time*.012;
            Vec3 foot=gate.add(Arena.ray(theta).scale(r*1.07)).add(0,-.6,0);
            Vec3 next=gate.add(Arena.ray(theta+Math.PI/24).scale(r*1.07)).add(0,-.6,0);
            Vec3 tip=gate.add(Arena.ray(theta+Math.PI/48).scale(r*(j%2==0?1.41:1.22))).add(0,j%2==0?-2.6:-1,0);
            stroke(foot,tip,r*.006);
            stroke(next,tip,r*.006);
            double phase=(j*.618+time*.043)%1;
            Vec3 ember=foot.add(0,-phase*phase*r*.6,0);
            Vec3 w=Arena.ray(theta+1.57).scale(.13*(1-phase));
            tri(ember.add(w),ember.subtract(w),ember.add(0,.3+phase*1.7,0),.96);
        }
        inscriptions(r);ring(r,r*.028,0,96,0,0);
        ring(r*1.09,r*.043,.9,96,8,time*.018);
        ring(r*1.19,r*.012,-.4,128,4,-time*.024);
        for(int i=0;i<16;i++){
            Vec3 d=Arena.ray(i*Math.PI/8+time*.018),side=d.cross(UP);
            Vec3 p=gate.add(d.scale(r*1.12));
            Vec3 a=p.add(side.scale(.055*r)),b=p.subtract(side.scale(.055*r));
            Vec3 tip=p.add(0,-r*(i%2==0?.23:.12),0);
            tri(a,b,tip,.57);tri(a,b,p.add(0,r*.1,0),1);
            tri(a,p.add(d.scale(r*.05)),tip,1);
        }
    }
    private static final Hull[] chips={load("chip0"),load("chip1"),load("chip2"),load("chip3")};
    static void preload(){
        if(NEAR.faces.length!=1280||FAR.faces.length!=320||chips.length!=4)
            throw new IllegalStateException("malga star LOD");
    }
    private void rock(){
        if(time<10||time>=105)return;
        double split=clamp((time-77)/28);
        if(time<84){
            opacity=clamp((84-time)/6);
            for(int[] f:hull.faces){
                Vec3 a=hull.vertices[f[0]],b=hull.vertices[f[1]],c=hull.vertices[f[2]];
                Vec3 n=b.subtract(a).cross(c.subtract(a)).normalize();
                if(n.dot(eye.subtract(center.add(a.scale(radius))))<0)continue;
                double light=.32+.78*Math.abs(n.dot(new Vec3(.43,-.74,-.5)));
                for(int k:f){
                    Vec3 v=hull.vertices[k];
                    vertex(center.add(v.scale(radius*(1-split*.38))),v,0,light);
                }
            }
        }
        if(split<=0)return;
        var rng=new Random(seed);
        opacity=clamp(split*6)*clamp((105-time)/12);
        for(int i=0;i<48;i++){
            double h=(i+.5)/24-1,a=i*2.399963+seed*.00001;
            Vec3 n=Arena.ray(a).scale(Math.sqrt(1-h*h)).add(0,h,0);
            double size=(.115+.285*Math.pow(rng.nextDouble(),1.4))*(1-.73*split);
            Vec3 o=center.add(n.scale(radius*(.84+split*(.32+rng.nextDouble())))).add(0,6*split-29*split*split,0);
            o=new Vec3(o.x,Math.max(o.y,center.y-radius+size*radius*.72),o.z);
            Hull chip=chips[i%4];
            Vec3[] vs=new Vec3[chip.vertices.length];
            for(int k=0;k<vs.length;k++)vs[k]=chip.vertices[k].xRot((float)(i+split*4)).yRot((float)(a+split*3)).scale(size);
            for(int[] f:chip.faces){
                Vec3 u=vs[f[0]],v=vs[f[1]],w=vs[f[2]];
                Vec3 normal=v.subtract(u).cross(w.subtract(u)).normalize();
                if(normal.dot(eye.subtract(o.add(u.scale(radius))))<0)continue;
                for(int k:f)vertex(o.add(vs[k].scale(radius)),n.scale(.75).add(vs[k]),0,.3+Math.abs(normal.y));
            }
            Vec3 e=o.add(n.scale(radius*.36));
            if(e.distanceToSqr(eye)>36)tri(e,e.add(0,1.5,0),e.add(.47,0,.37),.94);
        }
    }
    void draw(boolean sky){
        var shader=DukeClient.inferno;
        if(shader==null)return;
        RenderSystem.setShader(()->shader);
        RenderSystem.setShaderTexture(0,id("star/basalt.png"));
        shader.safeGetUniform("Age").set(time);
        shader.safeGetUniform("Rim").set((float)((gate.y-center.y)/radius));
        buf.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR_TEX);
        if(sky&&!cave){
            opacity=.77*clamp(time/32)*clamp((99-time)/23);
            for(int[] f:FAR.faces)for(int k:f){
                Vec3 v=FAR.vertices[k];vertex(eye.add(v.scale(32)),v,3,1);
            }
        }
        portal();
        var under=buf.endOrDiscardIfEmpty();
        if(under!=null)BufferUploader.drawWithShader(under);
        RenderSystem.depthMask(time<97&&eye.distanceTo(center)>radius+18);
        try{
            buf.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR_TEX);
            rock();
            var mesh=buf.endOrDiscardIfEmpty();
            if(mesh!=null)BufferUploader.drawWithShader(mesh);
        }finally{RenderSystem.depthMask(false);}
    }
}
