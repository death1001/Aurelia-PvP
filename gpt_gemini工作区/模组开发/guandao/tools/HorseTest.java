package pvp.guandao.client;

import java.util.Arrays;
import javax.imageio.ImageIO;
import java.io.File;
import static java.lang.Math.*;
import static pvp.guandao.client.Dragon.*;

public class HorseTest extends Preview {
    void horse(double t,double r){
        Arrays.fill(depth,-10000);
        for(int y=0;y<H;y++)Arrays.fill(pix,y*W,(y+1)*W,0x081321+0x010101*(y*12/H));
        angle=1.24+.26*sin(.18*t);scale=266-48*r;cy=1.12+.28*r;cz=-.13;
        new RedHare(this,t,r,true).draw();
    }
    public static void main(String[] args)throws Exception{
        var p=new HorseTest();
        boolean airborne=false;
        for(int i=0;i<420;i++){
            var horse=new RedHare(p,i*.02,0,true);
            double contacts=0;
            for(int j=0;j<4;j++){
                var leg=horse.solve(j);
                if(abs(leg.bend().sub(leg.joint()).len()-.554)>.0001||leg.hoof().y()<.081)throw new AssertionError();
                contacts+=leg.contact();
            }
            airborne|=contacts==0;
        }
        if(!airborne)throw new AssertionError();
        for(int j=0;j<4;j++){
            double t=RedHare.CYCLE*RedHare.CONTACT[j];
            var a=new RedHare(p,t+.18,0,true).solve(j);
            var b=new RedHare(p,t+.42,0,true).solve(j);
            if(abs(a.hoof().z()-b.hoof().z()-.36)>.01||abs(a.hoof().y()-.082)>.01)throw new AssertionError("stance "+j);
        }
        p.horse(4.5,0);
        ImageIO.write(p.im,"png",new File("red-hare.png"));
        if(args.length==0)return;
        byte[] rgb=new byte[W*H*3];
        for(int i=0;i<180;i++){
            p.horse(min(i*.18,24.12),smooth((i-134)/22.));
            int n=0;
            for(int col:p.pix){rgb[n++]=(byte)(col>>16);rgb[n++]=(byte)(col>>8);rgb[n++]=(byte)col;}
            System.out.write(rgb);
        }
    }
}
