package pvp.pvpbattle;

import java.util.*;
/** Ground-plane outline from the same origin/radius/axis as the server hit. No filled fake hitbox. */
public record DangerSpec(Shape shape,double x,double y,double z,double radius,double yaw,double width) {
    public enum Shape { CIRCLE, SECTOR, STRIP, NOTICE, COLUMN }
    public record Pt(double x,double z){}
    public boolean valid(){return shape!=null&&Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)
        &&Math.abs(x)<=3e7&&Math.abs(z)<=3e7&&Math.abs(y)<8192&&Double.isFinite(radius)&&radius>0&&radius<=128
        &&Double.isFinite(yaw)&&Math.abs(yaw)<=8*Math.PI&&Double.isFinite(width)&&width>=0
        &&(shape==Shape.NOTICE||shape==Shape.CIRCLE||shape==Shape.COLUMN&&width>0&&width<=128||shape==Shape.SECTOR&&width>0&&width<=Math.PI||shape==Shape.STRIP&&width>0&&width<=64);}
    public List<Pt> outline(){if(!valid()||shape==Shape.NOTICE)return List.of();var pts=new ArrayList<Pt>();
        if(shape==Shape.STRIP){double dx=Math.cos(yaw),dz=Math.sin(yaw),sx=-dz*width,sz=dx*width;
            pts.add(new Pt(x+sx,z+sz));pts.add(new Pt(x+sx+dx*radius,z+sz+dz*radius));pts.add(new Pt(x-sx+dx*radius,z-sz+dz*radius));pts.add(new Pt(x-sx,z-sz));pts.add(pts.get(0));}
        else{double arc=shape==Shape.SECTOR?width:Math.PI;int n=Math.max(8,Math.min(96,(int)Math.ceil(2*arc*radius/.9)));
            if(shape==Shape.SECTOR)pts.add(new Pt(x,z));
            for(int i=0;i<=n;i++){double a=yaw-arc+2*arc*i/n;pts.add(new Pt(x+radius*Math.cos(a),z+radius*Math.sin(a)));}if(shape==Shape.SECTOR)pts.add(pts.get(0));}
        return List.copyOf(pts);}
}

