package pvp.thanos.client;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.io.File;
import javax.imageio.ImageIO;

/** Offline orthographic proof of the actual client mesh, NOT a gameplay screenshot.
 * Run in the mod root. Writes the runtime neutral facet lookup and one contact sheet. */
public final class GemProof{
 record Face(Path2D path,int col,float alpha,double depth){}
 static final double[] scale={38,80,75,70,12.5,7.8};
 static final int[] kind={1,3,5,7,9,11}, ages={4,5,3,3,1,5}, lives={8,10,10,9,3,14};
 public static void main(String[] args)throws Exception{
  BufferedImage tex=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
  for(int y=0;y<32;y++)for(int x=0;x<32;x++){double u=x/31.,v=y/31.;
   double rim=Math.exp(-Math.pow((v-.14)/.046,2)),grain=.018*Math.sin(13*u+17*v);
   int shade=(int)(255*Math.min(1,.79+.13*(1-v)+.08*rim+grain)),al=(int)(255*(.80+.2*Math.sin(Math.PI*v)));
   tex.setRGB(x,y,(al<<24)|(shade<<16)|(shade<<8)|shade);}
  File tf=new File("src/main/resources/assets/thanos/textures/effect/player_gem_facet.png");tf.getParentFile().mkdirs();ImageIO.write(tex,"PNG",tf);
  BufferedImage sheet=new BufferedImage(1056,690,BufferedImage.TYPE_INT_RGB);
  Graphics2D g=sheet.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  g.setPaint(new GradientPaint(0,0,new Color(18,23,42),1056,690,new Color(5,9,17)));g.fillRect(0,0,1056,690);
  g.setColor(new Color(255,226,157));g.setFont(new Font("SansSerif",Font.BOLD,24));g.drawString("THE SIX STONES   /   PLAYER ABILITY STUDIES",24,39);
  g.setColor(new Color(182,192,209));g.setFont(new Font("Monospaced",0,13));g.drawString("WORLD-SPACE GEOMETRY   |   OFFLINE ORTHOGRAPHIC PROOF, NOT A GAME CAPTURE",25,64);
  String[] names={"V   POWER / BREAKER","B   SPACE / RIFT","R   TIME / REVERSAL","Z   REALITY / SPLINTER","X   MIND / SIXFOLD RAY","C   SOUL / SOLAR EDICT"};
  for(int cell=0;cell<6;cell++){
   int k=kind[cell],sx=cell%3*345+13,sy=cell/3*298+83;
   g.setColor(new Color(29,38,53));g.drawRoundRect(sx,sy,337,280,12,12);
   g.setColor(new Color(221,220,209));g.setFont(new Font("Monospaced",Font.BOLD,15));g.drawString(names[cell],sx+14,sy+25);
   ArrayList<Face> faces=new ArrayList<>();final int i=cell;double len=k==9?20:5.8;
   final int[] ctr={0};double[][] vs=new double[4][3];
   PlayerGemMesh.draw((x,y,z,col,alpha)->{
     if(k==11){double sw=y;y=z;z=sw;}if(k==9)z-=len/2;if(k==1)z-=2;
     int j=ctr[0]++%4;vs[j][0]=sx+170+scale[i]*(.79*x+.61*z);vs[j][1]=sy+144-scale[i]*(.90*y+.29*x-.38*z);vs[j][2]=-.55*x+.43*y+.71*z;
     if(j==3){Path2D p=new Path2D.Double();p.moveTo(vs[0][0],vs[0][1]);double depth=vs[0][2];
       for(int a=1;a<4;a++){p.lineTo(vs[a][0],vs[a][1]);depth+=vs[a][2];}p.closePath();faces.add(new Face(p,col,(float)alpha,depth));}
   },k,ages[i],lives[i],len,false,29.5);
   faces.sort(Comparator.comparingDouble(Face::depth));g.setClip(sx+1,sy+31,336,219);
   for(Face p:faces){g.setColor(new Color(p.col));g.setComposite(AlphaComposite.SrcOver.derive(p.alpha));g.fill(p.path);}
   g.setComposite(AlphaComposite.SrcOver);g.setClip(null);g.setColor(new Color(121,137,158));g.setFont(new Font("Monospaced",0,12));g.drawString(String.format("FRAME %02dt  /  %03d QUADS",ages[i],faces.size()),sx+14,sy+261);
  }
  g.dispose();ImageIO.write(sheet,"PNG",new File("art/ability-rework/player_gems_proof.png"));
 }
}