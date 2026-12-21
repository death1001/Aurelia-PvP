package pvp.guandao.client;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static pvp.guandao.client.Dragon.*;
public class RushTest extends FinaleTest {
    Ink.Canvas offset(double dz){
        V delta=Ink.Z.mul(dz);
        return (a,b,c,d,col,alpha,tile)->quad(a.add(delta),b.add(delta),c.add(delta),d.add(delta),col,alpha,tile);
    }
    void rush(double t){
        scene.clear();
        double d=t-10,k=smooth(d/6);
        angle=1.19-.5*k;
        scale=169-86*k;cy=1.33+.48*k;cz=.33+1.45*k;pitch=.17+.09*k;
        for(int y=0;y<H;y++)Arrays.fill(pix,y*W,(y+1)*W,0x060f1b+0x010201*(y*11/H));
        for(int i=-27;i<=27;i++){
            double pos=i-1.5*min(10,t);
            line(new V(i,0,-15),new V(i,0,18),X.mul(.007),0x386677,.39,0);
            line(new V(-15,0,pos),new V(15,0,pos),Ink.Z.mul(.007),0x386677,.39,0);
        }
        if(t<10){
            for(int i=1;i<=3;i++)if(t>i)
                General.echo(offset(-1.5*i),1,5,.19/i);
            for(int i=0;i<=min(7,t);i++){
                V a=new V(.29,.038,-1.27-1.5*i);
                line(a,a.sub(Ink.Z.mul(1.5)),X.mul(.087),GOLD,1-i*.12,2);
                for(int l=0;l<8;l++){
                    double h=Ink.seed(i*8+l);
                    V p=a.add(new V((h-.5)*1.4,h*.86,-Ink.seed(l)*1.43));
                    line(p,p.add(new V(.13,h*.27,-.35)),UP.mul(.039),l%2==0?GOLD:0xff7031,1-i*.12,5);
                }
            }
        }
        if(d<8)new RedHare(mesh(.8*(1-smooth((d-3)/5))),min(t,10),smooth(d/4),true).draw();
        if(d>=0&&d<9){
            Finale.lift(this,d,3);
            new Dragon(5,0,true).draw(mesh(.94),d,true);
        }
        if(d>=9){
            double a=d-9;
            if(a<4)General.echo(this,1,5,.28*(1-a/4));
            Finale.cut(this,a,true,3);
            new Dragon(4,0,true).draw(mesh(.91),a,true);
        }
        scene.sort(Comparator.comparingDouble(Face::z));
        for(Face f:scene){shade(f,f.a(),f.b(),f.c(),false);shade(f,f.a(),f.c(),f.d(),true);}
    }
    public static void main(String[] args)throws Exception{
        atlas=ImageIO.read(new File("src/main/resources/assets/guandao/textures/effect/ink.png"));
        var p=new RushTest();
        byte[] rgb=new byte[W*H*3];
        for(int i=0;i<150;i++){
            p.rush(i/5.);
            int n=0;
            for(int col:p.pix){rgb[n++]=(byte)(col>>16);rgb[n++]=(byte)(col>>8);rgb[n++]=(byte)col;}
            System.out.write(rgb);
        }
    }
}
