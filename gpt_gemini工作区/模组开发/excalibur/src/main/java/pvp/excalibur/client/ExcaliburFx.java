package pvp.excalibur.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import pvp.excalibur.Net.*;
import pvp.excalibur.Shape;

/** Client thread only. High-energy three-layer VFX renderer (Solid + Translucent Body + Additive Glow). */
final class ExcaliburFx {
    static final ResourceLocation SHEATH=new ResourceLocation("excalibur","effect/avalon_scabbard");
    private static final Vec3 UP=new Vec3(0,1,0), EAST=new Vec3(1,0,0);
    private static final double TAU=Math.PI*2;
    private static final int WHITE=0xFFFFFF, GOLD=0xFFD866, DEEP_GOLD=0xFFB830,
        CYAN=0x6BF2FF, ICE=0xD8FFFF, AZURE=0x4AA8FF;

    private static final List<Cue> cues=new ArrayList<>();
    private static ClientLevel world;
    private static long clock,lastBlock,lastSound;
    private record Cue(Fx fx,long birth,double life){}

    static void clear(){
        cues.clear();world=null;clock=lastBlock=lastSound=0;
    }
    private static boolean ready(){
        var level=Minecraft.getInstance().level;
        if(level!=world){clear();world=level;}
        return world!=null;
    }
    static void receive(Fx fx){
        if(!ready())return;
        double life=15;
        if(fx instanceof FxGuard g){
            cues.removeIf(q->q.fx instanceof FxGuard old&&old.casterId()==g.casterId());
            life=g.windowTicks();
        }
        if(fx instanceof FxRiposte x){
            if(x.eventId()<=lastBlock)return;
            lastBlock=x.eventId();
            cues.removeIf(q->q.fx instanceof FxGuard old&&old.casterId()==x.casterId());
            life=16;
        }
        if(fx instanceof FxHit){
            life=9;
        }
        if(fx instanceof FxLightCharge c){
            cues.removeIf(q->q.fx instanceof FxLightCharge old&&old.casterId()==c.casterId());
            life=c.maxChargeTicks()+4;
        }
        if(fx instanceof FxLightCancel c){
            cues.removeIf(q->q.fx instanceof FxLightCharge old&&old.waveId()==c.waveId());
            return;
        }
        if(fx instanceof FxLightRelease r){
            cues.removeIf(q->q.fx instanceof FxLightCharge old&&old.waveId()==r.waveId());
            life=Math.ceil(r.length()/r.speed())+r.duration()+12;
        }
        if(fx instanceof FxHit h){
            if(cues.stream().filter(q->q.fx instanceof FxHit).count()>=24)return;
            if(h.kind()==1 && clock>lastSound+2 && h.pos().distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())<900){
                lastSound=clock;
                world.playLocalSound(h.pos().x,h.pos().y,h.pos().z,net.minecraft.sounds.SoundEvents.TRIDENT_HIT,
                    net.minecraft.sounds.SoundSource.PLAYERS,.65f,1.42f,false);
            }
        }
        if(cues.size()>=64)cues.remove(0);
        cues.add(new Cue(fx,clock,life));
    }
    static void depart(int id){
        cues.removeIf(q->(q.fx instanceof FxLightCharge c&&c.casterId()==id)||(q.fx instanceof FxGuard g&&g.casterId()==id));
    }
    static void tick(){
        if(!ready()||Minecraft.getInstance().isPaused())return;
        ++clock;
        cues.removeIf(q->{
            if(clock-q.birth>=q.life)return true;
            if(q.fx instanceof FxLightCharge c){
                var e=world.getEntity(c.casterId());
                return e!=null&&!e.isAlive();
            }
            if(q.fx instanceof FxGuard g){
                var e=world.getEntity(g.casterId());
                return e!=null&&!e.isAlive();
            }
            return false;
        });
    }

    private static final class Layer extends RenderType {
        private Layer(){super("excalibur",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
        static RenderType body(ResourceLocation texture){
            return create("excalibur_body",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,65536,false,true,
                CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new TextureStateShard(texture,true,false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }
        static RenderType glow(ResourceLocation texture){
            return create("excalibur_glow",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,65536,false,true,
                CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new TextureStateShard(texture,true,false))
                .setTransparencyState(LIGHTNING_TRANSPARENCY).setCullState(NO_CULL)
                .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }
    }

    private static final Map<String,RenderType> bodyTex=new HashMap<>();
    private static final Map<String,RenderType> glowTex=new HashMap<>();
    private static final MultiBufferSource.BufferSource batch=createBuffers();
    private static MultiBufferSource.BufferSource createBuffers(){
        Map<RenderType,BufferBuilder> fixed=new LinkedHashMap<>();
        for(boolean add:new boolean[]{false,true}){
            for(String n:List.of("fx_beam_core","fx_beam_mantle","fx_beam_helix","fx_holy_ring","fx_holy_orb",
                    "fx_holy_slash","fx_avalon_seal","fx_corona_glyph","fx_ground_echo","corona_glyph","avalon_seal","star_splinter","avalon_shard")){
                var id=new ResourceLocation("excalibur","textures/effect/"+n+".png");
                var type=add?Layer.glow(id):Layer.body(id);
                (add?glowTex:bodyTex).put(n,type);
                fixed.put(type,new BufferBuilder(n.equals("fx_beam_core")?262144:8192));
            }
        }
        return MultiBufferSource.immediateWithBuffers(fixed,new BufferBuilder(65536));
    }
    private final PoseStack pose;
    private final Vec3 eye;
    private final boolean low,high,firstPerson;
    private final int localId;
    private final float partial;
    private final Minecraft mc=Minecraft.getInstance();

    private ExcaliburFx(RenderLevelStageEvent e){
        pose=e.getPoseStack();eye=e.getCamera().getPosition();partial=e.getPartialTick();
        low=cues.size()>14||mc.options.particles().get()==ParticleStatus.MINIMAL||mc.options.graphicsMode().get()==GraphicsStatus.FAST;
        high=!low&&cues.size()<7&&mc.options.particles().get()==ParticleStatus.ALL;
        firstPerson=mc.options.getCameraType().isFirstPerson();
        localId=mc.player==null?-1:mc.player.getId();
    }
    static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||!ready())return;
        var frame=new ExcaliburFx(e);
        try{
            frame.blades();
            for(var q:cues){
                double age=clock-q.birth+frame.partial;
                if(age>=q.life)continue;
                if(q.fx instanceof FxWind z)frame.wind(z,age);
                else if(q.fx instanceof FxGuard g)frame.guardStance(g,age);
                else if(q.fx instanceof FxRiposte x)frame.riposte(x,age);
                else if(q.fx instanceof FxHit h)frame.hitBurst(h,age);
                else if(q.fx instanceof FxLightCharge c)frame.charge(c,age);
                else if(q.fx instanceof FxLightRelease r)frame.beam(r,age);
            }
        }finally{batch.endBatch();}
    }

    private static double sat(double n){return Math.max(0,Math.min(1,n));}
    private static double smooth(double n){n=sat(n);return n*n*(3-2*n);}
    private static Vec3 radial(Vec3 a,Vec3 b,double t){return a.scale(Math.cos(t)).add(b.scale(Math.sin(t)));}
    private static Vec3 side(Vec3 aim){return aim.cross(Math.abs(aim.y)>.95?EAST:UP).normalize();}

    private static VertexConsumer body(String name){
        return batch.getBuffer(bodyTex.computeIfAbsent(name,n->Layer.body(new ResourceLocation("excalibur","textures/effect/"+n+".png"))));
    }
    private static VertexConsumer glow(String name){
        return batch.getBuffer(glowTex.computeIfAbsent(name,n->Layer.glow(new ResourceLocation("excalibur","textures/effect/"+n+".png"))));
    }
    private static VertexConsumer pick(String name,boolean additive){return additive?glow(name):body(name);}

    private void vert(VertexConsumer out,Vec3 p,double u,double v,int rgb,double alpha,double nearRange){
        Vec3 d=p.subtract(eye);
        double nf=nearRange>0?smooth((d.length()-.28)/nearRange):1.0;
        int a=(int)(255*sat(alpha*nf));
        if(a<=0)a=0;
        out.vertex(pose.last().pose(),(float)d.x,(float)d.y,(float)d.z)
            .color((rgb>>16)&255,(rgb>>8)&255,rgb&255,a)
            .uv((float)u,(float)v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
            .normal(pose.last().normal(),0,1,0).endVertex();
    }
    private void quad(VertexConsumer out,Vec3 a,Vec3 b,Vec3 c,Vec3 d,double u0,double v0,double u1,double v1,int rgb,double alpha,double nearRange){
        vert(out,a,u0,v0,rgb,alpha,nearRange);vert(out,b,u1,v0,rgb,alpha,nearRange);
        vert(out,c,u1,v1,rgb,alpha,nearRange);vert(out,d,u0,v1,rgb,alpha,nearRange);
    }
    private void tile(String name,boolean additive,Vec3 center,Vec3 a,Vec3 b,double size,double spin,int rgb,double alpha,double nearRange){
        if(alpha<=.005||size<=.005)return;
        var x=radial(a,b,spin).scale(size);var y=radial(b,a,-spin).scale(size);
        quad(pick(name,additive),center.subtract(x).add(y),center.add(x).add(y),center.add(x).subtract(y),center.subtract(x).subtract(y),
            0,0,1,1,rgb,alpha,nearRange);
    }
    private void spark(String name,boolean additive,Vec3 at,double size,double spin,int rgb,double alpha){
        var view=eye.subtract(at);if(view.lengthSqr()<1e-6)return;
        view=view.normalize();var right=side(view);
        tile(name,additive,at,right,view.cross(right),size,spin,rgb,alpha,.9);
    }
    private void ribbon(String name,boolean additive,Vec3 p0,Vec3 p1,double halfWidth,int rgb,double alpha,double nearRange){
        var dir=p1.subtract(p0);if(dir.lengthSqr()<1e-6)return;
        var toEye=eye.subtract(p0.add(p1).scale(.5));
        var n=dir.cross(toEye);if(n.lengthSqr()<1e-6)n=side(dir.normalize());
        n=n.normalize().scale(halfWidth);
        quad(pick(name,additive),p0.subtract(n),p0.add(n),p1.add(n),p1.subtract(n),0,0,1,1,rgb,alpha,nearRange);
    }

    private static Vec3 ray(FxWind z,double i){
        double t=Math.toRadians(z.yaw()+z.angle()*(i/24.-.5));
        return new Vec3(-Math.sin(t),0,Math.cos(t));
    }

    // Use the opaque centre of the white core for coloured, untextured facets.
    private void facet(VertexConsumer out,Vec3 p,Vec3 q,Vec3 r,Vec3 s,int color,double alpha){
        quad(out,p,q,r,s,.5,.5,.5,.5,color,alpha,1.15);
    }
    private void blades(){
        for(var player:world.players()){
            if(!pvp.excalibur.Saber.holding(player)||player.isInvisible()||player.position().distanceToSqr(eye)>1600)continue;
            boolean local=firstPerson&&player.getId()==localId;
            var dir=player.getViewVector(partial);
            var side=side(dir).scale(player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1);
            var grip=player.getEyePosition(partial).add(side.scale(local?.44:.36)).add(dir.scale(local?.78:.27)).add(0,local?-.34:-.69,0);
            double swing=player.getAttackAnim(partial);
            var tip=grip.add(dir.scale(.81)).add(0,.52,0);
            double time=clock+partial;
            if(local&&!low&&swing==0&&!mc.options.hideGui){
                var point=grip.add(dir.scale(.32)).add(0,.12,0);
                spark("star_splinter",true,point,.046,time*.071,GOLD,.24+.15*Math.cos(time*.23));
            }
            if(!low&&!local){
                double pulse=.5+.5*Math.cos(time*.18);
                spark("star_splinter",true,grip,.09+.04*pulse,time*.12,GOLD,.6);
                var p=grip.lerp(tip,(time%48)/48);
                ribbon("fx_beam_core",true,p,p.add(dir.scale(.21)),.032,ICE,.55,.85);
            }
            var motion=player.position().subtract(player.xo,player.yo,player.zo);
            if(motion.lengthSqr()>.085&&!local)
                ribbon("fx_beam_core",false,tip,tip.subtract(motion.normalize().scale(Math.min(2.8,motion.length()*3))),.07,CYAN,.62,.85);
            if(swing>0&&swing<1){
                var out=body("fx_beam_core");
                for(int i=0;i<10;i++){
                    double t=swing-i*.026;
                    if(t<.026)break;
                    var a=radial(dir,side,1.2-2.4*t);var b=radial(dir,side,1.2-2.4*(t-.026));
                    facet(out,grip.add(a.scale(.52)),grip.add(a.scale(1.12)),grip.add(b.scale(1.12)),grip.add(b.scale(.52)),ICE,.30*(1-i*.1)*Math.sin(swing*Math.PI));
                }
            }
        }
    }
    // Each strip is a swept, tapered cross-section. Keep hard discontinuities at wall edges.
    private void wind(FxWind z,double age){
        int segments=high?72:low?24:48;
        double fade=1-smooth((age-5)/9);
        double local=firstPerson&&z.casterId()==localId?.84:1;
        Vec3 origin=z.origin();
        if(age<4){
            var forward=ray(z,12);var right=side(forward);
            var tip=origin.add(forward.scale(Math.min(z.radii()[12],1.55))).add(0,-.28,0);
            for(int i=0;i<3;i++){
                var prev=tip;
                for(int k=1;k<=12;k++){
                    double t=k/12.;
                    var v=tip.add(radial(right,UP,TAU*i/3+age*1.4+t*4).scale(.85*t)).subtract(forward.scale(t*.94));
                    ribbon("fx_beam_core",false,prev,v,.065*t,ICE,(1-age/4)*local,1);
                    prev=v;
                }
            }
        }
        for(int layer=0;layer<(low?2:3);layer++){
            double t=age-layer*.83;
            if(t<=0)continue;
            double front=1.25+13.75*(1-Math.pow(1-sat(t/5.4),1.65));
            double strength=local*fade*(layer==0?1:layer==1?.79:.42);
            double shift=layer==1?Math.min(.27,15/z.angle()):0;
            var out=body("fx_beam_core");
            for(int i=0;i<segments;i++){
                double u=i/(double)segments,v=(i+1.)/segments;
                if(v<=shift)continue;
                int sample=i*24/segments;
                double limit=Math.min(z.radii()[sample],z.radii()[sample+1]);
                if(limit<.26)continue;
                double left=sat(Math.sin(Math.PI*(u-shift)/(1-shift)));
                double right=sat(Math.sin(Math.PI*(v-shift)/(1-shift)));
                double edge=(left+right)*.5;
                double width=(layer==0?1.95:layer==1?1.1:.52)*(.4+.6*smooth(t/1.5));
                double contact=sat((front-limit)/2.7);
                double alpha=strength*sat(edge*5)*(.5+.5*smooth(t/.7))*(1-.94*contact);
                width*=1-.83*contact;
                double r=Math.min(limit-.025,front);
                var a=ray(z,24*u);var b=ray(z,24*v);
                double tilt=layer==1?-1.55:1.25;
                double h=layer==0?-.27:layer==1?-.54:-1.27;
                Vec3 p=origin.add(a.scale(r)).add(0,h+tilt*(u-.5),0);
                Vec3 q=origin.add(b.scale(r)).add(0,h+tilt*(v-.5),0);
                double wa=width*Math.sqrt(left),wb=width*Math.sqrt(right);
                double da=Math.min(r*.88,wa*1.15),db=Math.min(r*.88,wb*1.15);
                var prev=p;var next=q;
                for(int k=0;k<PROFILE.length;k++){

                    double drop=PROFILE[k]*(layer==1?-.89:.89);
                    var x=p.subtract(a.scale(da*PROFILE[k])).add(0,-drop*wa,0);
                    var y=q.subtract(b.scale(db*PROFILE[k])).add(0,-drop*wb,0);
                    int c=k==0?NAVY:COLORS[k-1];
                    double al=alpha*(k==0?.95:OPACITY[k-1]);
                    vert(out,prev,.5,.5,c,al,1.1);vert(out,next,.5,.5,c,al,1.1);
                    vert(out,y,.5,.5,COLORS[k],alpha*OPACITY[k],1.1);vert(out,x,.5,.5,COLORS[k],alpha*OPACITY[k],1.1);
                    prev=x;next=y;
                }
                if(age<1.65&&layer==0){
                    var x=origin.add(a.scale(limit)).add(0,-.3,0);var y=origin.add(b.scale(limit)).add(0,-.3,0);
                    facet(out,x,y,y.add(0,.11,0),x.add(0,.11,0),ICE,.68*(1-age/1.65));
                }
            }
        }
        for(int i=1;i<=24;i+=low?3:1){
            double cap=z.radii()[i];
            if(cap<.5)continue;
            var axis=ray(z,i);
            double advance=1+14*(1-Math.pow(1-sat((age-.5)/5.4),1.65));
            boolean wall=cap<14.99&&advance>=cap;
            double r=Math.min(cap-.14,advance);
            double drift=sat((age-4)/11);
            var p=origin.add(axis.scale(r)).add(0,-.45+Math.sin(i*1.9)*(.72+drift),0);
            var end=p.subtract(axis.scale(Math.min(r,1.6+.96*Math.sin(i)))).add(0,wall?Math.sin(i*4)*1.6:-.21,0);
            ribbon("fx_beam_core",false,end,p,wall?.13:.074,ICE,fade*.95,1);
            if((wall||age>=4)&&i%(low?3:2)==0){
                var v=p.add(side(axis).scale((wall?.92:.35)*Math.sin(i)*drift));
                spark("star_splinter",true,v,wall?.35:.23,i+age*.35,ICE,fade);
                spark("avalon_shard",false,v.add(0,.18,0),.24,i+age*.47,CYAN,fade);
            }
        }
    }
    private static final int NAVY=0x102F72;
    private static final double[] PROFILE={.045,.086,.163,.32,.54,.78,1};
    private static final int[] COLORS={0x075BB2,WHITE,ICE,0x14D9FF,0x006BCB,NAVY,0x11388D};
    private static final double[] OPACITY={.96,1,.99,.83,.59,.28,0};

    // ==================== X-1: AVALON GUARD STANCE (Readable, NO Scabbard, NO Success Flash) ====================
    private void guardStance(FxGuard g,double age){
        var entity=world.getEntity(g.casterId());
        if(entity==null||!entity.isAlive()||entity.isInvisible())return;
        double p=sat(age/Math.max(1,g.windowTicks()));
        double fade=smooth(age/1.2)*(1-smooth((p-.72)/.28));
        boolean selfFirst=firstPerson&&g.casterId()==localId;
        double alpha=fade*(selfFirst?.26:.55);
        Vec3 base=entity.getPosition(partial);
        float yaw=entity.getViewYRot(partial);
        var fwd=Vec3.directionFromRotation(0,yaw);
        var right=side(fwd);

        // Subtle golden-azure royal stance circle at feet + soft curved defensive arc in front
        tile("fx_corona_glyph",false,base.add(0,.05,0),EAST,UP.cross(EAST),1.18,age*.16,GOLD,alpha*.8,0);
        tile("fx_corona_glyph",true,base.add(0,.06,0),EAST,UP.cross(EAST),1.22,-age*.20,AZURE,alpha*.65,0);
        // Subtle front guard shimmer (never the scabbard)
        var front=base.add(0,1.15,0).add(fwd.scale(.82));
        tile("fx_holy_ring",true,front,right,UP,.78+.12*Math.sin(age*.9),age*.18,GOLD,alpha*.55,1.0);
    }

    // ==================== X-2: AVALON RIPOSTE (Solid Depth-Write 3D Scabbard + Sacred Dome + Counter Slash) ====================
    private void riposte(FxRiposte x,double age){
        double life=16.0;
        var entity=world.getEntity(x.casterId());
        Vec3 base=entity==null||entity.isInvisible()?x.pos():entity.getPosition(partial);
        var fwd=Vec3.directionFromRotation(0,x.yaw());
        var right=side(fwd);
        boolean selfFirst=firstPerson&&x.casterId()==localId;
        // Place cleanly forward-right so it reads crisply in both 1st and 3rd person without shrinking into a toothpick
        var center=base.add(0,1.16,0).add(fwd.scale(selfFirst?1.08:.82)).add(right.scale(selfFirst?.24:.12));

        double popIn=smooth(age/1.4);
        double fadeOut=1-smooth((age-10.5)/(life-10.5));
        double scabbardScale=(1.32+.12*Math.sin(Math.min(Math.PI,age*.7)))*popIn*fadeOut;

        // 1. 24-part 3D Avalon Scabbard rendered with SOLID DEPTH WRITE (zero self-transparency sorting bugs!)
        if(scabbardScale>.02){
            var d=center.subtract(eye);
            pose.pushPose();
            try{
                pose.translate(d.x,d.y,d.z);
                pose.mulPose(Axis.YP.rotationDegrees(-x.yaw()+12f*(float)Math.sin(age*.18)));
                pose.mulPose(Axis.ZP.rotationDegrees(-18f));
                pose.scale((float)scabbardScale,(float)scabbardScale,(float)scabbardScale);
                pose.translate(-.5,-13./16.0,-.5);
                mc.getItemRenderer().renderModelLists(
                    mc.getModelManager().getModel(SHEATH),ItemStack.EMPTY,
                    LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,pose,
                    batch.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)));
            }finally{pose.popPose();}
        }

        double sealAlpha=fadeOut*(selfFirst?.58:1.0);
        // 2. Front Dual Royal Barrier Seals (Body + Additive Glow)
        if(age>.5){
            double st=smooth((age-.5)/2.2);
            double rSeal=1.88*st;
            tile("fx_avalon_seal",false,center.subtract(fwd.scale(.05)),right,UP,rSeal,age*.14,WHITE,.88*sealAlpha,.9);
            tile("fx_avalon_seal",true, center.subtract(fwd.scale(.03)),right,UP,rSeal*1.03,age*.14,GOLD,.68*sealAlpha,.9);
        }
        if(age>1.2){
            double ct=smooth((age-1.2)/2.4);
            tile("fx_corona_glyph",true,center.add(fwd.scale(.06)),right,UP,1.45*ct,-age*.22,GOLD,.92*sealAlpha,.9);
        }

        if(age<8){
            double open=smooth(age/2), strength=(1-smooth((age-3)/5))*(selfFirst?.36:1);
            tile("corona_glyph",false,center,right,UP,1.08*open,age*.33,GOLD,strength,.9);
            dome(base.add(0,1.08,0),fwd,right,UP,1.93*open,1.35*open,age,AZURE,strength,false);
        }
        // 3. Ground Royal Avalon Sanctuary Circle
        tile("fx_avalon_seal",false,base.add(0,.05,0),EAST,UP.cross(EAST),2.15*popIn,-age*.10,WHITE,.72*fadeOut,0);
        tile("fx_holy_ring",true,base.add(0,.07,0),EAST,UP.cross(EAST),2.35*popIn,age*.16,GOLD,.65*fadeOut,0);

        // 4. Instant Shockwave Ring Expansion (0..7 tick)
        if(age<7.5){
            double bt=sat(age/7.5);
            double rWave=.75+2.9*smooth(bt);
            tile("fx_holy_ring",true,center,right,UP,rWave,age*.25,GOLD,(1-bt)*.95*sealAlpha,.95);
            tile("fx_holy_orb",true,center,right,UP,1.25*(1-bt),age*.2,WHITE,(1-bt)*.65*(selfFirst?.35:.85),1.0);
        }

        // 5. Counter-Attack Cross Slash & Golden Shards Explosion
        if(x.countered()&&age>=1.0&&age<10.0){
            double kt=sat((age-1.0)/9.0);
            var hitCenter=center.add(fwd.scale(.55));
            tile("fx_holy_slash",true,hitCenter,right,UP,2.25*(.45+.75*smooth(kt)),.42+kt*.2,GOLD,(1-kt)*.95*sealAlpha,1.0);
            tile("fx_holy_slash",true,hitCenter,right,UP,1.55*(.45+.65*smooth(kt)),-.35,WHITE,(1-kt)*.85*sealAlpha,1.0);
        }
        if(age>=2.5){
            double t=sat((age-2.5)/(life-2.5));
            int count=low?6:14;
            for(int i=0;i<count;i++){
                double ang=i*TAU/count+t*.45;
                double rad=.65+t*(2.35+(i%3)*.45);
                var p=center.add(right.scale(Math.cos(ang)*rad)).add(0,Math.sin(ang)*rad*.75+t*.55,0).add(fwd.scale(t*.65));
                spark("avalon_shard",true,p,.34*(1-t*.4),age*.4+i,GOLD,(1-t)*sealAlpha);
                if(i%2==0)spark("star_splinter",true,p.add(0,.18,0),.28*(1-t*.5),-age*.5+i,WHITE,(1-t)*.9*sealAlpha);
            }
        }
    }

    // ==================== HIT BURST (Z Wind Cut / C Holy Cross) ====================
    private void hitBurst(FxHit h,double age){
        double t=sat(age/9.0), fade=1-smooth(t);
        boolean holy=h.kind()==2;
        int mainCol=holy?GOLD:CYAN;
        int coreCol=holy?WHITE:ICE;
        double sc=holy?1.85:1.35;
        if(!holy){
            spark("fx_holy_slash",false,h.pos(),2.25,.48,NAVY,fade);
            spark("fx_holy_slash",false,h.pos(),1.89,.48,ICE,fade);
            spark("fx_holy_ring",false,h.pos(),.36+1.55*smooth(t),age*.33,CYAN,fade);
        }
        spark("fx_holy_slash",true,h.pos(),sc*(.45+.75*smooth(t)),.35+t*.25,mainCol,fade*.95);
        spark("fx_holy_slash",true,h.pos(),sc*(.30+.45*smooth(t)),-.42,coreCol,fade*.9);
        spark("fx_holy_ring",true,h.pos(),sc*(.35+1.15*smooth(t)),age*.3,mainCol,fade*.85);
        if(holy)spark("fx_holy_orb",true,h.pos(),1.45*fade,age*.2,GOLD,fade*.8);
        int cnt=low?4:8;
        for(int i=0;i<cnt;i++){
            double a=i*TAU/cnt+h.pos().x;
            var dir=new Vec3(Math.cos(a),Math.sin(i*1.9)*.65+.2,Math.sin(a)).normalize();
            var p=h.pos().add(dir.scale(.35+t*sc*1.35));
            if(!holy)spark("avalon_shard",false,p,.24*fade,a+age*.42,CYAN,fade);
            spark("star_splinter",true,p,.26*fade,age*.5+i,coreCol,fade*.9);
        }
    }

    // ==================== C-1: EXCALIBUR 3-STAGE CHARGE (Live Aim + Stage Pulse + Expanding Corridor) ====================
    private void charge(FxLightCharge c,double age){
        double maxT=Math.max(1,c.maxChargeTicks());
        double t=sat(age/maxT);
        int stage=Math.min(3,(int)(age/20.0));
        double curRadius=c.baseRadius()+3.0*stage; // 6 / 9 / 12 / 15
        double curLen=Math.round(c.baseRange()*(1.0+0.5*stage));

        var entity=world.getEntity(c.casterId());
        Vec3 origin=entity!=null?entity.getEyePosition(partial):c.origin();
        Vec3 axis=entity!=null?entity.getViewVector(partial).normalize():c.aim();
        Vec3 feet=entity!=null?entity.getPosition(partial):origin.add(0,-1.55,0);
        var a=side(axis); var b=axis.cross(a);
        boolean selfFirst=firstPerson&&c.casterId()==localId;

        // 1. Caster's Ground Royal Crown Circle (expands with charge stage!)
        double groundR=(3.2+stage*1.15)*(.65+.35*smooth(t));
        tile("fx_corona_glyph",false,feet.add(0,.05,0),EAST,UP.cross(EAST),groundR,age*.14,GOLD,.75*(.5+.5*t),0);
        tile("fx_corona_glyph",true, feet.add(0,.07,0),EAST,UP.cross(EAST),groundR*1.05,-age*.22,stage>=2?WHITE:GOLD,.88*(.45+.55*t),0);
        tile("fx_holy_ring",true,feet.add(0,.09,0),EAST,UP.cross(EAST),groundR*.72*(1.2-.25*t),age*.28,WHITE,.78*(.45+.55*t),0);

        if(!selfFirst){
            var crown=origin.subtract(axis.scale(.68)).add(0,.54,0);
            tile("avalon_seal",false,crown,a,b,1.42+stage*.42,age*.05,WHITE,.82,1);
            tile("corona_glyph",true,crown,a,b,1.32+stage*.42,-age*.085,GOLD,.92,1);
        }
        // 2. Blazing Solar Core & Tightening Crown Ring in front of sword
        var tip=origin.add(axis.scale(2.15));
        double pulse=1.0+(.12+stage*.05)*Math.sin(age*(1.1+stage*.3));
        double coreSize=(.55+1.65*smooth(t)+stage*.25)*pulse*(1-.52*smooth((age-maxT+3)/3));
        tile("fx_corona_glyph",true,tip,a,b,2.8-1.1*t+stage*.3,age*(.24+stage*.08),GOLD,(.55+.45*t)*(selfFirst?.42:1.0),1.2);
        tile("fx_holy_ring",true,tip,a,b,2.1-.6*t+stage*.25,-age*(.30+stage*.08),WHITE,(.50+.50*t)*(selfFirst?.38:1.0),1.2);
        spark("fx_holy_orb",true,tip,coreSize,age*.22,stage>=2?WHITE:GOLD,(.65+.35*t)*(selfFirst?.32:.95));

        // Stage-up burst ring whenever crossing 1s / 2s / 3s!
        if(stage>=1){
            double sinceStage=age-stage*20.0;
            if(sinceStage>=0&&sinceStage<8.0){
                double st=sinceStage/8.0;
                tile("fx_holy_ring",true,tip,a,b,1.2+(2.5+stage*1.2)*smooth(st),age*.3,WHITE,(1-st)*.95*(selfFirst?.5:1.0),1.2);
            }
        }

        // 3. Violent Inward-Sucking Anime Energy Streams (intensifies per stage)
        int streams=low?10:(14+stage*4);
        for(int i=0;i<streams;i++){
            double phase=(age*.065*(1+stage*.22)+(i*.618))%1.0;
            double rad=(1-phase)*(4.2+stage*1.4+(i%3)*.55);
            double ang=i*2.399+age*(.22+stage*.06);
            var outer=tip.add(radial(a,b,ang).scale(rad)).add(axis.scale(Math.sin(i*1.7)*1.2*(1-phase)));
            var inner=tip.add(radial(a,b,ang).scale(Math.max(.1,rad-1.35))).add(axis.scale(Math.sin(i*1.7)*.6*(1-phase)));
            ribbon("fx_beam_core",true,outer,inner,(.08+stage*.02)*(.5+.5*phase),stage>=2?WHITE:GOLD,(1-Math.abs(phase-.5)*1.8)*.88*(selfFirst?.42:1.0),1.2);
            spark("star_splinter",true,outer,.26+.06*stage,age*.5+i,WHITE,.9*(selfFirst?.48:1.0));
        }

        for(int i=0;i<(low?6:18);i++){
            double h=(age*.045+i*.618)%1;
            var p=feet.add(radial(EAST,UP.cross(EAST),i*2.4+age*.07).scale((1-h)*groundR)).add(0,3.85*h,0);
            spark("avalon_shard",false,p,.14+.06*stage,age*.05,GOLD,Math.sin(h*Math.PI));
        }
        // 4. Crisp Live Corridor Warning Boundary (shows current stage radius: 6 / 9 / 12 / 15)
        var out=glow("fx_beam_core");
        int wires=low?6:8;
        for(int i=0;i<wires;i++){
            double ang=i*TAU/wires+age*.05;
            var dir=radial(a,b,ang);
            var p=origin.add(dir.scale(curRadius-.08));
            var half=radial(a,b,ang+Math.PI/2).scale(.14+stage*.03);
            for(double z=0;z<curLen;z+=6){
                double next=Math.min(z+6,curLen);
                Vec3 s0=p.add(axis.scale(z)), s1=p.add(axis.scale(next));
                quad(out,s0.subtract(half),s0.add(half),s1.add(half),s1.subtract(half),
                    0,z/10,1,next/10,stage>=2?WHITE:GOLD,.30+.24*t,1.6);
            }
        }
        var midRing=origin.add(axis.scale(Math.min(18.0,curLen*.5)));
        tile("fx_holy_ring",true,midRing,a,b,curRadius,-age*.12,GOLD,.42+.22*t,1.5);
    }

    // Faceted hemisphere with illuminated meridians. The pole is always on the
    // confirmed wavefront; the cap extends back into the beam.
    private void dome(Vec3 base,Vec3 axis,Vec3 a,Vec3 b,double radius,double depth,double age,int tint,double alpha,boolean solar){
        int n=low?12:high?32:20,rows=low?4:7;
        var out=body("fx_beam_core");
        for(int i=0;i<n;i++){
            var u=radial(a,b,TAU*i/n);var v=radial(a,b,TAU*(i+1)/n);
            Vec3 p=base.add(u.scale(radius)),q=base.add(v.scale(radius));
            for(int k=1;k<=rows;k++){
                double t=k*Math.PI/(2*rows),r=radius*Math.cos(t);
                var center=base.add(axis.scale(depth*Math.sin(t)));
                var x=center.add(u.scale(r));var y=center.add(v.scale(r));
                double wave=.5+.5*Math.cos(k*1.4-age*1.8);
                facet(out,p,q,y,x,(k+i)%3==0?tint:solar?0xff9223:0x1648ac,alpha*(.07+.14*wave));
                facet(out,p,q,q.lerp(y,.064),p.lerp(x,.064),solar?GOLD:ICE,alpha*(.33+.49*wave));
                if(!solar||i%4==0)facet(out,p,p.lerp(q,.045),x.lerp(y,.045),x,solar?WHITE:GOLD,.72*alpha);
                p=x;q=y;
            }
        }
    }
    // Reuse each angular sample along the axis. Short strips keep fog interpolation
    // and camera fade local when the far end exceeds the view distance.
    private void tube(String texture,boolean add,Vec3 base,Vec3 end,Vec3 a,Vec3 b,int n,double radius,
                      double scroll,double cycles,int color,double alpha,boolean spiral){
        if(alpha<.003||radius<=0)return;
        var out=pick(texture,add);
        int strips=Math.max(1,(int)Math.ceil(base.distanceTo(end)/(low?16:10)));
        Vec3 prev=a.scale(radius);
        for(int i=1;i<=n;i++){
            var next=radial(a,b,TAU*i/n).scale(radius);
            var p=base.add(prev);var q=base.add(next);
            for(int k=1;k<=strips;k++){
                double t=k/(double)strips;
                var mid=base.lerp(end,t);var x=mid.add(prev);var y=mid.add(next);
                quad(out,p,q,y,x,spiral?(i-1.)/n:.38,scroll+cycles*(k-1)/strips,
                    spiral?i/(double)n:.62,scroll+cycles*t,color,alpha,1.5);
                p=x;q=y;
            }
            prev=next;
        }
    }
    private void beam(FxLightRelease r,double age){
        double R=r.radius(), travel=Math.ceil(r.length()/r.speed());
        double len=Math.min(r.length(),age*r.speed());
        if(len<.02)return;
        var axis=r.aim();var a=side(axis);var b=axis.cross(a);
        var origin=r.origin();var head=origin.add(axis.scale(len));
        double endAge=age-travel-r.duration();
        double ash=1-smooth(endAge/12);
        double fade=1-smooth(endAge/6);
        double collapse=1-.96*smooth(endAge/6);
        double surge=1-smooth(age/8);
        var d=eye.subtract(origin);
        double zEye=d.dot(axis);
        double lateral=d.subtract(axis.scale(zEye)).length();
        boolean inside=zEye>=-Math.max(5,R)&&zEye<=len+2&&lateral<R;
        double axial=smooth(lateral/(R*.86));
        boolean self=firstPerson&&r.casterId()==localId;
        double visibility=inside?(self?.088:.16)+axial*.24:1;
        if(lateral<R && zEye<0 && zEye>=-R*3)visibility=Math.min(visibility,.12+.28*axial);
        double power=visibility*fade;
        int segments=low?20:high?64:40;
        int coreSegments=low?10:high?28:18;
        double size=R/6;
        if(fade>0){
            // A hot white spine wrapped in amber glass and two separately moving helices.
            double pulse=1+.048*Math.sin(age*1.2);
            double core=R*.265*pulse*collapse;
            tube("fx_beam_mantle",false,origin,head,a,b,coreSegments,R*.83*collapse,-age*.09,len/17,0xff9c25,.16*power,false);
            tube("fx_beam_core",false,origin,head,a,b,coreSegments,core*1.62,-age*.21,len/9,0xffad20,.45*power,false);
            tube("fx_beam_core",false,origin,head,a,b,coreSegments,core,-age*.28,len/8,0xffed94,.86*power,false);
            tube("fx_beam_core",true,origin,head,a,b,coreSegments,core*.78,-age*.31,len/7,WHITE,.83*power,false);
            for(int i=0;i<2;i++){
                var half=radial(a,b,i*Math.PI/2+age*.14).scale(core*2.5);
                quad(glow("fx_beam_core"),origin.subtract(half),origin.add(half),head.add(half),head.subtract(half),
                    0,0,1,len/8,WHITE,.54*power,1.4);
            }
            tube("fx_beam_helix",false,origin,head,a,b,segments,R,-age*.073,len/(R*3.2),0xffb025,.88*power,true);
            tube("fx_beam_helix",true,origin,head,a,b,segments,R*.953,age*.067,-len/(R*3.2),GOLD,.73*power,true);
            // Counter-rotating gilt rails with a dark amber edge, readable against sky.
            if(!low){
                int spans=Math.min(96,Math.max(6,(int)Math.ceil(len*11/R)));
                for(int sign:new int[]{-1,1}){
                    var out=body("fx_beam_core");
                    Vec3 prev=null,inner=null;
                    for(int k=0;k<=spans;k++){
                        double z=len*k/spans,angle=sign*(z*1.44/R-age*.12)+(sign<0?Math.PI:0);
                        var v=radial(a,b,angle);
                        var p=origin.add(axis.scale(z));
                        var next=p.add(v.scale(R*.96));var edge=p.add(v.scale(R*.89));
                        if(prev!=null){
                            facet(out,prev,inner,edge,next,0xc1560a,.86*power);
                            facet(out,prev,prev.lerp(inner,.54),next.lerp(edge,.54),next,0xfff3a4,power);
                        }
                        if(k%7==3)spark("star_splinter",true,edge,R*.09,angle,WHITE,power);
                        prev=next;inner=edge;
                    }
                }
            }
            int filaments=low?8:high?28:16;
            for(int i=0;i<filaments;i++){
                double u=(age*.138+i*.618)%1;
                var offset=radial(a,b,i*2.4+age*.043).scale(R*(.38+.054*(i%10))*collapse);
                var p=origin.add(offset);
                ribbon("fx_beam_core",true,p.add(axis.scale(len*Math.max(0,u-.23))),p.add(axis.scale(len*u)),
                    (.046+.022*(i%4))*size,i%3==0?WHITE:GOLD,power*Math.sin(u*Math.PI),1.3);
            }
            // Coronation seals, rearward exhaust, and the release flash.
            var mouth=origin.add(axis.scale(Math.min(1.5,len)));
            tile("fx_avalon_seal",false,mouth,a,b,R*(.86+.08*surge),age*.035,WHITE,.78*power,1.1);
            tile("corona_glyph",true,mouth,a,b,R*.71,-age*.092,GOLD,.84*power,1.1);
            if(surge>0){
                spark("star_splinter",true,mouth,R*1.35,age*.036,WHITE,power*surge);
                for(int i=0;i<(low?5:12);i++){
                    var v=radial(a,b,i*2.4);
                    var x=mouth.add(v.scale(R*.39));
                    ribbon("fx_beam_core",true,x,x.add(v.scale(R*.53)).subtract(axis.scale((1-surge)*4)),.14,GOLD,power*surge,1);
                }
            }
            for(int i=0;i<3;i++){
                double lag=R*(.25+i*.47);
                if(len<lag)continue;
                var p=head.subtract(axis.scale(lag));
                tile("fx_holy_ring",false,p,a,b,R*(.96-i*.14),age*.16+i,i==1?WHITE:GOLD,power*.91,1.1);
            }
            double depth=Math.min(len,R*.94);
            double impact=age-travel;
            dome(head.subtract(axis.scale(depth)),axis,a,b,R*.99,depth,age,GOLD,power,true);
            var center=head.subtract(axis.scale(Math.min(.12,len*.5)));
            tile("fx_holy_orb",true,center,a,b,R*.92,age*.23,WHITE,power*.85,1);
            if(impact>=0){
                tile("avalon_seal",false,center,a,b,R*(.34+.66*smooth(impact/5)),age*.084,WHITE,.84*power,1);
                for(int i=0;i<(low?5:14);i++){
                    double t=(impact*.117+i*.618)%1;
                    var v=radial(a,b,i*2.4+age*.07);
                    var p=center.add(v.scale(R*(.26+.68*t))).subtract(axis.scale(Math.min(len*.68,t*t*R)));
                    spark("star_splinter",true,p,.53*size,age*.27+i,WHITE,power*(1-t));
                }
            }
            for(var g:r.ground()){
                double z=g.pos().subtract(origin).dot(axis);
                if(z>len)continue;
                var p=g.pos().add(g.normal().scale(.04));var y=g.normal().cross(EAST);
                double radius=R*smooth((len-z)/4);
                tile("fx_ground_echo",false,p,EAST,y,radius,age*.05,GOLD,.42*power,0);
                tile("fx_corona_glyph",true,p.add(0,.018,0),EAST,y,radius*.76,-age*.065,WHITE,.25*power,0);
            }
        }
        int count=low?8:high?32:18;
        for(int i=0;i<count;i++){
            double t=(i*.618+Math.min(age,travel+r.duration())*.051)%1;
            var off=radial(a,b,i*2.4+age*.088).scale(R*(.48+.057*(i%8)));
            var p=origin.add(axis.scale(len*t)).add(off).add(0,sat(endAge/12)*(1+i%3),0);
            spark(i%3==0?"star_splinter":"avalon_shard",true,p,(.22+.064*(i%4))*Math.sqrt(size)*ash,age*.31+i,GOLD,ash*(inside?.44:.95));
        }
    }
}
