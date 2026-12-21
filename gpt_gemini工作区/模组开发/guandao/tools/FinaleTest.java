package pvp.guandao.client;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static pvp.guandao.client.Dragon.*;
public class FinaleTest extends InkTest {
    double pitch;
    @Override V project(V v){
        double x=cos(angle)*v.x()+sin(angle)*(v.z()-cz);
        double z=-sin(angle)*v.x()+cos(angle)*(v.z()-cz);
        double y=v.y()-cy;
        return new V(W*.5+x*scale,H*.5-(y*cos(pitch)-z*sin(pitch))*scale,y*sin(pitch)+z*cos(pitch));
    }
    void draw(double t,boolean portrait){
        scene.clear();
        double k=smooth((t-18)/11);
        angle=portrait?-.075:-.12+1.22*k;
        scale=portrait?42:34-4*k;
        pitch=.15+.22*k;cy=portrait?6.4:7.6-3.53*k;cz=portrait?-3:1+8*k;
        for(int y=0;y<H;y++)Arrays.fill(pix,y*W,(y+1)*W,0x060f1b+0x010201*(y*11/H));
        for(int i=-24;i<=24;i++){
            line(new V(i,0,-14),new V(i,0,27),X.mul(.009),0x386677,.24,0);
            line(new V(-24,0,i),new V(24,0,i),Ink.Z.mul(.009),0x386677,.24,0);
        }
        Finale.charge(this,t,true,3,58);
        Finale.rift(this,t,24,true,3,z->0);
        new Dragon(6,24,true).draw(mesh(.97),t,true);
        scene.sort(Comparator.comparingDouble(Face::z));
        for(Face f:scene){shade(f,f.a(),f.b(),f.c(),false);shade(f,f.a(),f.c(),f.d(),true);}
    }
    public static void main(String[] args)throws Exception{
        atlas=ImageIO.read(new File("src/main/resources/assets/guandao/textures/effect/ink.png"));
        var p=new FinaleTest();
        for(int q=1;q<=3;q++)for(int i=0;i<60;i++){
            p.scene.clear();p.scale=1;
            Finale.charge(p,i,true,q,58);Finale.lift(p,i%10,q);Finale.cut(p,i%12,true,q);
            General.echo(p,1,i%12,.22);General.echo(p,2,i%10,.21);
            if(p.scene.size()>3800)throw new AssertionError(p.scene.size());
            for(double range:new double[]{0,.75,4.12,24}){
                double limit=Finale.progress(range,i);
                Finale.rift((a,b,c,d,col,alpha,tile)->{
                    for(V v:new V[]{a,b,c,d})if(!Double.isFinite(v.len())||v.z()>limit+1.5)throw new AssertionError(v);
                },i+24,range,true,q,z->0);
            }
        }
        for(int q=1;q<=3;q++){
            int peak=0;
            for(int i=0;i<62;i++){
                p.scene.clear();
                Finale.charge(p,i,true,q,62);
                Finale.rift(p,i,24,true,q,z->0);
                var model=new Dragon(6,24,true);
                if(q==1)model.silhouette(p.mesh(.86),i);
                else model.draw(p.mesh(.86),i,q==3);
                peak=max(peak,p.scene.size());
            }
            if(peak>3600)throw new AssertionError("geometry budget "+peak);
            System.err.println("quality="+q+" peak="+peak);
        }
        p.draw(12.8,true);ImageIO.write(p.im,"png",new File("general.png"));
        p.draw(33,false);ImageIO.write(p.im,"png",new File("rift.png"));
        if(args.length==0)return;
        byte[] rgb=new byte[W*H*3];
        for(int i=0;i<180;i++){
            p.draw(i/3.,false);int n=0;
            for(int c:p.pix){rgb[n++]=(byte)(c>>16);rgb[n++]=(byte)(c>>8);rgb[n++]=(byte)c;}
            System.out.write(rgb);
        }
    }
}


