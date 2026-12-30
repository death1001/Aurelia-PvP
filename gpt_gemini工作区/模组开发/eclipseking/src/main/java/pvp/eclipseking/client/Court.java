package pvp.eclipseking.client;

import com.mojang.blaze3d.vertex.*;
import java.io.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import static pvp.eclipseking.client.RegaliaArt.*;

/** Local +Y runs from point to pommel. Texture seams follow the bevels. */
final class Court {
    private record Panel(String map,float[][] v){}
    private static final Map<String,List<Panel>> meshes=new HashMap<>();
    private static final String[] metals={"onyx","platinum","ember","ormolu"};
    private static List<Panel> read(String id){
        var path=new ResourceLocation("eclipseking","models/radiance/"+id+".mesh");
        try(var r=Minecraft.getInstance().getResourceManager().openAsReader(path)){
            var list=new ArrayList<Panel>();
            for(String row;(row=r.readLine())!=null;){
                String[] fields=row.split(" ");
                if(fields.length!=13||list.size()>=320)throw new IOException(id);
                float[][] v=new float[4][3];
                for(int j=0;j<12;j++)v[j/3][j%3]=Float.parseFloat(fields[j+1]);
                list.add(new Panel(metals[Integer.parseInt(fields[0])],v));
            }
            return List.copyOf(list);
        }catch(IOException|RuntimeException bad){
            org.slf4j.LoggerFactory.getLogger(Court.class).error("Invalid court mesh {}",path,bad);
            return List.of();
        }
    }
    static void mesh(PoseStack p,String id,double alpha,boolean solar){
        if(alpha<=.01)return;
        for(var f:meshes.computeIfAbsent(id,Court::read)){
            var v=f.v;
            String mat=solar&&f.map.equals("onyx")?"ember":f.map;
            Radiance.quad(p,mat,false,v[0],v[1],v[2],v[3],0,0,1,1,0xffffff,alpha);
        }
    }

    // Cache one frame only. Clip the UV window at each change of floor height.
    private static final it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap heights=new it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap();
    static void begin(){heights.clear();}
    final Vec3 anchor;
    final PoseStack p;
    Court(PoseStack p,Vec3 anchor){this.p=p;this.anchor=anchor;}
    double floor(double x,double z){
        var level=Minecraft.getInstance().level;
        var pos=BlockPos.containing(anchor.x+x,anchor.y+.01,anchor.z+z);
        long key=pos.asLong();
        if(heights.containsKey(key))return heights.get(key)-anchor.y;
        double y=Double.NaN;
        if(level.hasChunkAt(pos)){
            for(int k:new int[]{-1,0,-2,1,-3}){
                var q=pos.above(k);
                var shape=level.getBlockState(q).getCollisionShape(level,q);
                if(shape.isEmpty())continue;
                double top=q.getY()+shape.max(Direction.Axis.Y);
                if(k==-1&&!level.getBlockState(pos).getCollisionShape(level,pos).isEmpty())continue;
                if(k==0&&!level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty())continue;
                if(k==1&&!level.getBlockState(pos.above(2)).getCollisionShape(level,pos.above(2)).isEmpty())break;
                y=top;break;
            }
        }
        heights.put(key,y);return y-anchor.y;
    }
    double height(double x,double z){double y=floor(x,z);return Double.isFinite(y)?y:0;}
    void stamp(String name,double r,double lift,int tint,double opacity){
        project(name,r,lift,tint,opacity,false);
    }
    void cap(double r,double lift,int tint,double opacity){
        project("impact_r",r,lift,tint,opacity,true);
    }
    private void project(String name,double r,double lift,int tint,double opacity,boolean spherical){
        if(opacity<.01)return;
        int left=(int)Math.floor(anchor.x-r),right=(int)Math.ceil(anchor.x+r);
        for(int row=(int)Math.floor(anchor.z-r);row<anchor.z+r;row++){
            double z=Math.max(-r,row-anchor.z),Z=Math.min(r,row+1-anchor.z);
            for(int col=left;col<right;){
                double x=Math.max(-r,col-anchor.x),h=floor(col+.5-anchor.x,row+.5-anchor.z);
                col++;
                if(!Double.isFinite(h))continue;
                while(col<right&&floor(col+.5-anchor.x,row+.5-anchor.z)==h)col++;
                double X=Math.min(r,col-anchor.x);
                double diameter=2*(spherical?Math.sqrt(Math.max(0,r*r-h*h)):r);
                if(diameter<.01)continue;
                double lo=z,hi=Z;
                if(spherical){
                    double half=diameter*.5;
                    x=Math.max(x,-half);X=Math.min(X,half);
                    lo=Math.max(lo,-half);hi=Math.min(hi,half);
                    if(x>=X||lo>=hi)continue;
                }
                h+=lift;
                Radiance.quad(p,name,false,xyz(x,h,lo),xyz(X,h,lo),xyz(X,h,hi),xyz(x,h,hi),
                    .5+x/diameter,.5+lo/diameter,.5+X/diameter,.5+hi/diameter,tint,opacity);
            }
        }
    }
    float[] at(double r,double a,double lift){
        double x=r*Math.sin(a),z=r*Math.cos(a);
        return xyz(x,height(x,z)+lift,z);
    }
    void rim(double r,double width,double lift,int color,int op,int gaps,double fraction){
        if(op<=0||fraction<=0)return;
        int n=(int)Math.max(64,Math.ceil(r*10));
        if(gaps>0)n=gaps*6;
        for(int i=0;i<n*fraction;i++){
            if(gaps>0&&i%6>=4)continue;
            double a=TAU*i/n,b=TAU*Math.min(fraction,(i+1.)/n);
            var buf=Radiance.batch.getBuffer(Radiance.BODY.get("ormolu"));
            int tint=color==GOLD?0xffffff:color;
            Radiance.vertex(p,buf,at(r-width,a,lift),0,0,tint,op/255.);
            Radiance.vertex(p,buf,at(r,a,lift),1,0,tint,op/255.);
            Radiance.vertex(p,buf,at(r,b,lift),1,1,tint,op/255.);
            Radiance.vertex(p,buf,at(r-width,b,lift),0,1,tint,op/255.);
        }
    }
}
