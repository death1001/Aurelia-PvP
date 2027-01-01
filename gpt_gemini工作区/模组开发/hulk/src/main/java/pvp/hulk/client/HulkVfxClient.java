package pvp.hulk.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.hulk.HulkMod;
import pvp.hulk.network.HulkVfxPacket;

import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import org.joml.Matrix4f;
import pvp.classskills.ClassSkillsConfig;
import java.util.*;

@Mod.EventBusSubscriber(modid=HulkMod.MODID,value=Dist.CLIENT)
public final class HulkVfxClient {
    private static long shakeStartTick=-1000, flash;
    private static int shakeDuration,fury,holdTicks;
    private static float shakeStrength;
    private static final Deque<Wave> waves=new ArrayDeque<>();
    private static Level world;
    static void resetFury() { fury=holdTicks=0; flash=0; }
    private static void check(Level level) {
        if (world!=level) { waves.clear(); world=level; shakeDuration=fury=0; }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){ check(null); }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc=Minecraft.getInstance();
        if(e.phase!=TickEvent.Phase.END) return;
        check(mc.level);
        if(world==null) return;
        if(mc.player==null || !ClientHulkState.isTransformed(mc.player.getUUID())) fury=0;
        if(mc.player==null || !ClientHulkState.isTransformed(mc.player.getUUID()))holdTicks=0;
        waves.removeIf(w->world.getGameTime()-w.start>=w.life);
    }
    /** Read the combat panel's actual scaled position only when it replaces vanilla HUD. */
    private static final class Panel {
        static java.lang.reflect.Method showing,layout,x,y,scale;
        static {
            if(net.minecraftforge.fml.ModList.get().isLoaded("aureliacombathud")) try {
                Class<?> c=Class.forName("pvp.hud.client.BattlePanel");
                layout=c.getDeclaredMethod("layout",Minecraft.class);
                Class<?> r=layout.getReturnType();
                x=r.getDeclaredMethod("x"); y=r.getDeclaredMethod("y"); scale=r.getDeclaredMethod("scale");
                showing=c.getDeclaredMethod("showing",Minecraft.class);
                for(var m:List.of(layout,x,y,scale,showing)) m.setAccessible(true);
            } catch(ReflectiveOperationException|RuntimeException|LinkageError ignored) { showing=null; }
        }
        static Object active(Minecraft mc){
            try { if(showing!=null && (boolean)showing.invoke(null,mc)) return layout.invoke(null,mc); }
            catch(ReflectiveOperationException ignored){ showing=null; }
            return null;
        }
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(mc.options.hideGui || mc.player==null || mc.level==null || !ClientHulkState.isTransformed(mc.player.getUUID())) return;
        var g=e.getGuiGraphics();
        int x=Mth.clamp(g.guiWidth()/2+98+ClassSkillsConfig.HUD_OFFSET_X.get(),2,g.guiWidth()-82);
        boolean armed=(!mc.player.getMainHandItem().isEmpty() && !(mc.player.getMainHandItem().getItem() instanceof pvp.hulk.item.HulkMorpherItem)) || !mc.player.getOffhandItem().isEmpty();
        int y=Mth.clamp(g.guiHeight()-(armed?88:50)+ClassSkillsConfig.HUD_OFFSET_Y.get(),2,g.guiHeight()-12);
        Object panel=Panel.active(mc);
        if(panel!=null) try {
            x=Mth.clamp(Math.round((float)Panel.x.invoke(panel)+42*(float)Panel.scale.invoke(panel))-40,2,g.guiWidth()-82);
            y=Math.max(2,Math.round((float)Panel.y.invoke(panel))-13);
        } catch(ReflectiveOperationException ignored){ Panel.showing=null; }
        int color=switch(fury/25){case 0->0xff83dd92;case 1->0xff90ff52;case 2->0xffd7ff51;case 3->0xffffcd4b;default->0xffff9342;};
        for(int i=0;i<4;i++) g.fill(x+2+i*13,y-2,x+13+i*13,y,fury>=(i+1)*25?color:0x99405c4f);
        if(holdTicks>0 && holdTicks<=26){
            g.fill(x,y-7,x+80,y-3,0xff12291c);
            g.fill(x,y-7,x+80*holdTicks/26,y-3,holdTicks>=17?0xffffc34d:0xffacfa76);
            for(int t:new int[]{7,17})g.fill(x+80*t/26,y-8,x+80*t/26+1,y-3,0xffffffff);
        }
        g.fill(x,y,x+80,y+10,0xd00b201c);
        for(int i=0;i<10;i++){
            int left=x+2+i*5;
            g.fill(left,y+3,left+4,y+7,0xff395245);
            g.fill(left,y+3,left+Math.round(4*Mth.clamp((fury-10*i)/10f,0,1)),y+7,color);
        }
        g.fill(x+21,y+1,x+22,y+9,0xfff5ce74);
        g.drawString(mc.font,"怒"+fury,x+53,y+1,mc.level.getGameTime()<flash?0xfffff7c5:color,false);
    }
    public static void receive(HulkVfxPacket msg) {
        Minecraft mc=Minecraft.getInstance();
        check(mc.level);
        if(world==null || mc.player==null) return;
        int t=msg.type();
        if(t==14){holdTicks=(int)msg.radius();return;}
        if(t==8) {
            fury=(int)msg.radius();
            if(msg.dirX()>0){
                flash=world.getGameTime()+5;
                mc.player.playSound(msg.dirX()==3?SoundEvents.BEACON_ACTIVATE:SoundEvents.AMETHYST_BLOCK_CHIME,
                        msg.dirX()==1?.22f:.55f,msg.dirX()==2?1.5f:.78f);
            }
            return;
        }
        Vec3 c=new Vec3(msg.x(),msg.y(),msg.z());
        if(t==5 || mc.player.distanceToSqr(c)>48*48) return;
        if(t==10 || t==11 || t==13 || t==3)
            waves.removeIf(w->(w.type==6||w.type==10||w.type==11) && c.distanceToSqr(w.center)<.001);
        if(waves.size()>=12) waves.removeFirst();
        waves.add(new Wave(msg,c));
        if(t>=21){
            if(t!=26)triggerShakeIfNear(mc,c,6,t==24?5:3,t==24?.92f:.36f);
            return;
        }
        if(t==12 || t==13)t=t==12?2:3;
        if(t>4) return;
        triggerShakeIfNear(mc,c,t==4?18:12,t==1?3:t==4?7:5,t==1?.42f:1.1f);
        if(t==4) return;
        var dust=new BlockParticleOption(ParticleTypes.BLOCK,Blocks.COARSE_DIRT.defaultBlockState());
        for(int i=0;i<(t==1?12:24);i++){
            double a=i*2.4,dx=Math.cos(a),dz=Math.sin(a);
            if(t==3 && dx*msg.dirX()+dz*msg.dirZ()<0) continue;
            world.addParticle(dust,c.x+dx*1.6,c.y+.15,c.z+dz*1.6,dx*.44,.14+.05*(i%5),dz*.44);
        }
    }

    private static void triggerShakeIfNear(Minecraft mc, Vec3 origin, double maxDist, int duration, float strength) {
        if (mc.player == null || mc.level == null) return;
        double dist = mc.player.position().distanceTo(origin);
        if (dist > maxDist) return;
        float falloff = (float) Mth.clamp(1.0D - dist / maxDist, 0.15D, 1.0D);
        shakeStartTick = mc.level.getGameTime();
        shakeDuration = duration;
        shakeStrength = strength * falloff;
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || shakeDuration <= 0) return;
        double age = (mc.level.getGameTime() - shakeStartTick) + event.getPartialTick();
        if (age < 0.0D || age >= shakeDuration) return;
        double decay = 1.0D - age / shakeDuration;
        float scale = mc.options.screenEffectScale().get().floatValue();
        float roll = (float) (shakeStrength * decay * Math.sin(age * 2.4D) * scale);
        event.setRoll(event.getRoll() + roll);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || waves.isEmpty() || world==null) return;
        var stack=e.getPoseStack();
        var camera=e.getCamera().getPosition();
        var buf=Tesselator.getInstance().getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        try {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(var w:waves) {
                stack.pushPose();
                stack.translate(-camera.x,-camera.y,-camera.z);
                w.draw(buf,stack.last().pose(),world.getGameTime()-w.start+e.getPartialTick(),camera.distanceTo(w.center)>28);
                stack.popPose();
            }
            BufferUploader.drawWithShader(buf.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }
    private static final class Wave {
        final int type,life;
        final Vec3 center;
        final double radius,angle,half;
        final long start;
        final Map<Long,Double> ground=new HashMap<>();
        static final int DARK=0x11322b,GREEN=0x50df50,LIME=0xcbff77,GOLD=0xffdc69;
        Wave(HulkVfxPacket m,Vec3 c) {
            center=c; start=world.getGameTime(); type=m.type(); radius=m.radius();
            angle=Math.atan2(m.dirZ(),m.dirX());
            half=type==4||type==7?Math.toRadians(50):type==22||type==3||type==6||type==10||type==11||type==13?Math.PI/2:Math.PI;
            life=switch(type){case 9->7;case 10,11->4;case 21,22,23,25,26->5;case 24->9;case 6->6;case 7->9;case 4->14;case 3->10;default->12;};
        }
        double surface(int x,int z) {
            int top=Mth.floor(center.y+.6);
            for(int y=top;y>=top-2;y--){
                var pos=new BlockPos(x,y,z);
                var shape=world.getBlockState(pos).getCollisionShape(world,pos);
                if(!shape.isEmpty()) {
                    double h=y+shape.max(net.minecraft.core.Direction.Axis.Y);
                    return h>center.y+.61?Double.NaN:h+.046;
                }
            }
            return Double.NaN;
        }
        Vec3 point(double r,double a,double h){
            double x=center.x+Math.cos(a)*r,z=center.z+Math.sin(a)*r;
            int i=Mth.floor(x),j=Mth.floor(z);
            double y=ground.computeIfAbsent(BlockPos.asLong(i,0,j),k->surface(i,j));
            return new Vec3(x,y+h,z);
        }
        void draw(BufferBuilder b,Matrix4f m,float age,boolean far){
            if(age<0 || age>=life) return;
            double f=age/life;
            int n=far?24:type==4||type==7?72:56;
            int alpha=(int)(245*Math.min(1,(1-f)*2.5));
            boolean warning=type==6||type==7||type==9||type==10||type==11;
            if(type>=21){
                int spikes=type==25?6:type==24?14:9;
                Vec3 side=new Vec3(-Math.sin(angle),0,Math.cos(angle));
                Vec3 middle=center.add(-Math.cos(angle)*.38,.93,-Math.sin(angle)*.38);
                for(int i=0;i<spikes;i++){
                    double theta=i*2*Math.PI/spikes+.24;
                    Vec3 ray=side.scale(Math.cos(theta)).add(0,Math.sin(theta)*(type==22?.4:1),0);
                    Vec3 wing=side.scale(-Math.sin(theta)).add(0,Math.cos(theta),0).scale(.065*(1-f));
                    Vec3 base=middle.add(ray.scale(.12+.52*f));
                    Vec3 tip=middle.add(ray.scale((i%2==0?.72:.47)+f*.54));
                    quad(b,m,base.subtract(wing),tip,base.add(wing),base.add(ray.scale(-.08)),
                         type==25?GOLD:i%2==0?0xfff6c4:GREEN,alpha);
                }
                if(type!=24 && type!=22)return;
            }
            if(type==9 || type==12)for(int i=0;i<n;i++){
                double a=2*Math.PI*i/n;
                band(b,m,a,a+2*Math.PI/n,2.84,3,.04,.12,GOLD,alpha);
            }
            if(type==11 || type==13){
                Vec3 side=new Vec3(-Math.sin(angle),0,Math.cos(angle));
                Vec3 forward=new Vec3(Math.cos(angle),0,Math.sin(angle));
                for(int sign:new int[]{-1,1})for(int i=0;i<20;i++){
                    Vec3 pos=center.add(side.scale(sign*1.2)).add(forward.scale(.5*i)).add(0,.07,0);
                    double height=type==11?.04:.58*Math.max(0,1-Math.abs(20*f-i)*.22);
                    Vec3 lip=side.scale(-sign*.09).add(0,height,0);
                    Vec3 end=pos.add(forward.scale(.47));
                    quad(b,m,pos,end,end.add(lip),pos.add(lip),i%2==0?GOLD:LIME,alpha);
                }
            }
            for(int i=0;i<n;i++){
                double a=angle-half+2*half*i/n,d=a+2*half/n;
                double peak=Math.pow(Math.cos((a-angle)*6),8);
                band(b,m,a,d,radius-.17,radius,0,.01,DARK,alpha);
                band(b,m,a,d,radius-.11,radius-.025,.018,.022,warning?GOLD:LIME,alpha);
                if(warning) {
                    band(b,m,a,d,.4,radius-.17,0,0,GREEN,28);
                    double trail=type==10||type==11?radius*(1-f):radius*f;
                    band(b,m,a,d,trail,trail+.07,.03,.03,LIME,175);
                    continue;
                }
                int count=type==4?3:2;
                for(int k=0;k<count;k++){
                    double r=radius*Math.min(1,.17+1.02*f-.16*k);
                    if(r<.55) continue;
                    double h=(type==4?.46:type==3?.36:.16)*(1-f)*(1+.5*peak);
                    band(b,m,a,d,r-.25,r,0,h,DARK,type==4?alpha/2:alpha);
                    band(b,m,a,d,r-.2,r+.012,.04,h*.88,GREEN,(int)(alpha*(.68+.28*peak)));
                    band(b,m,a,d,r-.085,r+.02,h*.82,h+.035,k==0?GOLD:LIME,alpha);
                }
            }
            if(half<Math.PI) for(int sign:new int[]{-1,1}) for(int i=1;i<=radius*2;i++){
                double a=angle+half*sign,r=i*.5,w=.045/r;
                band(b,m,a-w,a+w,r-.5,r,.035,.035,GOLD,alpha);
            }
            if(type<=3 || type==12 || type==13 || type==24) for(int i=0;i<13;i++) {
                double a=angle+half*((i+.5)/6.5-1),r=.42;
                for(int j=1;j<=5;j++) {
                    double next=Math.min(radius-.2,r+radius*(.12+.055*Math.sin(i*13+j))),d=Mth.clamp(a+.14*Math.sin(i+j*7),angle-half+.09,angle+half-.09);
                    for(int k=0;k<2;k++){
                        double w=(6-j)*(k==0?.032:.014),y=.023+.012*k;
                        quad(b,m,point(r,a-w/r,y),point(r,a+w/r,y),point(next,d+w/next,y),point(next,d-w/next,y),k==0?DARK:LIME,alpha);
                    }
                    a=d;r=next;
                }
            }
        }
        void band(BufferBuilder b,Matrix4f m,double a,double d,double r,double s,double y,double h,int color,int alpha){
            quad(b,m,point(r,a,y),point(r,d,y),point(s,d,h),point(s,a,h),color,alpha);
        }
        static void quad(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 d,Vec3 c,Vec3 v,int color,int alpha){
            if(!Double.isFinite(a.y+d.y+c.y+v.y)) return;
            vertex(b,m,a,color,alpha);vertex(b,m,d,color,alpha);vertex(b,m,c,color,alpha);vertex(b,m,v,color,alpha);
        }
        static void vertex(BufferBuilder b,Matrix4f m,Vec3 p,int rgb,int alpha){
            b.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(rgb>>16,(rgb>>8)&255,rgb&255,alpha).endVertex();
        }
    }
}
