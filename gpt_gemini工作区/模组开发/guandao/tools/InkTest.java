package pvp.guandao.client;
import java.util.*;
import java.io.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import static java.lang.Math.*;
import static pvp.guandao.client.Dragon.*;

public class InkTest extends Preview implements Ink.Canvas {
    static BufferedImage atlas;
    record Face(V a,V b,V c,V d,int rgb,double alpha,int tile,double z){}
    final List<Face> scene=new ArrayList<>();
    public void quad(V a,V b,V c,V d,int color,double alpha,int tile){
        for(V p:new V[]{a,b,c,d})if(!Double.isFinite(p.len())||p.len()>64)throw new AssertionError(p);
        if(!Double.isFinite(alpha)||tile<0||tile>=16)throw new AssertionError();
        if(alpha<.01)return;
        a=project(a);b=project(b);c=project(c);d=project(d);
        scene.add(new Face(a,b,c,d,color,alpha,tile,a.z()+b.z()+c.z()+d.z()));
    }
    @Override V project(V v){
        double x=cos(angle)*v.x()+sin(angle)*v.z(),z=-sin(angle)*v.x()+cos(angle)*v.z(),y=v.y()-cy;
        return new V(W*.5+x*scale,H*.5-(y*.846-z*.533)*scale,y*.533+z*.846);
    }
    void shade(Face f,V a,V b,V c,boolean second){
        V v=b.sub(a),u=c.sub(a);
        double det=v.x()*u.y()-v.y()*u.x();
        if(abs(det)<.00001)return;
        int left=max(0,(int)min(a.x(),min(b.x(),c.x()))),right=min(W-1,(int)max(a.x(),max(b.x(),c.x())));
        int bottom=min(H-1,(int)max(a.y(),max(b.y(),c.y())));
        for(int y=max(0,(int)min(a.y(),min(b.y(),c.y())));y<=bottom;y++)
        for(int x=left;x<=right;x++){
            double i=((x-a.x())*u.y()-(y-a.y())*u.x())/det;
            double j=((y-a.y())*v.x()-(x-a.x())*v.y())/det;
            if(i<0||j<0||i+j>1)continue;
            int tx=1+(int)(125*(second?i:i+j)),ty=1+(int)(125*(second?i+j:j));
            double opacity=(atlas.getRGB(tx+128*(f.tile%4),ty+128*(f.tile/4))>>>24)*f.alpha/255.;
            if(opacity>.008)pix[x+y*W]=tint(pix[x+y*W],1-opacity)+tint(f.rgb,opacity);
        }
    }
    void renderZ(double t){
        scene.clear();
        angle=.47;cy=1;scale=94;
        for(int y=0;y<H;y++)Arrays.fill(pix,y*W,(y+1)*W,0x081221+0x010101*(y*14/H));
        for(int i=-9;i<=9;i++){
            line(new V(i,0,-10),new V(i,0,10),X.mul(.005),0x34505c,.41,0);
            line(new V(-10,0,i),new V(10,0,i),Ink.Z.mul(.005),0x34505c,.41,0);
        }
        if(t<5)Ink.charge(this,t,3);
        if(t>=8&&t<13)Ink.charge(this,t-8,3);
        if(t>=5&&t<17)Ink.sweep(this,t-5,false,3);
        if(t>=13)Ink.sweep(this,t-13,true,3);
        new Dragon(1,0,true).draw(mesh(.92),t,true);
        scene.sort(Comparator.comparingDouble(Face::z));
        for(Face f:scene){shade(f,f.a,f.b,f.c,false);shade(f,f.a,f.c,f.d,true);}
    }
    public static void main(String[] args)throws Exception{
        atlas=ImageIO.read(new File("src/main/resources/assets/guandao/textures/effect/ink.png"));
        var p=new InkTest();
        for(int i=0;i<90;i++){
            p.scene.clear();p.scale=1;
            double t=i*.25;
            Ink.blade(p,t,i%4,t,3);
            Ink.awakening(p,t%15);
            Ink.cloud(p,t);
            Ink.impact(p,t%8,true,3);
            Ink.trail(p,X,UP,Ink.Z,X,.6,3,3);
        }
        p.renderZ(15.15);
        ImageIO.write(p.im,"png",new File("sweep.png"));
        if(args.length==0)return;
        byte[] rgb=new byte[W*H*3];
        for(int i=0;i<150;i++){
            p.renderZ(i/6.);
            int k=0;
            for(int c:p.pix){rgb[k++]=(byte)(c>>16);rgb[k++]=(byte)(c>>8);rgb[k++]=(byte)c;}
            System.out.write(rgb);
        }
    }
}

