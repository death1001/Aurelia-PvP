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
    private static long clock,lastBlock;
    private record Cue(Fx fx,long birth,double life){}

    static void clear(){
        cues.clear();world=null;clock=lastBlock=0;
    }
    private static boolean ready(){
        var level=Minecraft.getInstance().level;
        if(level!=world){clear();world=level;}
        return world!=null;
    }
    static void receive(Fx fx){
        if(!ready())return;
        double life=11;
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
            life=r.length()/r.speed()+Math.max(1,r.duration());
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
    private static final MultiBufferSource.BufferSource batch=MultiBufferSource.immediate(new BufferBuilder(262144));
    private final PoseStack pose;
    private final Vec3 eye;
    private final boolean low,firstPerson;
    private final int localId;
    private final float partial;
    private final Minecraft mc=Minecraft.getInstance();

    private ExcaliburFx(RenderLevelStageEvent e){
        pose=e.getPoseStack();eye=e.getCamera().getPosition();partial=e.getPartialTick();
        low=mc.options.particles().get()==ParticleStatus.MINIMAL||mc.options.graphicsMode().get()==GraphicsStatus.FAST;
        firstPerson=mc.options.getCameraType().isFirstPerson();
        localId=mc.player==null?-1:mc.player.getId();
    }
    static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||!ready()||cues.isEmpty())return;
        var frame=new ExcaliburFx(e);
        try{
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

    private static Vec3 ray(FxWind z,int i){
        double t=Math.toRadians(z.yaw()+z.angle()*(i/24.-.5));
        return new Vec3(-Math.sin(t),0,Math.cos(t));
    }

    // ==================== Z: WIND SWEEP (3-Layer Sweeping Razor Crescents) ====================
    private void wind(FxWind z,double age){
        double life=11.0;
        double fadeIn=smooth(age/1.2), fadeOut=1-smooth((age-5.8)/(life-5.8));
        double master=fadeIn*fadeOut;
        boolean selfFirst=firstPerson&&z.casterId()==localId;
        double fpScale=selfFirst?.62:1.0;

        // Muzzle air-burst shockwave ring (0..4.5 tick)
        if(age<4.8){
            double mt=sat(age/4.8);
            var fwd=ray(z,12);
            var right=side(fwd);
            var up=fwd.cross(right);
            var pos=z.origin().add(fwd.scale(1.3+mt*1.6)).add(0,-.22,0);
            tile("fx_holy_ring",true,pos,right,up,.65+2.1*smooth(mt),age*.22,CYAN,(1-mt)*.75*fpScale,1.1);
        }

        // 3 sweeping crescent blades: [0] Main Razor Front, [1] Cross-Tilted Secondary, [2] Low Ground Air Wave
        int layers=low?2:3;
        for(int layer=0;layer<layers;layer++){
            double delay=layer==0?0:(layer==1?.65:1.15);
            double t=Math.max(0,age-delay);
            double sweep=smooth(t/5.2);
            double front=1.25+13.75*sweep;
            double band=(layer==0?2.65:(layer==1?2.25:3.1))*(.45+.55*smooth(t/2.0));
            double yOff=layer==0?-.22:(layer==1?-.42:-.88);
            double tilt=(layer==0?.24:(layer==1?-.46:.06)); // dramatic diagonal anime slash tilt across the arc
            double lFade=master*(layer==0?1.0:(layer==1?.82:.58))*fpScale;

            // Pass 0: Translucent Body (high daylight visibility), Pass 1: Additive Razor Glow
            for(int pass=0;pass<2;pass++){
                boolean add=pass==1;
                if(add&&layer==2)continue; // keep ground ripple crisp translucent
                var out=pick("fx_wind_strip",add);
                int col=add?(layer==0?ICE:CYAN):(layer==0?CYAN:0x38C6FF);
                double pAlpha=lFade*(add?(layer==0?.92:.68):(layer==0?.78:.56));
                double pBand=add?band*.72:band;

                for(int i=0;i<24;i++){
                    double r0=z.radii()[i], r1=z.radii()[i+1];
                    double far0=Math.min(front,r0), far1=Math.min(front,r1);
                    if(Math.max(far0,far1)<=.25)continue;
                    double near0=Math.max(.1,far0-pBand), near1=Math.max(.1,far1-pBand);
                    double v0=i/24.0, v1=(i+1)/24.0;
                    double c0=v0-.5, c1=v1-.5;
                    var d0=ray(z,i); var d1=ray(z,i+1);

                    // Curved 3D blade profile: pitched across arc & cupped from leading edge to wake
                    double yFar0=yOff+tilt*c0*3.2+.16;
                    double yNear0=yOff+tilt*c0*2.6-.32;
                    double yFar1=yOff+tilt*c1*3.2+.16;
                    double yNear1=yOff+tilt*c1*2.6-.32;

                    Vec3 pNear0=z.origin().add(d0.scale(near0)).add(0,yNear0,0);
                    Vec3 pFar0 =z.origin().add(d0.scale(far0)).add(0,yFar0,0);
                    Vec3 pFar1 =z.origin().add(d1.scale(far1)).add(0,yFar1,0);
                    Vec3 pNear1=z.origin().add(d1.scale(near1)).add(0,yNear1,0);

                    quad(out,pNear0,pFar0,pFar1,pNear1,0,v0,1,v1,col,pAlpha,1.2);
                }
            }
        }

        // High-speed wind streamers & star splinters along advancing front + wall edges
        if(age>=1.5){
            double st=sat((age-1.5)/9.5);
            int step=low?3:2;
            for(int i=1;i<24;i+=step){
                double maxR=z.radii()[i];
                if(maxR<.6)continue;
                double dist=Math.min(maxR-.2,1.6+13.4*smooth((age-1.0)/5.5)+Math.sin(i*1.7)*.7);
                var d=ray(z,i);
                double y=-.25+Math.sin(i*2.3+age*.35)*.45+st*.25;
                var pos=z.origin().add(d.scale(dist)).add(0,y,0);
                var tail=z.origin().add(d.scale(Math.max(.2,dist-1.35))).add(0,y-.08,0);
                ribbon("fx_beam_core",true,tail,pos,.075*(1-st),ICE,(1-st)*.72*fpScale,1.1);
                spark("star_splinter",true,pos,.30*(1-st*.5),i*1.3+age*.45,ICE,(1-st)*.92*fpScale);
            }
        }
    }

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
        spark("fx_holy_slash",true,h.pos(),sc*(.45+.75*smooth(t)),.35+t*.25,mainCol,fade*.95);
        spark("fx_holy_slash",true,h.pos(),sc*(.30+.45*smooth(t)),-.42,coreCol,fade*.9);
        spark("fx_holy_ring",true,h.pos(),sc*(.35+1.15*smooth(t)),age*.3,mainCol,fade*.85);
        if(holy)spark("fx_holy_orb",true,h.pos(),1.45*fade,age*.2,GOLD,fade*.8);
        int cnt=low?4:8;
        for(int i=0;i<cnt;i++){
            double a=i*TAU/cnt+h.pos().x;
            var dir=new Vec3(Math.cos(a),Math.sin(i*1.9)*.65+.2,Math.sin(a)).normalize();
            var p=h.pos().add(dir.scale(.35+t*sc*1.35));
            spark("star_splinter",true,p,.26*fade,age*.5+i,coreCol,fade*.9);
        }
    }

    // ==================== C-1: EXCALIBUR 3-STAGE CHARGE (Live Aim + Stage Pulse + Expanding Corridor) ====================
    private void charge(FxLightCharge c,double age){
        double maxT=Math.max(1,c.maxChargeTicks());
        double t=sat(age/maxT);
        int stage=Math.min(3,(int)(age/20.0));
        double curRadius=c.baseRadius()+3.0*stage; // 6 / 9 / 12 / 15
        double curLen=Math.min(60.0,c.baseRange()*(1.0+0.5*stage));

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

        // 2. Blazing Solar Core & Tightening Crown Ring in front of sword
        var tip=origin.add(axis.scale(2.15));
        double pulse=1.0+(.12+stage*.05)*Math.sin(age*(1.1+stage*.3));
        double coreSize=(.55+1.65*smooth(t)+stage*.25)*pulse;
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

    // ==================== C-2: EXCALIBUR RELEASE (7-Layer Anime Solar Beam + Dynamic Stage Radius & Duration) ====================
    private void beam(FxLightRelease r,double age){
        double len=Math.min(r.length(),age*r.speed());
        if(len<=.1)return;
        var axis=r.aim(); var a=side(axis); var b=axis.cross(a);
        double travel=r.length()/r.speed();
        double afterglow=Math.max(1.0,r.duration());
        double tAfter=sat((age-travel)/afterglow);
        double R=r.radius(); // 6 / 9 / 12 / 15 blocks!
        double rScale=R/3.0; // 2x / 3x / 4x / 5x!

        // Roar at full blazing power for first 52% of afterglow, then majestic anime dissipation over remaining 48%
        double peakHold=1-smooth((tAfter-.50)/.50);
        double coreFade=1-smooth((tAfter-.55)/.45);
        double outerFade=1-smooth((tAfter-.42)/.58);
        double coreWidthScale=tAfter<.50?(1.0+.09*Math.sin(age*1.1)):Math.max(.06,1.0-smooth((tAfter-.50)/.50)*.94);
        double outerRadiusScale=tAfter<.50?(1.0+.025*Math.sin(age*.85)):(1.0+.06*smooth((tAfter-.50)/.50));
        double coreRadius=1.12*rScale*coreWidthScale;
        double mantleRadius=2.55*rScale*(tAfter<.50?1.0:(1.0-.14*tAfter));
        double helixRadius=R*Math.min(1.0,outerRadiusScale); // strictly <= R!

        double nearFade=1.85+r.stage()*.35;
        boolean selfFirst=firstPerson&&r.casterId()==localId;
        double stepOuter=Math.max(3.0,len/22.0);
        double stepCore=Math.max(2.5,len/26.0);

        // 1. Ground Royal Circle beneath caster during blast
        var entity=world.getEntity(r.casterId());
        Vec3 feet=entity!=null?entity.getPosition(partial):r.origin().add(0,-1.55,0);
        if(outerFade>.02){
            tile("fx_corona_glyph",false,feet.add(0,.05,0),EAST,UP.cross(EAST),(2.4+R*.45)*(1+.08*tAfter),age*.18,GOLD,.68*outerFade,0);
            tile("fx_holy_ring",true,feet.add(0,.07,0),EAST,UP.cross(EAST),(2.7+R*.50)*(1+.12*tAfter),-age*.22,GOLD,.75*outerFade,0);
        }

        // 2. Triple Muzzle Shockwave Rings + Muzzle Solar Flare
        if(age<24){
            for(int k=0;k<3;k++){
                double mt=sat((age-k*2.2)/17.0);
                if(mt<=0||mt>=1)continue;
                var mp=r.origin().add(axis.scale(2.0+k*1.5+mt*4.8));
                double mr=rScale*(1.20+2.15*smooth(mt));
                tile("fx_holy_ring",true,mp,a,b,mr,age*.22*(k%2==0?1:-1),k==0?WHITE:GOLD,(1-mt)*.92*(selfFirst?.42:1.0),nearFade);
            }
            if(age<14){
                double mf=1-sat(age/14.0);
                spark("fx_holy_orb",true,r.origin().add(axis.scale(2.4)),2.0*rScale*mf,age*.25,WHITE,mf*(selfFirst?.26:.95));
            }
        }

        // 3. Volumetric Golden Mantle Cylinder (Body pass first for rich daylight saturation)
        int mantleSegs=low?16:28;
        var mantleBody=body("fx_beam_mantle");
        double vScroll=-age*.22;
        for(double z=0;z<len;z+=stepOuter){
            double next=Math.min(z+stepOuter,len);
            var o0=r.origin().add(axis.scale(z)); var o1=r.origin().add(axis.scale(next));
            double v0=z/14.0+vScroll, v1=next/14.0+vScroll;
            for(int i=0;i<mantleSegs;i++){
                double u0=i/(double)mantleSegs, u1=(i+1.0)/mantleSegs;
                var p0=radial(a,b,TAU*u0).scale(mantleRadius);
                var p1=radial(a,b,TAU*u1).scale(mantleRadius);
                quad(mantleBody,o0.add(p0),o0.add(p1),o1.add(p1),o1.add(p0),0.22,v0,0.78,v1,DEEP_GOLD,.36*outerFade,nearFade);
            }
        }

        // 4. Blazing Cylindrical Inner Core (Solid-look from EVERY angle — Body + Additive Glow)
        int coreSegs=low?12:20;
        for(int pass=0;pass<2;pass++){
            var out=pick("fx_beam_core",pass==1);
            double rad=pass==0?coreRadius*.92:coreRadius*1.12;
            int col=pass==0?GOLD:WHITE;
            double al=pass==0?.82*coreFade:.95*coreFade;
            for(double z=0;z<len;z+=stepCore){
                double next=Math.min(z+stepCore,len);
                var o0=r.origin().add(axis.scale(z)); var o1=r.origin().add(axis.scale(next));
                double v0=z/11.0-age*.32, v1=next/11.0-age*.32;
                for(int i=0;i<coreSegs;i++){
                    double u0=i/(double)coreSegs, u1=(i+1.0)/coreSegs;
                    var p0=radial(a,b,TAU*u0).scale(rad);
                    var p1=radial(a,b,TAU*u1).scale(rad);
                    quad(out,o0.add(p0),o0.add(p1),o1.add(p1),o1.add(p0),0.25,v0,0.75,v1,col,al,nearFade);
                }
            }
        }

        // 5. Rotating Twin Cross-Blades inside core (Additive blazing anime shine)
        var coreCross=glow("fx_beam_core");
        double rot=age*.24;
        var ca=radial(a,b,rot).scale(1.80*rScale*coreWidthScale);
        var cb=radial(a,b,rot+Math.PI/2).scale(1.80*rScale*coreWidthScale);
        for(var half:new Vec3[]{ca,cb}){
            for(double z=0;z<len;z+=stepCore){
                double next=Math.min(z+stepCore,len);
                var p=r.origin().add(axis.scale(z)); var q=r.origin().add(axis.scale(next));
                quad(coreCross,p.subtract(half),p.add(half),q.add(half),q.subtract(half),0,z/11.0-age*.35,1,next/11.0-age*.35,WHITE,.92*coreFade,nearFade);
            }
        }

        // 6. Twin Double-Helix Golden Energy Shell (Exact R outer radius — Body + Additive!)
        int helixSegs=low?20:40;
        double helixPitch=11.0*Math.sqrt(rScale);
        for(int pass=0;pass<2;pass++){
            var shell=pick("fx_beam_helix",pass==1);
            int col=pass==0?DEEP_GOLD:GOLD;
            double al=pass==0?.62*outerFade:.92*outerFade;
            double rShell=pass==0?helixRadius:helixRadius*.985;
            for(double z=0;z<len;z+=stepOuter){
                double next=Math.min(z+stepOuter,len);
                var o0=r.origin().add(axis.scale(z)); var o1=r.origin().add(axis.scale(next));
                double v0=z/helixPitch-age*.24, v1=next/helixPitch-age*.24;
                for(int i=0;i<helixSegs;i++){
                    double u0=i/(double)helixSegs, u1=(i+1.0)/helixSegs;
                    var p0=radial(a,b,TAU*u0).scale(rShell);
                    var p1=radial(a,b,TAU*u1).scale(rShell);
                    quad(shell,o0.add(p0),o0.add(p1),o1.add(p1),o1.add(p0),u0,v0,u1,v1,col,al,nearFade);
                }
            }
        }

        // 7. Surging Longitudinal Energy Shockwave Rings riding down the beam!
        int ringCount=low?4:(6+r.stage()*2);
        for(int i=0;i<ringCount;i++){
            double prog=((age*.11+i/(double)ringCount)%1.0);
            double z=prog*len;
            if(z<2.2)continue;
            double rFade=Math.sin(Math.PI*prog)*outerFade;
            var rp=r.origin().add(axis.scale(z));
            tile("fx_holy_ring",true,rp,a,b,R*(.94+.06*Math.sin(age+i)),age*.25+i,GOLD,.84*rFade,nearFade);
        }

        // 8. Endpoint / Wall-Impact Blazing Solar Dome & Expanding Impact Ring
        if(len>=r.length()-.5){
            var tip=r.origin().add(axis.scale(len));
            double impAge=Math.max(0,age-travel);
            double impPulse=1.0+.16*Math.sin(impAge*.8);
            spark("fx_holy_orb",true,tip,2.8*rScale*impPulse*peakHold,age*.2,GOLD,.95*peakHold);
            spark("fx_holy_orb",true,tip,1.6*rScale*peakHold,-age*.3,WHITE,.95*coreFade);
            tile("fx_holy_ring",true,tip.subtract(axis.scale(.15)),a,b,rScale*(2.1+1.5*smooth(impAge/8.0)),age*.22,GOLD,.88*outerFade,nearFade);
        }

        // 9. Spiraling Golden Shards & Rising Afterglow Embers (strictly inside R!)
        int embers=low?14:(28+r.stage()*6);
        for(int i=0;i<embers;i++){
            double frac=(i*.618033+age*.075)%1.0;
            double z=len*frac;
            double rad=(R*.90-(R*.07)*(i%5))*(1-tAfter*.22);
            double ang=i*2.4+age*.16;
            double lift=tAfter*tAfter*(2.0+r.stage()*.8+(i%4)*.65);
            var p=r.origin().add(axis.scale(z)).add(radial(a,b,ang).scale(rad)).add(0,lift,0);
            double ea=(1-smooth((tAfter-.55)/.45));
            spark(i%3==0?"star_splinter":"avalon_shard",true,p,(.38+.14*(i%3))*(1+r.stage()*.2)*ea,age*.35+i,i%3==0?WHITE:GOLD,.92*ea);
        }

        // 10. Server-Confirmed Ground Scorch Echoes (ZERO fake ground in mid-air!)
        for(var g:r.ground()){
            double z=g.pos().subtract(r.origin()).dot(axis);
            if(z<=len){
                double grow=smooth((len-z)/4.5);
                var gp=g.pos().add(g.normal().scale(.04));
                Vec3 gx=EAST, gy=g.normal().cross(EAST);
                tile("fx_ground_echo",false,gp,gx,gy,2.8*rScale*grow,age*.08,GOLD,.74*outerFade,0);
                tile("fx_ground_echo",true,gp.add(g.normal().scale(.02)),gx,gy,3.0*rScale*grow,-age*.12,GOLD,.84*outerFade,0);
            }
        }
    }
}
