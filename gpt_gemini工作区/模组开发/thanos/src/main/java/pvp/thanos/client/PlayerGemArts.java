package pvp.thanos.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.ArrayList;

/** Player-only world-space gem arts. The authoritative server sends anchors; no damage is simulated here. */
@Mod.EventBusSubscriber(modid="thanos",value=Dist.CLIENT)
public final class PlayerGemArts {
    private static final Vec3 Y=new Vec3(0,1,0), X=new Vec3(1,0,0);
    private record Cue(int kind,Vec3 from,Vec3 to,long tick,int life,int owner){}
    private static final ArrayList<Cue> live=new ArrayList<>();
    private static Level bound; private static long shakeTick=-99; private static double shakePower;
    public static void emit(int kind,Vec3 from,Vec3 to,int life){emit(kind,from,to,life,0);}
    public static void emit(int kind,Vec3 from,Vec3 to,int life,int owner){
        Level w=Minecraft.getInstance().level;
        if(bound!=w){live.clear();bound=w;}
        if(w==null||kind<0||kind>11)return;
        long now=w.getGameTime(); if(kind==11||kind==1){var cam=Minecraft.getInstance().gameRenderer.getMainCamera(); var d=cam.getPosition().distanceTo(from); if(d<(kind==11?20:9)){shakeTick=now;shakePower=(kind==11?1.3:.55)*Math.max(0,1-d/(kind==11?20:9));}}
        live.removeIf(c->now-c.tick>=c.life || ((kind==9&&c.kind==9)||(kind==5&&c.kind==4))
                && (owner!=0?owner==c.owner:from.distanceToSqr(c.from)<.06));
        if(kind==10){if(live.size()>=47)live.remove(0);live.add(new Cue(12,to,to.add(0,1,0),now,Math.max(1,Math.min(life,100)),owner));}
        if(live.size()>=48)live.remove(0);
        live.add(new Cue(kind,from,to,now,Math.max(1,Math.min(life,100)),owner));
    }
    @SubscribeEvent public static void camera(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e){
        Minecraft m=Minecraft.getInstance();if(m.level==null||m.level!=bound||m.isPaused())return;
        double age=m.level.getGameTime()+e.getPartialTick()-shakeTick;
        if(age<0||age>=7)return;
        double amp=shakePower*(1-age/7)*m.options.screenEffectScale().get();
        e.setRoll(e.getRoll()+(float)(amp*Math.sin(age*2.4)));
        e.setPitch(e.getPitch()+(float)(amp*.25*Math.sin(age*3.1)));
    }
    private static final class Layer extends RenderType{
        private Layer(){super("thanos_player_facets",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
        static RenderType make(boolean glow){
            return create(glow?"thanos_player_glow":"thanos_player_facets",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,131072,false,true,
                 CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                 .setTextureState(new TextureStateShard(new ResourceLocation("thanos","textures/effect/player_gem_atlas.png"),true,false))
                 .setTransparencyState(glow?LIGHTNING_TRANSPARENCY:TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                 .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));}
    }
    private static final RenderType layer=Layer.make(false),glow=Layer.make(true);
    private static final MultiBufferSource.BufferSource batch=MultiBufferSource.immediateWithBuffers(new java.util.LinkedHashMap<>(java.util.Map.of(layer,new BufferBuilder(131072),glow,new BufferBuilder(131072))),new BufferBuilder(8192));
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        Minecraft mc=Minecraft.getInstance();
        if(bound!=mc.level){live.clear();bound=mc.level;}
        if(bound==null||live.isEmpty())return;
        long tick=bound.getGameTime();double clock=tick+e.getPartialTick();
        live.removeIf(c->tick-c.tick>=c.life||tick<c.tick);
        if(live.isEmpty())return;
        Vec3 eye=e.getCamera().getPosition();
        Matrix4f m=e.getPoseStack().last().pose();

        try{
        for(Cue c:live){
            int k=c.kind;Vec3 loc=c.from;
            if(k==4&&c.owner!=0){var actor=bound.getEntity(c.owner);if(actor!=null)loc=actor.getPosition(e.getPartialTick()).add(0,1.45,0);}
            if(k==2||k==3)loc=loc.add(0,1.15,0); else if(k==6||k==7)loc=loc.add(0,.85,0); else if(k==5)loc=loc.add(0,.09,0);
            Vec3 base=loc.subtract(eye),dir=c.to.subtract(c.from);
            double len=dir.length(),ds=base.lengthSqr();if(ds>96*96)continue;
            Vec3 F=(k==11||k==12)?Y:len>.01?dir.scale(1/len):new Vec3(0,0,1);
            if(k==2||k==3||k==6||k==7){Vec3 flat=new Vec3(F.x,0,F.z);F=flat.lengthSqr()>.002?flat.normalize():new Vec3(0,0,1);}
            final Vec3 n=F, right=(Math.abs(n.y)>.97?X:Y).cross(n).normalize(), up=n.cross(right);
            final int[] idx={0};final boolean ownEye=mc.player!=null&&c.owner==mc.player.getId()&&e.getCamera().getEntity()==mc.player&&mc.options.getCameraType().isFirstPerson();
                        PlayerGemMesh.draw(new PlayerGemMesh.Sink(){
            int tile; boolean additive;
            public void material(int tile,boolean additive){this.tile=tile;this.additive=additive;}
            public void vertex(double a,double b,double z,int col,double alpha){
                double px=base.x+right.x*a+up.x*b+n.x*z,py=base.y+right.y*a+up.y*b+n.y*z,pz=base.z+right.z*a+up.z*b+n.z*z;
                double near=Math.min(1,Math.max(0,(Math.sqrt(px*px+py*py+pz*pz)-.28)/.55));
                if(ownEye&&k==9){double lead=Math.max(0,Math.min(1,(z-.6)/3.5));near*=.15+.85*lead;} else if(ownEye&&(k==2||k==3)&&ds<3.5){near*=.34;}
                int corner=idx[0]++&3;
                batch.getBuffer(additive?glow:layer).vertex(m,(float)px,(float)py,(float)pz).color((col>>16)&255,(col>>8)&255,col&255,(int)(255*alpha*near))
                   .uv((tile%4*256+(corner==1||corner==2?253:2))/1024f,(tile/4*256+(corner>=2?253:2))/1024f).overlayCoords(OverlayTexture.NO_OVERLAY)
                   .uv2(0xf000f0).normal(0,1,0).endVertex();
            }},k,clock-c.tick,c.life,len,ds>30*30||live.size()>12,clock);
        }}finally{batch.endBatch();}
    }
}