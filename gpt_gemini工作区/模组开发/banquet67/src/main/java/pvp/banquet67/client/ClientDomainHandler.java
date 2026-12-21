package pvp.banquet67.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pvp.banquet67.Banquet67Mod;
import pvp.banquet67.TheatreOptions;
import pvp.banquet67.network.ServiceStatus;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.systems.RenderSystem;
import pvp.banquet67.domain.BanquetRules;
import pvp.banquet67.network.DomainCuePacket;
import pvp.banquet67.network.DomainSyncPacket;
import pvp.banquet67.network.PlayerStatePacket;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 纯客户端视觉与音效处理器（零游戏逻辑，独立世界批次和 HUD）：
 *  - 世界空间旋转粉紫能量边界环 + 宴席核心光柱与血量光环
 *  - HUD 边缘暗角（越靠近边界越强）+ 折磨脉冲偏紫滤镜 + 必杀全屏「MJ！MJ！」文字
 *  - 折磨状态轻量相机抖动（±1.5°）+ 67 喇叭循环音效
 */
@Mod.EventBusSubscriber(modid = Banquet67Mod.MODID, value = Dist.CLIENT)
public final class ClientDomainHandler {

    private record ClientDomain(double x, double y, double z, float radius, long start, float coreHpRatio,
                                PlayerStatePacket state, ServiceStatus status) {
        BanquetRules.Phase phase(long now) {
            return BanquetRules.phaseAt(now - start);
        }
    }

    private static final DustParticleOptions PINK_DUST = new DustParticleOptions(new Vector3f(0.95F, 0.32F, 0.85F), 1.3F);
    private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(new Vector3f(1.0F, 0.82F, 0.25F), 1.4F);

    private static final Map<UUID, ClientDomain> ACTIVE = new HashMap<>();
    private static boolean inField = false;
    private static boolean torment = false;
    private static float edgeProximity = 0.0F;
    private static ClientDomain focus;
    private static final ResourceLocation TRIM = art("edge"), PANEL = art("plate"), VEINS = art("veins"), BURST = art("burst");
    private static ResourceLocation art(String key) {
        return new ResourceLocation("banquet67","textures/gui/"+key+".png");
    }
    private static HornSoundInstance hornSound = null;

    private ClientDomainHandler() {}

    public static boolean isTormentActive() {
        return inField && torment;
    }

    public static void onDomainSync(DomainSyncPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (pkt.op() == DomainSyncPacket.OP_CLEAR_ALL) {
            clearAll();
            return;
        }
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        if (pkt.op() == DomainSyncPacket.OP_REMOVE) {
            ACTIVE.remove(pkt.domainId());
        } else {
            ACTIVE.put(pkt.domainId(), new ClientDomain(pkt.x(), pkt.y(), pkt.z(), pkt.radius(),
                    now - pkt.age(), pkt.coreHpRatio(), pkt.state(), pkt.status()));
        }
        refresh(now);
    }

    private static void refresh(long now) {
        PlayerStatePacket combined = PlayerStatePacket.OUTSIDE;
        focus = null;
        for (ClientDomain d : ACTIVE.values()) {
            combined = combined.merge(d.state);
            if (d.status.role() != 0 && (focus == null || score(d,now) > score(focus,now)
                    || score(d,now)==score(focus,now) && d.start < focus.start)) focus = d;
        }
        inField = combined.inField();
        torment = combined.torment();
        edgeProximity = Mth.clamp(combined.edgeProximity(), 0, 1);
        if (!isTormentActive()) stopHorn();
    }

    private static int score(ClientDomain d,long now) {
        if (d.state.inField()) return d.phase(now)==BanquetRules.Phase.FINISHER ? 6 : d.state.torment()?5:4;
        return d.status.role()==2 ? 3 : 1;
    }

    public static void onCue(DomainCuePacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.player == null || mc.player.distanceToSqr(pkt.x(),pkt.y(),pkt.z()) > 64*64) return;
        int budget = 1 + TheatreOptions.DETAIL.get();
        switch (pkt.kind()) {
            case DomainCuePacket.KIND_FINISHER -> {
                if (!ACTIVE.containsKey(pkt.domainId())) return;
                for (int i = 0; i < budget*5; i++) {
                    double a = mc.level.random.nextDouble() * Math.PI * 2.0D;
                    double r = mc.level.random.nextDouble() * 14.0D;
                    double y = pkt.y() + mc.level.random.nextDouble() * 6.0D;
                    mc.level.addParticle(ParticleTypes.FIREWORK, pkt.x() + Math.cos(a) * r, y, pkt.z() + Math.sin(a) * r, 0, 0.1, 0);
                    mc.level.addParticle(PINK_DUST, pkt.x() + Math.cos(a) * r, y, pkt.z() + Math.sin(a) * r, 0, 0.05, 0);
                }
            }
            case DomainCuePacket.KIND_FROST -> {
                var ice = new DustParticleOptions(new Vector3f(.25F, .92F, 1F), 1.7F);
                var frost = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState());
                for (int i = 0; i < budget*14; i++) {
                    double a = i * Math.PI / 9;
                    double x = Math.cos(a), z = Math.sin(a);
                    if (i % 3 == 0) mc.level.addParticle(frost, pkt.x()+x*.42, pkt.y()+1.45, pkt.z()+z*.42, x*.3, .25, z*.3);
                    mc.level.addParticle(ice, pkt.x() + x, pkt.y() + .5 + i / 28., pkt.z() + z, 0, .06, 0);
                    mc.level.addParticle(ParticleTypes.SNOWFLAKE, pkt.x(), pkt.y() + 1.35, pkt.z(), x*.34, .14, z*.34);
                }
            }
            case DomainCuePacket.KIND_BREAK -> {
                var gold = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState());
                for (int i = 0; i < budget*10; i++) {
                    double vx = (mc.level.random.nextDouble() - 0.5D) * 0.6D;
                    double vy = mc.level.random.nextDouble() * 0.5D;
                    double vz = (mc.level.random.nextDouble() - 0.5D) * 0.6D;
                    if (i % 2 == 0) mc.level.addParticle(gold, pkt.x(), pkt.y()+1.4, pkt.z(), vx, vy, vz);
                    mc.level.addParticle(GOLD_DUST, pkt.x(), pkt.y() + 1.0D, pkt.z(), vx, vy, vz);
                }
            }
            default -> { }
        }
    }

    private static void clearAll() {
        ACTIVE.clear();
        inField = false;
        torment = false;
        edgeProximity = 0.0F;
        focus = null;
        stopHorn();
    }

    private static void stopHorn() {
        if (hornSound != null) {
            Minecraft.getInstance().getSoundManager().stop(hornSound);
            hornSound = null;
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clearAll();
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;

        long now = mc.level.getGameTime();
        ACTIVE.values().removeIf(d -> d.phase(now) == BanquetRules.Phase.CLOSED);
        refresh(now);

        // 折磨状态管理 67 喇叭循环音效
        if (isTormentActive()) {
            if (hornSound == null || hornSound.isStopped()) {
                hornSound = new HornSoundInstance();
                mc.getSoundManager().play(hornSound);
            }
        } else {
            stopHorn();
        }

        // 稀疏边界粉紫粒子与核心金紫粒子（性能友好）
        if (!ACTIVE.isEmpty() && now % (4-TheatreOptions.DETAIL.get()) == 0 && mc.player != null) {
            int remaining = 4;
            for (ClientDomain d : ACTIVE.values()) {
                if (mc.player.distanceToSqr(d.x,d.y,d.z)>48*48) continue;
                if (--remaining < 0) break;
                if (now-d.start>=588) {
                    for(int i=0;i<12;i++) {
                        double a=i*2.4+now;
                        mc.level.addParticle(i%2==0?GOLD_DUST:ParticleTypes.FIREWORK,
                                d.x+Math.cos(a)*d.radius*.66,d.y+6,d.z+Math.sin(a)*d.radius*.66,0,-.35,0);
                    }
                }
                double baseAngle = ((now - d.start) * 0.08D) % (Math.PI * 2.0D);
                for (int i = 0; i < 6; i++) {
                    double a = baseAngle + i * (Math.PI * 2.0D / 6.0D);
                    double px = d.x + Math.cos(a) * d.radius;
                    double pz = d.z + Math.sin(a) * d.radius;
                    double py = d.y + 0.5D + Math.sin(now * 0.15D + i) * 1.5D;
                    mc.level.addParticle(PINK_DUST, px, py, pz, 0, 0.04, 0);
                }
                double ca = (now * 0.25D) % (Math.PI * 2.0D);
                mc.level.addParticle(GOLD_DUST,
                        d.x + Math.cos(ca) * 0.9D, d.y + 1.1D, d.z + Math.sin(ca) * 0.9D, 0, 0.06, 0);
            }
        }
    }

    /** 折磨状态相机轻量抖动（±1.5°） */
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!isTormentActive()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        double t = mc.level.getGameTime() + event.getPartialTick();
        float shakeYaw = (float) (Math.sin(t * 1.9D) * 1.1D + Math.cos(t * 3.1D) * 0.4D);
        float shakePitch = (float) (Math.cos(t * 2.3D) * 0.9D);
        float shakeRoll = (float) (Math.sin(t * 2.7D) * 1.2D);
        float factor=TheatreOptions.SHAKE.get().floatValue();
        event.setYaw(event.getYaw() + shakeYaw*factor);
        event.setPitch(event.getPitch() + shakePitch*factor);
        event.setRoll(event.getRoll() + shakeRoll*factor);
    }

    private static void image(GuiGraphics g,ResourceLocation art,int x,int y,int w,int h,float opacity) {
        RenderSystem.enableBlend();
        g.setColor(1,1,1,opacity);
        g.blit(art,x,y,w,h,0,0,256,256,256,256);
        g.setColor(1,1,1,1);
        RenderSystem.disableBlend();
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiOverlayEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        ClientDomain d=focus;
        if (d==null || mc.level==null || mc.player==null || mc.options.hideGui
                || !event.getOverlay().id().getPath().equals("vignette")) return;
        GuiGraphics g=event.getGuiGraphics();
        int w=g.guiWidth(),h=g.guiHeight(),mid=w/2;
        int t=(int)(mc.level.getGameTime()-d.start);
        ServiceStatus info=d.status;
        boolean finale=t>=560;
        if(inField) {
            image(g,TRIM,0,0,w,h,.36F+.58F*edgeProximity);
            if(torment) image(g,VEINS,0,0,w,h,.64F+.22F*Mth.sin(t*.2F));
            if (finale && t < 614 && TheatreOptions.FLASH.get()) {
                int size = Math.min(w/5,h/3);
                for (int i=0; i<9; i++) {
                    int age = t-560-i*3;
                    if (age<0 || age>=30) continue;
                    int side = (int)(size * (i==0 ? 1.32F : .85F)
                            * Mth.clamp((age+1)/4F,.25F,1F));
                    int cx = i==0 ? mid : (int)(w*(.12F+.76F*((i*5)%9)/8F));
                    int cy = i==0 ? h/2 : (int)(h*(.15F+.7F*((i*7)%9)/8F));
                    image(g,BURST,cx-side/2,cy-side/2,side,side,
                            Mth.clamp((30-age)/10F,0,1));
                }
            }
        }
        int left=Math.max(0,(finale?620:560)-t);
        String time=left/20+"."+left%20/2+"s";
        int halfWidth=info.role()==2?131:107;
        image(g,PANEL,mid-halfWidth,4,halfWidth*2,info.role()==2?56:43,.94F);
        String headline=finale?"奇趣双愿望":t>=500?"最后点单  "+((left+19)/20):"67  ·  双主共宴";
        g.drawCenteredString(mc.font,headline+"   "+time,mid,10,t>=500?0xffff8993:0xffffdc92);
        int hp=(int)Math.ceil(d.coreHpRatio*80);
        g.fill(mid-85,22,mid+85,25,0xff592236);
        g.fill(mid-85,22,mid-85+(int)(170*d.coreHpRatio),25,hp<=20?0xffff3766:0xffedb651);
        String role=switch(info.role()) {
            case 2 -> "主厨×"+info.hosts()+"  入席 "+info.guests()+"  用餐 "+info.served();
            case 3 -> "友方宴席";
            default -> finale ? (info.fed()?"审判 · 已减伤":"宴席审判") : info.fed()?"✓ 会员认证 · 减伤70%":torment?"折磨中 · 请用餐":"尚未用餐";
        };
        g.drawCenteredString(mc.font,"核心 "+hp+"/80   "+role,mid,29,0xffffefd6);
        if(info.role()==2)
            g.drawCenteredString(mc.font,"分身 "+info.clones()+"   北极贝 "+switch(info.shell()){
                case 0 -> "待上桌"; case 1 -> "在场"; default -> "已离地";
            },mid,41,0xff92f6ff);
        if(info.role()==1 && !finale && (info.shell()==1 || info.shell()==2)) {
            double dx=info.shell()==1?info.dx():d.x-mc.player.getX();
            double dz=info.shell()==1?info.dz():d.z-mc.player.getZ();
            double bearing=Math.toDegrees(Math.atan2(-dx,dz))-mc.player.getYRot();
            String arrow="↑↗→↘↓↙←↖".substring(Math.floorMod((int)Math.round(bearing/45),8),
                    Math.floorMod((int)Math.round(bearing/45),8)+1);
            String label=info.shell()==1?"北极贝":"已拾取 · 向核心投掷";
            g.drawCenteredString(mc.font,arrow+"  "+label+"  "+Math.round(Math.hypot(dx,dz))+"m",mid,49,0xff6ffaff);
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ACTIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vec3 cam = event.getCamera().getPosition();
        double gameTime = mc.level.getGameTime() + event.getPartialTick();
        PoseStack poseStack = event.getPoseStack();
        var bufferSource = mc.renderBuffers().bufferSource();


        poseStack.pushPose();
        Matrix4f mat = poseStack.last().pose();

        int detail=TheatreOptions.DETAIL.get(),nearBudget=2;
        BanquetHall hall=new BanquetHall(mat,bufferSource.getBuffer(BanquetHall.TYPE));
        for (ClientDomain d : ACTIVE.values()) {
            double distance=cam.distanceToSqr(d.x,d.y,d.z);
            if(distance>96*96)continue;
            int quality=distance>48*48?0:distance>32*32?Math.min(detail,1):detail;
            if(quality>0 && d!=focus && --nearBudget<1)quality=0;
            hall.draw((float)(d.x-cam.x),(float)(d.y-cam.y),(float)(d.z-cam.z),
                    d.radius,(float)(gameTime-d.start),quality);
        }
        bufferSource.endBatch(BanquetHall.TYPE);
        VertexConsumer vc=bufferSource.getBuffer(RenderType.lightning());
        for (ClientDomain d : ACTIVE.values()) {
            double time = gameTime - d.start;
            double cx = d.x - cam.x;
            double cy = d.y - cam.y;
            double cz = d.z - cam.z;
            if (cx * cx + cz * cz > 128.0D * 128.0D) continue;

            // 双层旋转领域边界光环（地面 + 中空）
            drawRing(vc, mat, (float) cx, (float) (cy + 0.15D), (float) cz, d.radius, 0.55F, 64,
                    0.92F, 0.25F, 0.88F, 0.42F, (float) (time * 0.02D));
            drawRing(vc, mat, (float) cx, (float) (cy + 3.2D), (float) cz, d.radius, 0.35F, 64,
                    0.65F, 0.20F, 0.95F, 0.28F, (float) (-time * 0.03D));

            // 宴席核心竖直光柱与血量进度环（让玩家一眼看清核心位置）
            float hp = d.coreHpRatio;
            for (int band = 0; band < 3; band++) {
                float r = .83F + band * .17F;
                float spin = (float) (time * (.024 + band * .009) * (band == 1 ? -1 : 1));
                for (int mark = 0; mark < 24; mark++) {
                    float a = spin + mark * Mth.TWO_PI / 24;
                    float b = a + (mark % 3 == 0 ? .18F : .09F);
                    float base = (float)cy + .68F + band * .18F;
                    float top = base + (mark % 3 == 0 ? .16F : .075F);
                    float x0 = (float)cx + r*Mth.cos(a), z0 = (float)cz + r*Mth.sin(a);
                    float x1 = (float)cx + r*Mth.cos(b), z1 = (float)cz + r*Mth.sin(b);
                    quad(vc, mat, x0,base,z0, x1,base,z1, x1,top,z1, x0,top,z0,
                            1F, .13F + .72F*hp, .24F, mark < hp*24 ? .76F : .09F);
                }
            }
            drawPillar(vc, mat, (float) cx, (float) (cy + 2.35D), (float) cz, .105F, 3.2F,
                    1F, .35F, .8F, .32F);
        }

        poseStack.popPose();
        bufferSource.endBatch(RenderType.lightning());
    }

    private static void drawRing(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                 float radius, float height, int segs,
                                 float r, float g, float b, float a, float rot) {
        for (int i = 0; i < segs; i++) {
            float a0 = rot + (float) (i * Math.PI * 2.0D / segs);
            float a1 = rot + (float) ((i + 1) * Math.PI * 2.0D / segs);
            float x0 = cx + Mth.cos(a0) * radius;
            float z0 = cz + Mth.sin(a0) * radius;
            float x1 = cx + Mth.cos(a1) * radius;
            float z1 = cz + Mth.sin(a1) * radius;
            quad(vc, mat, x0, cy, z0, x1, cy, z1, x1, cy + height, z1, x0, cy + height, z0, r, g, b, a);
        }
    }

    private static void drawPillar(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                   float r0, float height, float r, float g, float b, float a) {
        int sides = 8;
        for (int i = 0; i < sides; i++) {
            float a0 = (float) (i * Math.PI * 2.0D / sides);
            float a1 = (float) ((i + 1) * Math.PI * 2.0D / sides);
            float x0 = cx + Mth.cos(a0) * r0;
            float z0 = cz + Mth.sin(a0) * r0;
            float x1 = cx + Mth.cos(a1) * r0;
            float z1 = cz + Mth.sin(a1) * r0;
            quad(vc, mat, x0, cy, z0, x1, cy, z1, x1, cy + height, z1, x0, cy + height, z0, r, g, b, a);
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f mat,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float r, float g, float b, float a) {
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, a).endVertex();
        // 双面可见
        vc.vertex(mat, x3, y3, z3).color(r, g, b, a).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).endVertex();
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).endVertex();
    }
}
