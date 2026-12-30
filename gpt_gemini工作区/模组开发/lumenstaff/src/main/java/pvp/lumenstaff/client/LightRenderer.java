package pvp.lumenstaff.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.lumenstaff.FxPacket;
import pvp.lumenstaff.SpellGeometry;

import java.util.LinkedHashMap;
import java.util.List;

@Mod.EventBusSubscriber(modid = "lumenstaff", value = Dist.CLIENT)
public final class LightRenderer {
    private static final int MAX_EFFECTS = 128;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 EAST = new Vec3(1, 0, 0);
    private static final RenderType BEAM = layer("beam");
    private static final RenderType ORB = layer("orb");
    private static final RenderType RUNE = layer("rune");
    private static final RenderType SOLAR = layer("solar");
    private static final RenderType WING = layer("wing");
    private static final MultiBufferSource.BufferSource BATCH =
        MultiBufferSource.immediate(new BufferBuilder(16384));
    private static final LinkedHashMap<Integer, Effect> effects = new LinkedHashMap<>();
    private static ClientLevel level;
    private static long tick;

    private static final int PEARL = 0xf2ffff, CYAN = 0x83edff, BLUE = 0x4a9eff,
        VIOLET = 0xb879ff, GOLD = 0xffce6b, CREAM = 0xfff4c4;

    record Effect(int owner,int kind, List<Vec3> previous, List<Vec3> points,
                          long created, long updated, long expires) {
        Vec3 position(int i, double time) {
            return previous.get(i).lerp(points.get(i), clamp((time - updated) * .5, 0, 1));
        }
    }

    private LightRenderer() {}

    private static RenderType layer(String name) {
        return RenderType.entityTranslucent(new ResourceLocation("lumenstaff", "textures/effect/" + name + ".png"));
    }

    private static void syncLevel() {
        ClientLevel current = Minecraft.getInstance().level;
        if (current != level) {
            effects.clear();Motion.clear();join=null;
            level = current;
            tick = 0;
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        effects.clear();Motion.clear();join=null;
        level = null;
        tick = 0;
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        syncLevel();
        if (level != null && !Minecraft.getInstance().isPaused()) {
            tick++;Motion.tick();
            effects.values().removeIf(e -> e.expires <= tick);
        }
    }

    public static void receive(FxPacket packet) {
        syncLevel();
        if (level == null) return;
        if(packet.kind()!=12)Motion.receive(packet);
        int kind = packet.kind(), id = packet.id();
        if(kind==7 && effects.containsKey(id) && effects.get(id).kind==6){
            Effect oldDragon=effects.get(id);
            effects.put(id,new Effect(oldDragon.owner,11,oldDragon.points,oldDragon.points,tick,tick,tick+10));
            return;
        }
        if (kind == 7) {
            effects.remove(id);
            return;
        }
        if (kind < 1 || (kind > 6 && kind != 12) || packet.life() <= 0) return;
        List<Vec3> raw = packet.points();
        int n = raw.size();
        if (n < 1 || n > 16 || ((kind == 1 || kind >= 4) && n < 2)) return;
        for (Vec3 v : raw) {
            if (!Double.isFinite(v.x) || !Double.isFinite(v.y) || !Double.isFinite(v.z)) return;
        }
        List<Vec3> points = List.copyOf(raw);
        Effect old = effects.get(id);
        boolean continuing = old != null && old.kind == kind && old.points.size() == n && old.expires > tick;
        List<Vec3> previous = points;
        if (continuing && (kind == 2 || kind == 6)) {
            java.util.ArrayList<Vec3> sampled = new java.util.ArrayList<>(n);
            for (int i = 0; i < n; i++) sampled.add(old.position(i, tick));
            previous = List.copyOf(sampled);
        }
        if (old == null && effects.size() >= MAX_EFFECTS)
            effects.remove(effects.keySet().iterator().next());
        effects.put(id, new Effect(packet.owner(),kind, previous, points, continuing ? old.created : tick, tick,
                                   tick + Math.min(packet.life(), 240)));
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        syncLevel();
        join=null;
        if (effects.isEmpty()) return;
        double t = tick + event.getPartialTick();
        PoseStack stack = event.getPoseStack();
        Vec3 eye = event.getCamera().getPosition();
        // Submit camera-relative vertices to preserve precision far from world origin.
        PoseStack.Pose pose = stack.last();
        java.util.Set<Integer> wheels=new java.util.HashSet<>();
        for(var e:effects.values()){
            if(e.kind==6 && e.expires>t && DawnDragon.near(e,eye))DawnDragon.render(stack,e,t,eye);
        }
        DawnDragon.finish();
        for (RenderType type : List.of(BEAM, ORB, RUNE, WING, SOLAR)) {
            Draw d = new Draw(pose, BATCH.getBuffer(type), eye);
            for (Effect e : effects.values()) {
                if (e.expires <= t) continue;
                if(e.kind==6 && DawnDragon.near(e,eye) && type!=ORB)continue;
                Vec3 origin = e.points.get(0);
                boolean column = e.kind == 4 || e.kind == 5;
                double dx = origin.x - eye.x, dz = origin.z - eye.z;
                if ((column ? dx*dx + dz*dz : origin.distanceToSqr(eye)) > 256 * 256) continue;
                Vec3 p = e.position(0, t);
                double age = t - e.created;
                double fadeTicks = e.kind == 1 || e.kind == 2 || e.kind == 6 ? 2 : 3;
                float fade = (float)clamp((e.expires - t) / fadeTicks, 0, 1);
                boolean closeOrbit=e.kind==2 && eye.distanceToSqr(p)<14;
                if(closeOrbit)fade*=.36f;
                if(e.kind==11){
                    if(type==ORB && detail(p))for(int i=0;i<e.points.size();i++){
                        double u=age-(e.points.size()-1-i)*.54;
                        if(u>0 && u<5)sparks(d,e.points.get(i).add(0,u*.08,0),u,.3+u*.21,10,(float)(1-u/5));
                    }
                    continue;
                }
                if(e.kind==12){
                    Vec3 dir=e.points.get(1).normalize(), a=axis(dir), b=a.cross(dir).normalize();
                    double u=clamp(age/7,0,1), r=.16+.82*(1-(1-u)*(1-u));
                    if(type==SOLAR) d.billboard(p,.34+.55*u,CREAM,(float)((1-u)*.74)*fade,t*.1);
                    if(type==BEAM){
                        for(int j=0;j<12;j++){
                            double angle=j*Math.PI/6+.22*u;
                            Vec3 spoke=a.scale(Math.cos(angle)).add(b.scale(Math.sin(angle)));
                            Vec3 next=a.scale(Math.cos(angle+.32)).add(b.scale(Math.sin(angle+.32)));
                            d.cross(p.add(spoke.scale(r)),p.add(next.scale(r)),.055*(1-u)+.014,.024,j%3==0?CREAM:CYAN,fade);
                            if(j%2==0)d.cross(p.add(spoke.scale(r+.05)),p.add(spoke.scale(r+(.31*(1-u))+.05)),.065*(1-u),.012,PEARL,fade);
                        }
                    }
                    continue;
                }
                if(type==SOLAR && e.kind==2 && level.getEntity(e.owner) instanceof net.minecraft.world.entity.player.Player caster){
                    var look=pvp.lumenstaff.StaffRules.flatForward(caster.getLookAngle(),caster.getYRot());
                    Vec3 hub=caster.getEyePosition(event.getPartialTick()).subtract(look.scale(1.65)).add(0,.4,0);
                    Vec3 side=axis(look);
                    if(!closeOrbit && p.distanceToSqr(hub)<3.2 && wheels.add(e.owner)){
                        double a=t*.024;
                        d.sprite(hub,side.scale(Math.cos(a)*1.92).add(UP.scale(Math.sin(a)*1.31)),
                            side.scale(-Math.sin(a)*1.92).add(UP.scale(Math.cos(a)*1.31)),CREAM,.82f*fade);
                    }
                    if(!closeOrbit)d.billboard(p,.42,CREAM,fade,t*.08);
                }else if(type==SOLAR && e.kind==3){
                    d.billboard(p,radius(e,2.5)*(.38+age*.11),CREAM,fade,t*.03);
                }else if(type==ORB && e.kind==1){
                    Vec3 tip=Rig.muzzle(e.owner);
                    if(tip!=null)d.billboard(tip,.23,PEARL,fade,t*.17);
                    Vec3 end=e.points.get(1);
                    if(detail(end) && end.distanceToSqr(p)<4000){
                        d.billboard(end,.42,PEARL,fade,t*.3);
                        // Only confirmed server damage emits the impact crown.
                    }
                }else if(type==SOLAR && e.kind==1){
                    Vec3 tip=Rig.muzzle(e.owner);
                    if(tip!=null)d.billboard(tip,.38,CYAN,fade,t*.12);
                }else if(type==ORB && e.kind==6 && detail(p) && p.distanceToSqr(eye)<1024){
                    for(int i=0;i<e.points.size();i+=p.distanceToSqr(eye)<256?1:2){
                        Vec3 node=e.position(i,t);
                        d.billboard(node.add(0,.6,0),.12,CREAM,fade,t*.19+i);
                        sparks(d,node,t+i,.64,2,fade);
                    }
                }else if(type==ORB && (e.kind==4||e.kind==5) && detail(p)){
                    double r=radius(e,7);
                    for(int i=0;i<48;i++){
                        double u=(t*.082+i*.618)%1,a=i*2.39996+t*.041;
                        double b=e.kind==4?r*(1-u):r*age/10;
                        d.billboard(p.add(Math.cos(a)*b,.1+u*u*(e.kind==4?.7:3.4),Math.sin(a)*b),
                            .08+.13*(1-u),i%3==0?CREAM:VIOLET,fade,t*.17);
                    }
                }else if (type == BEAM) {
                    switch (e.kind) {
                        case 1 -> {
                            Vec3 end=e.points.get(1);
                            var mc=Minecraft.getInstance();
                            if(mc.player!=null && mc.player.getId()==e.owner && mc.options.getCameraType().isFirstPerson()
                                    && !mc.options.hideGui && Motion.active(mc.player)){
                                Vec3 seam=eye.lerp(end,Math.min(1,3.5/Math.max(.001,end.distanceTo(eye))));
                                join=event.getProjectionMatrix().mul(pose.pose(),new org.joml.Matrix4f())
                                    .transform(new org.joml.Vector4f((float)(seam.x-eye.x),(float)(seam.y-eye.y),(float)(seam.z-eye.z),1));
                                if(seam.distanceToSqr(end)>.001) laser(d,seam,end,t,fade,true);
                            }else{
                                Vec3 tip=Rig.muzzle(e.owner);
                                if(tip!=null)laser(d,tip,end,t,fade,false);
                                else if(level.getEntity(e.owner) instanceof net.minecraft.world.entity.player.Player actor)
                                    laser(d,actor.getEyePosition(event.getPartialTick()).add(actor.getLookAngle().scale(1.2)),end,t,fade,false);
                            }
                        }
                        case 4,5 -> {
                            double r=radius(e,7);
                            if(e.kind==5)lightning(d,p,r,t,fade);
                            if(detail(p)){
                                Vec3 last=null;
                                for(int i=0;i<=48;i++){
                                    double a=i*Math.PI/24;
                                    Vec3 q=p.add(Math.cos(a)*r,.085,Math.sin(a)*r);
                                    if(last!=null)d.cross(last,q,.058,.058,PEARL,fade);
                                    if(i%4==0){
                                        Vec3 b=q.add(0,e.kind==4?.6+age*.074:1.9,0);
                                        d.cross(q,b,.12,.01,VIOLET,fade);
                                        d.cross(q,p.add(0,.11,0),.043,.025,CYAN,.54f*fade);
                                    }
                                    last=q;
                                }
                            }
                        }
                        case 2 -> {
                            Vec3 prev=e.previous.get(0);
                            if(p.distanceToSqr(prev)>.06)d.cross(prev,p,.025,.18,GOLD,fade);
                        }
                        case 6 -> dragon(d, e, t, fade, false);
                        default -> {}
                    }
                } else if (type == ORB && e.kind == 2) {
                    d.billboard(p, .64 + .09 * Math.sin(t * .45), GOLD, .85f * fade, t * .08);
                    d.billboard(p, .29, CREAM, fade, -t * .13);
                    for (int i = 0; i < 5; i++) {
                        double a = t * .21 + i * Math.PI * .4;
                        Vec3 q = p.add(.71 * Math.cos(a), .26 * Math.sin(a * 2), .71 * Math.sin(a));
                        d.billboard(q, .11, i % 2 == 0 ? GOLD : PEARL, fade, a);
                    }
                } else if (type == ORB && e.kind == 3) {
                    double r = radius(e, 2.5);
                    double progress = clamp(age / Math.max(1, e.expires - e.created), 0, 1);
                    d.billboard(p, r * (.35 + progress), CREAM, (float)(1 - progress) * fade, t * .04);
                    for (int i = 0; i < 20; i++) {
                        double y = (i + .5) / 10 - 1, a = i * 2.399963;
                        double horizontal = Math.sqrt(1 - y*y);
                        Vec3 q = p.add(new Vec3(horizontal * Math.cos(a), y, horizontal * Math.sin(a))
                                .scale(r * (.18 + .82 * Math.sqrt(progress))));
                        d.billboard(q, .16 + .1 * (1 - progress), i % 3 == 0 ? CYAN : GOLD, fade, a);
                    }
                } else if (type == RUNE && (e.kind == 4 || e.kind == 5)) {
                    double r = radius(e, e.kind == 4 ? 3 : 2);
                    int color = e.kind == 4 ? CYAN : VIOLET;
                    d.floor(p.add(0,.035,0),r*1.16,t*.025,color,fade);
                    if(e.kind==5)d.floor(p.add(0,.16,0),r*(.16+age*.1),t*.07,PEARL,fade);
                    d.floor(p.add(0, .048, 0), r * .72, -t * .037, PEARL, fade * .56f);
                    // The seal hits by X/Z. Echo its footprint at the viewer's altitude
                    // so a floor between the viewer and the ground seal cannot hide the warning.
                    double echoY = event.getCamera().getEntity().getY() + .035;
                    if (echoY > p.y + 1.25 && echoY < p.y + SpellGeometry.SEAL_HEIGHT) {
                        Vec3 echo = new Vec3(p.x, echoY, p.z);
                        d.floor(echo, r, t * .025, color, fade * .64f);
                    }
                } else if (type == WING && e.kind == 6) {
                    dragon(d, e, t, fade, true);
                }
            }
            BATCH.endBatch(type);
        }
    }

    private static void sparks(Draw d,Vec3 point,double t,double size,int n,float fade){
        for(int i=0;i<n;i++){
            double u=(t*.11+i*.618)%1,a=i*2.4+t*.04;
            Vec3 q=point.add(Math.cos(a)*size*u,size*u*(1.4-u),Math.sin(a)*size*u);
            d.billboard(q,.024+.095*(1-u),i%2==0?GOLD:CYAN,(float)(1-u)*fade,a);
        }
    }

    private static boolean detail(Vec3 p){
        var mc=Minecraft.getInstance();
        return effects.size()<65 && mc.options.particles().get()!=net.minecraft.client.ParticleStatus.MINIMAL
            && mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(p)<48*48;
    }

    private static double radius(Effect e, double fallback) {
        return e.points.size() > 1 ? clamp(Math.abs(e.points.get(1).x), .25, 16) : fallback;
    }

    // Carry the seam in clip space between the world and hand projections.
    private static org.joml.Vector4f join;
    static void hand(org.joml.Vector3f tip,float t){
        if(join==null||join.w<.001)return;
        var v=new org.joml.Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix()).invert()
            .transform(new org.joml.Vector4f(join));
        if(!v.isFinite()||Math.abs(v.w)<1e-6)return;
        Vec3 start=new Vec3(tip.x,tip.y,tip.z),end=new Vec3(v.x/v.w,v.y/v.w,v.z/v.w);
        var pose=new PoseStack().last();
        var d=new Draw(pose,BATCH.getBuffer(BEAM),Vec3.ZERO);
        d.cross(start,end,.083,.33,BLUE,.40f);
        d.cross(start,end,.069,.205,CYAN,.88f);
        d.cross(start,end,.033,.09,PEARL,1);
        BATCH.endBatch(BEAM);
        d=new Draw(pose,BATCH.getBuffer(RUNE),Vec3.ZERO);
        d.billboard(start,.135,CREAM,.92f,t*.17);
        d.billboard(start,.19,CYAN,.56f,-t*.08);
        BATCH.endBatch(RUNE);
        d=new Draw(pose,BATCH.getBuffer(ORB),Vec3.ZERO);
        d.billboard(start,.092,PEARL,1,t*.13);
        BATCH.endBatch(ORB);
    }

    private static void laser(Draw d,Vec3 start,Vec3 end,double t,float f,boolean own){
        Vec3 delta=end.subtract(start);double len=delta.length();if(len<.01)return;
        Vec3 dir=delta.scale(1/len),side=axis(dir),up=side.cross(dir);
        double a=Math.min(len,own?4.0:1.8);
        Vec3 neck=start.add(dir.scale(a));double g=Math.min(1,len/(own?4.0:1.8));
        float plume=own?.30f:.68f;
        // Open lengthwise ribbons taper at the near plane; never draw a cap across the reticle.
        for(int i=0;i<3;i++){
            double r=(i==0?.98:i==1?.59:.24)*(1+.025*Math.sin(t*.35+i));
            float alpha=(i==0?.60f:i==1?.81f:.98f)*f;
            int col=i==0?BLUE:i==1?CYAN:PEARL;
            d.cross(start,neck,r*.10,r*g,col,alpha*plume);
            d.cross(neck,end,r*g,r,col,alpha*(own?.62f:1f));
        }
        // A solid faceted core reads from the side; crossed sheets alone vanish at grazing angles.
        // For the wielder the open centerline ribbons above stay translucent instead.
        if(!own){
            d.tube(start,neck,.065,.33*g,PEARL,.94f*f);
            d.tube(neck,end,.33*g,.30,PEARL,.96f*f);
            d.tube(start,neck,.062,.53*g,CYAN,.24f*f);
            d.tube(neck,end,.53*g,.51,CYAN,.25f*f);
        }
        if(!detail(start))return;
        int n=Math.max(1,Math.min(48,(int)Math.ceil(len*.82)));
        for(int strand=0;strand<2;strand++){
            Vec3 prev=start;
            for(int i=1;i<=n;i++){
                double z=len*i/n, ang=z*.74-t*.28+strand*Math.PI, rad=.79*Math.min(1,z/(own?6:3));
                Vec3 q=start.add(dir.scale(z)).add(side.scale(rad*Math.cos(ang))).add(up.scale(rad*Math.sin(ang)));
                d.cross(prev,q,.043,.024,strand==0?CREAM:CYAN,f*(own?.40f:.91f));prev=q;
            }
        }
        for(double z=4+(t*.25%7);z<len;z+=7){
            Vec3 h=start.add(dir.scale(z));double rr=.93;
            for(int i=0;i<6;i++){
                double ang=i*Math.PI/3+t*.045;
                Vec3 v=side.scale(Math.cos(ang)).add(up.scale(Math.sin(ang))),w=side.scale(Math.cos(ang+.27)).add(up.scale(Math.sin(ang+.27)));
                d.cross(h.add(v.scale(rr)),h.add(w.scale(rr)).add(dir.scale(.24)),.05,.017,GOLD,f*(own?.42f:.85f));
            }
        }
    }

    private static void lightning(Draw d, Vec3 center, double r, double t, float f) {
        double height = SpellGeometry.SEAL_HEIGHT;
        if(detail(center))for(int i=0;i<8;i++){
            double a=i*Math.PI*.25+Math.floor(t*.6)*.51;
            Vec3 last=center.add(0,7+i,0);
            for(int j=1;j<=6;j++){
                double u=j/6d,theta=a+.23*Math.sin(i+j*7+t);
                Vec3 q=center.add(Math.cos(theta)*r*u,(1-u)*(7+i),Math.sin(theta)*r*u);
                d.cross(last,q,.135,.078,i%2==0?VIOLET:PEARL,f);last=q;
            }
        }
        Vec3 summit = center.add(0, height, 0);
        d.cross(center, summit, .39, .34, VIOLET, f * .42f);
        d.cross(center, summit, .15, .11, PEARL, f);
        for (int strand = 0; strand < 4; strand++) {
            Vec3 a = center;
            for (int j = 1; j <= 24; j++) {
                double phi = j * 2.61 + Math.floor(t * 1.45) * .89 + strand * 1.571;
                double offset = Math.sin(j * Math.PI / 24) * (.64 + .11 * r);
                Vec3 b = center.add(Math.cos(phi)*offset, height*j/24, Math.sin(phi)*offset);
                d.cross(a,b,.09,.05,strand == 0 ? PEARL : VIOLET, f * .91f);
                a = b;
            }
        }
    }

    private static void dragon(Draw d, Effect e, double time, float f, boolean wings) {
        Vec3 head = e.position(0,time), neck = e.position(1,time);
        Vec3 forward = head.subtract(neck).normalize();
        if (forward.lengthSqr() < .01) forward = new Vec3(0,0,1);
        Vec3 right = axis(forward);
        Vec3 up = right.cross(forward).normalize();
        // Bank the shoulder frame into a turn. The authoritative spine stays unchanged.
        if(e.points.size()>2){
            Vec3 rear=neck.subtract(e.position(2,time)).normalize();
            double bank=clamp(rear.dot(right)*1.25,-.55,.55);
            right=right.scale(Math.cos(bank)).add(up.scale(Math.sin(bank)));
            up=right.cross(forward).normalize();
        }
        Vec3 chest = e.position(Math.min(2,e.points.size()-1),time);
        {
            double flap = .48 + .6 * Math.sin(time * .39);
            double distal=.48+.76*Math.sin(time*.39-.72);
            for (int sign : new int[]{-1,1}) {
                Vec3 side = right.scale(sign);
                Vec3 root = chest.add(up.scale(.17));
                Vec3 elbow = root.add(side.scale(1.6)).add(up.scale(.67 + flap)).add(forward.scale(.44));
                Vec3 tip = root.add(side.scale(3.9)).add(up.scale(.34 + distal*2.4)).subtract(forward.scale(.38));
                // Solid leading edge joins the chest even when the membrane is edge-on.
                if (!wings) {
                    d.tube(chest, elbow, .125, .085, GOLD, f);
                    d.tube(elbow, tip, .085, .018, PEARL, f);
                    for(int n=1;n<=4;n++){
                        Vec3 base=elbow.lerp(tip,n*.19);
                        Vec3 plume=base.subtract(forward.scale(2.45-n*.35)).subtract(up.scale(.52));
                        d.cross(base,plume,.14,.013,n%2==0?GOLD:CYAN,f);
                    }
                    continue;
                }
                // The painted shoulder is at (0.03, 0.67), the tip at (0.88, 0.07).
                Vec3 chord = forward.scale(2.95).add(up.scale(.72));
                Vec3 leading = chest.add(chord.scale(.67)).subtract(side.scale(.13));
                Vec3 end = tip.add(chord.scale(.07)).add(side.scale(.48));
                Vec3 bend=elbow.add(chord.scale(.32));
                d.quad(leading,bend,bend.subtract(chord),leading.subtract(chord),
                       0,0,.42f,0,.42f,1,0,1,PEARL,.96f*f);
                d.quad(bend,end,end.subtract(chord),bend.subtract(chord),
                       .42f,0,1,0,1,1,.42f,1,PEARL,.96f*f);
            }
            if (wings) return;
        }
        for (int i = 0; i < e.points.size()-1; i++) {
            if(e.position(i,time).distanceToSqr(d.eye)<1.8)continue;
            Vec3 a = e.position(i,time), b = e.position(i+1,time);
            double r = .51 * Math.pow(1 - (double)i/(e.points.size()-1), .67) + .035;
            for(int sign:new int[]{-1,1}){
                Vec3 edge=right.scale(sign*r);
                d.cross(a.add(edge),b.add(edge.scale(.84)),.054,.032,GOLD,f);
                if(i%2==0)d.cross(a.add(edge),b.add(edge.scale(1.45)).add(up.scale(.32)),.17,.012,PEARL,f);
                if(i==e.points.size()-2)d.cross(a,b.add(right.scale(sign*.66)).add(up.scale(.14)),.22,.01,GOLD,f);
            }
            d.tube(a,b,r, i == e.points.size()-2 ? .015 : r*.87,CYAN,f*.95f);
            d.cross(a.add(up.scale(r*.73)), b.add(up.scale(r*.67)), .08,.045,PEARL,f);
            if (i > 0) d.cross(a.add(up.scale(r*.62)), a.add(up.scale(r+.23)).subtract(forward.scale(.25)),
                               r*.27,.014,BLUE,f);
        }
        Vec3 snout = head.add(forward.scale(.7)).subtract(up.scale(.12));
        Vec3 chin=snout.subtract(up.scale(.25+.09*Math.sin(time*.44)));
        d.tube(head.subtract(up.scale(.24)),chin,.25,.113,BLUE,f);
        d.tube(neck.lerp(head,.68), head.add(forward.scale(.34)), .51,.36, CYAN, f);
        d.tube(head, snout, .37,.22, PEARL, f);
        d.cross(head.subtract(up.scale(.27)), snout.subtract(up.scale(.23+.085*Math.sin(time*.44))), .15,.07,BLUE,f);
        for (int sign : new int[]{-1,1}) {
            Vec3 side = right.scale(sign);
            Vec3 base = head.add(side.scale(.3)).add(up.scale(.26));
            Vec3 mid = base.add(side.scale(.19)).add(up.scale(.37)).subtract(forward.scale(.32));
            Vec3 tip = mid.add(up.scale(.31)).subtract(forward.scale(.46));
            d.tube(base, mid,.119,.071,GOLD,f);
            d.tube(mid, tip,.071,.008,CREAM,f);
            Vec3 brow=base.add(forward.scale(.26)).add(side.scale(.08));
            d.tube(brow,mid.add(side.scale(.29)),.102,.009,CREAM,f);
            d.cross(brow,snout.add(side.scale(.46)).subtract(up.scale(.13)),.098,.019,GOLD,f);
            Vec3 eye = head.add(side.scale(.365)).add(up.scale(.12)).add(forward.scale(.22));
            d.cross(eye, eye.add(forward.scale(.26)).subtract(up.scale(.055)),.093,.041,GOLD,f);
        }
    }

    private static Vec3 axis(Vec3 v) {
        Vec3 a = v.cross(UP);
        return a.lengthSqr() < .001 ? EAST : a.normalize();
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max,value));
    }

    private record Draw(PoseStack.Pose pose, VertexConsumer out, Vec3 eye) {
        void vertex(Vec3 a,float u,float v,int c,float opacity) {
            Vec3 p = a.subtract(eye);
            out.vertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z)
                .color(c >> 16 & 255,c >> 8 & 255,c & 255, Math.round(opacity*255))
                .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(),0,1,0).endVertex();
        }

        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,float u0,float v0,float u1,float v1,
                  float u2,float v2,float u3,float v3,int color,float f) {
            vertex(a,u0,v0,color,f); vertex(b,u1,v1,color,f);
            vertex(c,u2,v2,color,f); vertex(d,u3,v3,color,f);
        }

        void sprite(Vec3 p,Vec3 r,Vec3 u,int color,float f) {
            quad(p.subtract(r).subtract(u),p.add(r).subtract(u),p.add(r).add(u),p.subtract(r).add(u),
                 0,1,1,1,1,0,0,0,color,f);
        }

        void billboard(Vec3 p,double size,int color,float f,double angle) {
            Vec3 direction = eye.subtract(p).normalize();
            if (direction.lengthSqr() < .01) direction = new Vec3(0,0,1);
            Vec3 x = axis(direction), y = x.cross(direction).normalize();
            double c = Math.cos(angle)*size, s = Math.sin(angle)*size;
            sprite(p,x.scale(c).add(y.scale(s)),y.scale(c).subtract(x.scale(s)),color,f);
        }

        void floor(Vec3 p,double r,double angle,int color,float f) {
            double c = Math.cos(angle)*r,s = Math.sin(angle)*r;
            sprite(p,new Vec3(c,0,s),new Vec3(-s,0,c),color,f);
        }

        void strip(Vec3 a,Vec3 b,Vec3 oa,Vec3 ob,float u,int c,float f) {
            quad(a.subtract(oa),b.subtract(ob),b.add(ob),a.add(oa),0,0,u,0,u,1,0,1,c,f);
        }

        void cross(Vec3 a,Vec3 b,double ra,double rb,int c,float f) {
            Vec3 direction = b.subtract(a).normalize();
            if (direction.lengthSqr() < .01) return;
            Vec3 side = axis(direction), other = side.cross(direction);
            float u = (float)Math.max(.2,a.distanceTo(b)*.56);
            strip(a,b,side.scale(ra),side.scale(rb),u,c,f);
            strip(a,b,other.scale(ra),other.scale(rb),u,c,f);
        }

        void tube(Vec3 a,Vec3 b,double r0,double r1,int color,float f) {
            Vec3 forward = b.subtract(a).normalize();
            if (forward.lengthSqr() < .01) return;
            Vec3 x = axis(forward), y = x.cross(forward);
            float u = (float)Math.max(.25,a.distanceTo(b)*.56);
            for (int i = 0; i < 8; i++) {
                double phi = i*Math.PI/4, psi = phi+Math.PI/4;
                Vec3 k = x.scale(Math.cos(phi)).add(y.scale(Math.sin(phi)));
                Vec3 l = x.scale(Math.cos(psi)).add(y.scale(Math.sin(psi)));
                quad(a.add(k.scale(r0)), b.add(k.scale(r1)), b.add(l.scale(r1)), a.add(l.scale(r0)),
                     0,.35f,u,.35f,u,.65f,0,.65f,color,f);
            }
        }
    }
}
