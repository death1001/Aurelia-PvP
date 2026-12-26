package pvp.training;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

final class Course {
    static final Block[] COLOR={Blocks.LIME_CONCRETE,Blocks.LIGHT_BLUE_CONCRETE,Blocks.ORANGE_CONCRETE,Blocks.PURPLE_CONCRETE};
    static final String[] TILE={"§a绿","§b蓝","§6橙","§d紫"};
    static void put(ServerLevel w,int x,int y,int z,Block b){
        var pos=new BlockPos(x,y,z);
        if(w.isEmptyBlock(pos))w.setBlock(pos,b.defaultBlockState(),2);
    }
    static void pad(ServerLevel w,BlockPos p,int r,Block color){
        for(int a=-r;a<=r;a++)for(int b=-r;b<=r;b++){
            if(r>=3 && Math.abs(a)+Math.abs(b)>2*r-2)continue;
            int x=p.getX()+a,y=p.getY(),z=p.getZ()+b;
            put(w,x,y-1,z,a==0 && b==0?Blocks.SEA_LANTERN:Math.max(Math.abs(a),Math.abs(b))==r?color:Blocks.SMOOTH_QUARTZ);
            put(w,x,y-2,z,Blocks.QUARTZ_BRICKS);
            if(a==0 && b==0)put(w,x,y-3,z,Blocks.GOLD_BLOCK);
        }
    }
    static BlockPos point(int g,int i){
        if(g==4)return i==0?new BlockPos(-210,260,-131):new BlockPos(-194+18*(i-1),265+6*(i-1),-131-9*(i-1));
        int[] dz={0,1,3,2,0,-2,-3,-1,1,3,2,0,0};
        int[] h={0,1,1,2,1,1,2,3,2,2,3,3,4};
        int x=-211+i*new int[]{5,6,17,13}[g];
        if(g<2 && i>0)x+=i==count(g)?4:2;
        return new BlockPos(x,264+(g==0?i/4:g==1?h[i]:2*h[i]),-42+27*g+(g==0?0:dz[i]*(g<2?1:2)));
    }
    static int count(int g){return new int[]{12,12,6,8,4}[g];}
    static int radius(int g,int i){return i==0||i==count(g)?3:g<2?1:2;}
    static BlockPos checkpoint(int g,int i){
        var p=point(g,i);
        return g==4 && i>0?p.offset(4,-10,0):p;
    }
    static void build(ServerLevel w,int g){
        for(int i=0;i<=count(g);i++){
            var p=checkpoint(g,i);
            int r=radius(g,i);
            pad(w,p,r,i==0?Blocks.BLUE_CONCRETE:i==count(g)?Blocks.GOLD_BLOCK:COLOR[g%4]);
            if((g==2||g==3)&&i>0){
                int x=p.getX(),y=p.getY(),z=p.getZ();
                for(int a=2;a<=4;a++){
                    put(w,x,y-1,z+a,Blocks.GOLD_BLOCK);
                    put(w,x,y-2,z+a,Blocks.QUARTZ_BRICKS);
                }
                for(int h=0;h<=10;h++){
                    put(w,x,y+h,z+4,h==0||h==7||h==10?Blocks.GOLD_BLOCK:Blocks.QUARTZ_PILLAR);
                    if(h<=2||h==8)for(int d:new int[]{-1,1})put(w,x+d,y+h,z+4,h==2?Blocks.SEA_LANTERN:Blocks.QUARTZ_BRICKS);
                }
                for(int a=0;a<3;a++){
                    put(w,x,y+9-a,z+2+a,COLOR[g]);
                    put(w,x,y+9,z+2+a,Blocks.SMOOTH_QUARTZ);
                }
                put(w,x,y+11,z+4,Blocks.SEA_LANTERN);
                put(w,x,y+12,z+4,Blocks.GOLD_BLOCK);
                for(int a=0;a<=4;a++)put(w,x,y+10,z+a,Blocks.GOLD_BLOCK);
                for(int a=-1;a<=1;a++)for(int b=0;b<2;b++)put(w,x+a,y+9+b,z-1,Blocks.SEA_LANTERN);
            }
        }
    }
    static void field(ServerLevel w,int g){
        int x=Games.center(g),r=g==6?7:g==8?10:15;
        for(int a=-r;a<=r;a++)for(int b=-r;b<=r;b++){
            double d=Math.hypot(a,b);
            if(g!=6 && d>r)continue;
            var block=g==6?(a*b==0?Blocks.SMOOTH_QUARTZ:COLOR[(a>0?1:0)+(b>0?2:0)]):
                d>r-1?Blocks.GOLD_BLOCK:d<2||a*b==0?Blocks.SEA_LANTERN:d>r-3?Blocks.BLUE_CONCRETE:Blocks.QUARTZ_BRICKS;
            if(g==6 && Math.max(Math.abs(a),Math.abs(b))==7 && (a*b==0 || Math.abs(a)==Math.abs(b)))block=Blocks.SEA_LANTERN;
            put(w,x+a,234,190+b,block);
            if(g==6?Math.abs(a)==r||Math.abs(b)==r:d>r-2){
                put(w,x+a,233,190+b,Blocks.GOLD_BLOCK);
                put(w,x+a,232,190+b,Blocks.QUARTZ_BRICKS);
            }
            if(g==6 && Math.abs(a)==7 && Math.abs(b)==7){
                for(int h=235;h<=238;h++)put(w,x+a,h,190+b,h==237?Blocks.SEA_LANTERN:h==238?Blocks.GOLD_BLOCK:COLOR[(a>0?1:0)+(b>0?2:0)]);
            }
        }
    }
    static boolean crossed(Vec3 from,Vec3 to,BlockPos gate){
        double x=gate.getX()+.5;
        if(from.x>x || to.x<x || to.x<=from.x || from.distanceToSqr(to)>24*24)return false;
        var at=from.lerp(to,(x-from.x)/(to.x-from.x));
        return Math.hypot(at.y-gate.getY()-.5,at.z-gate.getZ()-.5)<7.35;
    }
    static boolean broom(Practice s){
        var mount=s.player.getVehicle();
        return mount!=null && "magicbroom:magic_broom".equals(String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(mount.getType())));
    }
}
