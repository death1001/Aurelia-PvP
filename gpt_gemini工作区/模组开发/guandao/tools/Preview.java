package pvp.guandao.client;

import java.awt.image.*;
import javax.imageio.ImageIO;
import java.io.*;
import java.util.*;
import static java.lang.Math.*;
import pvp.guandao.client.Dragon.V;

/** Offline orthographic depth-buffer preview of the runtime mesh. */
public class Preview implements Dragon.Mesh {
    static final int W=1280,H=720;
    final BufferedImage im=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
    final int[] pix=((DataBufferInt)im.getRaster().getDataBuffer()).getData();
    final double[] depth=new double[W*H];
    double scale,angle,cy,cz;
    V project(V v){
        double x=cos(angle)*v.x()+sin(angle)*(v.z()-cz);
        double z=-sin(angle)*v.x()+cos(angle)*(v.z()-cz);
        double y=v.y()-cy;
        return new V(W*.5+x*scale,H*.5-(y*.971-z*.239)*scale,y*.239+z*.971);
    }
    void tri(V a,V b,V c,int col){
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
            int k=x+y*W;double z=a.z()+i*v.z()+j*u.z();
            if(z>depth[k]){depth[k]=z;pix[k]=col;}
        }
    }
    public void face(V a,V b,V c,V d,int col){
        for(V v:new V[]{a,b,c,d})if(!Double.isFinite(v.len()))throw new AssertionError();
        V p=project(a),q=project(b),r=project(c),s=project(d);
        tri(p,q,r,col);tri(p,r,s,col);
    }
    void render(Dragon model,double t,boolean detail){
        Arrays.fill(depth,-10000);
        for(int y=0;y<H;y++)Arrays.fill(pix,y*W,(y+1)*W,0x071122+0x010201*(y*10/H));
        if(detail){angle=.84;scale=81;cy=1.36;cz=9.8;}
        else if(model.kind==1){angle=.48;scale=99;cy=1.2;cz=0;}
        else if(model.kind==5){angle=.89;scale=86;cy=3;cz=1;}
        else{
            double k=Dragon.smooth((t-18)/11);
            angle=.58+.76*k;scale=64-23*k;cy=2.7;cz=12*k;
        }
        model.draw(this,t,true);
    }
    void poses()throws Exception{
        var in=new DataInputStream(new BufferedInputStream(new FileInputStream("build/poses.bin")));
        int[][] faces={{0,2,3,1},{4,5,7,6},{0,1,5,4},{2,6,7,3},{0,4,6,2},{1,3,7,5}};
        byte[] rgb=new byte[W*H*3];
        int frame=0;
        while(in.available()>0){
            Arrays.fill(depth,-10000);
            for(int row=0;row<H;row++)Arrays.fill(pix,row*W,(row+1)*W,0x071122+0x010201*(row*10/H));
            int n=in.readInt();angle=in.readFloat();scale=172;cy=.84;cz=0;
            for(int j=0;j<n;j++){
                int c=in.readInt();
                V[] pts=new V[8];
                for(int k=0;k<8;k++)pts[k]=new V(in.readFloat(),in.readFloat(),in.readFloat());
                for(int[] f:faces){
                    V a=pts[f[0]],b=pts[f[1]],d=pts[f[3]];
                    V normal=b.sub(a).cross(d.sub(a)).unit();
                    double light=.62+.38*abs(normal.dot(new V(-.4,.72,.55)));
                    face(a,b,pts[f[2]],d,Dragon.tint(c,light));
                }
            }
            int k=0;
            for(int c:pix){rgb[k++]=(byte)(c>>16);rgb[k++]=(byte)(c>>8);rgb[k++]=(byte)c;}
            System.out.write(rgb);
            frame++;
        }
    }
    public static void main(String[] args)throws Exception{
        var p=new Preview();
        if(args.length>0&&args[0].equals("poses")){p.poses();return;}
        var c=new Dragon(6,24,true);
        p.render(c,33,true);
        ImageIO.write(p.im,"png",new File("dragon.png"));
        if(args.length==0)return;
        byte[] rgb=new byte[W*H*3];
        for(var m:new Dragon[]{new Dragon(1,0,true),new Dragon(5,0,true),c}){
            for(int i=0;i<m.end()*4;i++){
                p.render(m,i*.25,false);
                int n=0;
                for(int col:p.pix){rgb[n++]=(byte)(col>>16);rgb[n++]=(byte)(col>>8);rgb[n++]=(byte)col;}
                System.out.write(rgb);
            }
        }
    }
}
