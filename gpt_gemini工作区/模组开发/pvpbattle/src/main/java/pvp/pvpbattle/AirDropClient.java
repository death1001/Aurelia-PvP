package pvp.pvpbattle;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Geometry belongs to client, not the save. One crate, one canopy and four lines, no per-frame packets. */
@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID,value=Dist.CLIENT)
public final class AirDropClient {
    static AirDrops.Marker marker=AirDrops.Marker.OFF;
    static void receive(AirDrops.Marker m){marker=m;}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){marker=AirDrops.Marker.OFF;}
    static boolean visible(){var l=Minecraft.getInstance().level;return l!=null && l.dimension()==Level.OVERWORLD && marker.active() && l.getGameTime()<marker.end();}
    static String label(){long t=Minecraft.getInstance().level.getGameTime();if(t<marker.land())return "空投 ↓ "+((marker.land()-t+19)/20)+"s";if(t<marker.unlock())return "空投 · 解锁 "+((marker.unlock()-t+19)/20)+"s";return "空投 · 可领取";}
    static void drawMap(GuiGraphics g,Font f,int x,int y){String s=label();int w=f.width(s);
        g.fill(x-5,y-5,x+6,y+6,0xff341934);g.fill(x-4,y-4,x+5,y+5,0xffffb834);
        g.fill(x-1,y-4,x+2,y+5,0xffad3957);g.fill(x-4,y-1,x+5,y+1,0xffad3957);
        g.fill(x-w/2-3,y+7,x+w/2+4,y+19,0xe3241523);g.drawString(f,s,x-w/2,y+9,0xffffdc78,false);}
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||!visible())return;
        Minecraft mc=Minecraft.getInstance();var m=marker;Vec3 eye=e.getCamera().getPosition(), p=Vec3.atBottomCenterOf(m.pos());
        if(eye.distanceToSqr(p)>256*256)return;double t=mc.level.getGameTime()+e.getPartialTick(), dur=Math.max(1,m.land()-m.announce());
        double frac=Math.max(0,Math.min(1,(m.land()-t)/dur)), altitude=frac*Math.min(35,mc.level.getMaxBuildHeight()-m.pos().getY()-5);
        PoseStack ps=e.getPoseStack();ps.pushPose();
        var buffers=mc.renderBuffers().bufferSource();
        try{
            ps.translate(p.x-eye.x,p.y-eye.y,p.z-eye.z);
            // Golden signal mast, with four physical corners marking the pad.
            cub(ps,buffers,Blocks.GOLD_BLOCK,-.035,1.55,-.035,.07,10,.07);
            for(int i:new int[]{-1,1})for(int k:new int[]{-1,1})cub(ps,buffers,Blocks.SHROOMLIGHT,i*.86-.08,.08,k*.86-.08,.16,.26,.16);
            ps.translate(0,altitude,0);cub(ps,buffers,Blocks.CRYING_OBSIDIAN,-.69,.1,-.59,1.38,.98,1.18);
            for(double x:new double[]{-.45,.29})cub(ps,buffers,Blocks.GOLD_BLOCK,x,.08,-.61,.16,1.04,1.22);
            cub(ps,buffers,Blocks.GOLD_BLOCK,-.72,.73,-.62,1.44,.12,1.24);cub(ps,buffers,Blocks.SEA_LANTERN,-.14,.46,-.65,.28,.32,.08);
            if(frac>0){
                cub(ps,buffers,Blocks.RED_WOOL,-1.25,3.04,-1.02,2.50,.23,2.04);
                cub(ps,buffers,Blocks.WHITE_WOOL,-.28,3.25,-1.01,.56,.11,2.02);
                for(int i:new int[]{-1,1})for(int k:new int[]{-1,1}){ps.pushPose();ps.translate(i*.53,1.03,k*.45);
                    ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-i*15));ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(k*10));
                    cub(ps,buffers,Blocks.IRON_BLOCK,-.024,0,-.024,.048,2.16,.048);ps.popPose();}
            }
        }finally{ps.popPose();buffers.endBatch();}
    }
    static void cub(PoseStack ps,MultiBufferSource buf,Block block,double x,double y,double z,double w,double h,double d){
        ps.pushPose();ps.translate(x,y,z);ps.scale((float)w,(float)h,(float)d);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),ps,buf,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
        ps.popPose();}
}
