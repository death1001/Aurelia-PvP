package pvp.whitenight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pvp.whitenight.WhiteNightMod;
import pvp.whitenight.config.WhiteNightConfig;
import pvp.whitenight.entity.VesperAnimationState;
import pvp.whitenight.entity.VesperAnimationState.SwordSkill;
import pvp.whitenight.entity.VesperAnimationState.SwordSlot;
import pvp.whitenight.entity.VesperBladeTrajectory;
import pvp.whitenight.entity.VesperBladeTrajectory.Anchors;
import pvp.whitenight.entity.VesperBladeTrajectory.Pose;
import pvp.whitenight.entity.VesperBladeTrajectory.Vec3d;
import pvp.whitenight.entity.VesperCantorEntity;
import pvp.whitenight.network.WhiteNightNetwork.SwordCastSyncS2C;
import pvp.whitenight.network.WhiteNightNetwork.VisualCueS2C;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 白夜·圣骸骑士客户端渲染管线：
 * 1. 注册主实体渲染器；
 * 2. 维护 6 柄独立悬剑代理的客户端只读状态（基于服务端快照零实体开销插值，单帧原子交接）；
 * 3. 绘制六套独立 GeckoLib 飞剑几何（vesper_blade_l1..r3.geo.json）及对应一/二阶段主贴图 + 自发光蒙版；
 * 4. 绘制预警线、剑牢六边形光墙、六剑归一巨十字法阵与冲击光柱、圣裁银白剑气波与反刃刀光。
 */
public final class WhiteNightClientVfx {
    private static final ResourceLocation[] BLADE_GEO_IDS = new ResourceLocation[6];
    private static final ResourceLocation WHITE_TEX =
        new ResourceLocation("minecraft", "textures/misc/white.png");

    static {
        for (SwordSlot slot : SwordSlot.values()) {
            BLADE_GEO_IDS[slot.index] = new ResourceLocation(
                WhiteNightMod.MOD_ID, "geo/vesper_blade_" + slot.id + ".geo.json"
            );
        }
    }

    private static final class ClientSwordCast {
        final int entityId;
        final UUID castId;
        int sequenceId;
        final SwordSkill skill;
        final long localStartTick;
        int activeSlotsMask;
        Anchors anchors;
        final Pose[] releaseSockets = new Pose[6];

        ClientSwordCast(int entityId, UUID castId, int sequenceId, SwordSkill skill,
                        long localStartTick, int activeSlotsMask, Anchors anchors) {
            this.entityId = entityId;
            this.castId = castId;
            this.sequenceId = sequenceId;
            this.skill = skill;
            this.localStartTick = localStartTick;
            this.activeSlotsMask = activeSlotsMask;
            this.anchors = anchors;
        }
    }

    private record VisualCueInstance(
        int kind, Vec3 pos, Vec3 dir, float radius, boolean phase2, long bornTick, int duration
    ) {}

    private static final Map<Integer, ClientSwordCast> ACTIVE_CASTS = new HashMap<>();
    private static final Map<Integer, Pose[]> LIVE_SOCKETS = new HashMap<>();
    private static final List<VisualCueInstance> VISUAL_CUES = new ArrayList<>();
    private static ClientLevel currentLevel;

    private WhiteNightClientVfx() {}

    private static void syncWorld(ClientLevel level) {
        if (level != currentLevel) {
            ACTIVE_CASTS.clear();
            LIVE_SOCKETS.clear();
            VISUAL_CUES.clear();
            currentLevel = level;
        }
    }

    public static void recordLiveSocket(int entityId, SwordSlot slot, Pose pose) {
        Pose[] arr = LIVE_SOCKETS.computeIfAbsent(entityId, k -> new Pose[6]);
        arr[slot.index] = pose;
    }

    /**
     * 主实体渲染器与独立代理渲染器共享的同一帧原子离体掩码，杜绝双显与闪烁。
     */
    public static int resolveAtomicDetachedMask(VesperCantorEntity entity, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || entity.isDeadOrDying()) return 0;

        ClientSwordCast cast = ACTIVE_CASTS.get(entity.getId());
        if (cast != null) {
            float elapsed = (level.getGameTime() - cast.localStartTick) + partialTick;
            if (elapsed >= 0.0F && elapsed < cast.skill.durationTicks) {
                return VesperAnimationState.computeDetachedMask(cast.skill, cast.activeSlotsMask, elapsed);
            }
        }
        return entity.getDetachedSwordMask();
    }

    public static void handleSwordCastSync(SwordCastSyncS2C msg) {
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (currentLevel == null) return;

        ClientSwordCast existing = ACTIVE_CASTS.get(msg.entityId());
        if (existing != null && msg.sequenceId() < existing.sequenceId) {
            return; // 丢弃乱序旧包
        }
        if (msg.cancelled() || msg.skillId() == SwordSkill.NONE.id) {
            ACTIVE_CASTS.remove(msg.entityId());
            return;
        }

        SwordSkill skill = SwordSkill.byId(msg.skillId());
        Anchors anchors = new Anchors(
            new Vec3d(msg.originX(), msg.originY(), msg.originZ()),
            msg.headingRad(),
            msg.floorVertices(),
            msg.huntStrikes(),
            msg.huntRefreshes(),
            msg.huntHasRefresh()
        );
        long localStart = currentLevel.getGameTime() - Math.max(0, msg.elapsedAtSend());

        if (existing != null && existing.castId.equals(msg.castId())) {
            // 同一次施法的修正快照（如巡猎单次 reacquire），保留已冻结的离体起点
            existing.sequenceId = msg.sequenceId();
            existing.activeSlotsMask = msg.activeSlotsMask();
            existing.anchors = anchors;
        } else {
            ACTIVE_CASTS.put(msg.entityId(), new ClientSwordCast(
                msg.entityId(), msg.castId(), msg.sequenceId(), skill, localStart, msg.activeSlotsMask(), anchors
            ));
        }
    }

    public static void handleVisualCue(VisualCueS2C msg) {
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (currentLevel == null) return;

        Vec3 pos = new Vec3(msg.x(), msg.y(), msg.z());
        Vec3 dir = new Vec3(msg.dx(), msg.dy(), msg.dz());
        if (dir.lengthSqr() < 1.0e-4) dir = new Vec3(0.0, 0.0, 1.0);
        else dir = dir.normalize();

        int dur = switch (msg.kind()) {
            case VisualCueS2C.KIND_SILVER_WAVE -> 11;
            case VisualCueS2C.KIND_GUARD_CLANG -> 9;
            case VisualCueS2C.KIND_CONVERGENCE_IMPACT -> 18;
            case VisualCueS2C.KIND_PHASE2_BURST -> 22;
            default -> 7;
        };
        if (VISUAL_CUES.size() >= 48) VISUAL_CUES.remove(0);
        VISUAL_CUES.add(new VisualCueInstance(
            msg.kind(), pos, dir, msg.radius(), msg.phase2(), currentLevel.getGameTime(), dur
        ));

        spawnCueParticles(currentLevel, msg.kind(), pos, dir, msg.radius(), msg.phase2());
    }

    private static void spawnCueParticles(ClientLevel level, int kind, Vec3 pos, Vec3 dir, float radius, boolean phase2) {
        Vector3f primary = phase2 ? new Vector3f(0.76F, 0.62F, 1.0F) : new Vector3f(0.92F, 0.94F, 1.0F);
        Vector3f accent = phase2 ? new Vector3f(1.0F, 0.88F, 0.56F) : new Vector3f(0.98F, 0.86F, 0.55F);
        DustParticleOptions dustMain = new DustParticleOptions(primary, 1.4F);
        DustParticleOptions dustAccent = new DustParticleOptions(accent, 1.2F);

        switch (kind) {
            case VisualCueS2C.KIND_SILVER_WAVE -> {
                for (int i = 0; i < 18; i++) {
                    double d = (i / 17.0) * radius;
                    Vec3 p = pos.add(dir.scale(d));
                    level.addParticle(dustMain, p.x, p.y, p.z, dir.x * 0.12, 0.02, dir.z * 0.12);
                    if (i % 3 == 0) {
                        level.addParticle(ParticleTypes.END_ROD, p.x, p.y + 0.15, p.z, dir.x * 0.15, 0.03, dir.z * 0.15);
                    }
                }
            }
            case VisualCueS2C.KIND_GUARD_CLANG -> {
                for (int i = 0; i < 16; i++) {
                    double a = (i / 16.0) * Math.PI * 2.0;
                    level.addParticle(dustAccent, pos.x, pos.y, pos.z,
                        Math.cos(a) * 0.25, 0.08 + (i % 3) * 0.05, Math.sin(a) * 0.25);
                    if (i % 2 == 0) {
                        level.addParticle(ParticleTypes.CRIT, pos.x, pos.y, pos.z,
                            Math.cos(a) * 0.35, 0.12, Math.sin(a) * 0.35);
                    }
                }
            }
            case VisualCueS2C.KIND_CONVERGENCE_IMPACT -> {
                for (int i = 0; i < 36; i++) {
                    double a = (i / 36.0) * Math.PI * 2.0;
                    double r = radius * 0.85;
                    level.addParticle(dustMain,
                        pos.x + Math.cos(a) * r, pos.y + 0.25, pos.z + Math.sin(a) * r,
                        Math.cos(a) * 0.14, 0.15, Math.sin(a) * 0.14);
                }
                for (int y = 0; y < 12; y++) {
                    level.addParticle(ParticleTypes.END_ROD, pos.x, pos.y + 0.4 + y * 0.5, pos.z, 0, 0.06, 0);
                }
            }
            case VisualCueS2C.KIND_PHASE2_BURST -> {
                for (int i = 0; i < 32; i++) {
                    double a = (i / 32.0) * Math.PI * 2.0;
                    level.addParticle(dustMain,
                        pos.x + Math.cos(a) * 1.4, pos.y + 0.5, pos.z + Math.sin(a) * 1.4,
                        Math.cos(a) * 0.22, 0.10, Math.sin(a) * 0.22);
                    if (i % 2 == 0) {
                        level.addParticle(dustAccent,
                            pos.x + Math.cos(a) * 0.9, pos.y + 1.2, pos.z + Math.sin(a) * 0.9,
                            Math.cos(a) * 0.14, 0.16, Math.sin(a) * 0.14);
                    }
                }
            }
            default -> {}
        }
    }

    @Mod.EventBusSubscriber(modid = WhiteNightMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBusEvents {
        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(WhiteNightMod.VESPER_CANTOR.get(), VesperCantorRenderer::new);
        }
    }

    @Mod.EventBusSubscriber(modid = WhiteNightMod.MOD_ID, value = Dist.CLIENT)
    public static final class ForgeBusEvents {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            syncWorld(mc.level);
            if (currentLevel == null) return;

            long now = currentLevel.getGameTime();
            VISUAL_CUES.removeIf(c -> now - c.bornTick() >= c.duration());

            Iterator<Map.Entry<Integer, ClientSwordCast>> it = ACTIVE_CASTS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, ClientSwordCast> entry = it.next();
                ClientSwordCast cast = entry.getValue();
                Entity ent = currentLevel.getEntity(cast.entityId);
                if (!(ent instanceof VesperCantorEntity boss) || !boss.isAlive()
                    || (now - cast.localStartTick) >= cast.skill.durationTicks) {
                    it.remove();
                    LIVE_SOCKETS.remove(cast.entityId);
                }
            }
        }

        @SubscribeEvent
        public static void onRenderLevelStage(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
            Minecraft mc = Minecraft.getInstance();
            syncWorld(mc.level);
            if (currentLevel == null) return;

            Vec3 cam = event.getCamera().getPosition();
            PoseStack pose = event.getPoseStack();
            float pt = event.getPartialTick();
            long now = currentLevel.getGameTime();
            MultiBufferSource.BufferSource batch = mc.renderBuffers().bufferSource();

            // 1. 绘制 6 柄离体独立飞剑 + 预警圆/剑牢光墙/巨十字法阵
            for (ClientSwordCast cast : ACTIVE_CASTS.values()) {
                Entity ent = currentLevel.getEntity(cast.entityId);
                if (!(ent instanceof VesperCantorEntity boss) || !boss.isAlive()) continue;
                float elapsed = (now - cast.localStartTick) + pt;
                if (elapsed < 0.0F || elapsed >= cast.skill.durationTicks) continue;

                renderCastTelegraphAndField(pose, batch, cam, boss, cast, elapsed, pt);
                renderDetachedBlades(pose, batch, cam, boss, cast, elapsed, pt);
            }

            // 2. 绘制圣裁银白剑气、反刃刀光、归一冲击柱、二阶段爆发环
            if (!VISUAL_CUES.isEmpty()) {
                renderVisualCues(pose, batch, cam, now, pt);
            }
        }
    }

    // ==================== 独立飞剑 3D 模型渲染（vesper_blade_l1..r3） ====================

    private static void renderDetachedBlades(PoseStack poseStack, MultiBufferSource.BufferSource batch,
                                             Vec3 cam, VesperCantorEntity boss, ClientSwordCast cast,
                                             float elapsed, float partialTick) {
        int detachedMask = VesperAnimationState.computeDetachedMask(cast.skill, cast.activeSlotsMask, elapsed);
        if (detachedMask == 0) return;

        double ex = Mth.lerp(partialTick, boss.xo, boss.getX());
        double ey = Mth.lerp(partialTick, boss.yo, boss.getY());
        double ez = Mth.lerp(partialTick, boss.zo, boss.getZ());
        float bodyYaw = Mth.rotLerp(partialTick, boss.yBodyRotO, boss.yBodyRot);
        Vec3d bossPos = new Vec3d(ex, ey, ez);

        ResourceLocation diffuseTex = VesperCantorModel.getDiffuseTexture(boss, partialTick);
        ResourceLocation glowTex = VesperCantorModel.getGlowTexture(boss, partialTick);
        RenderType diffuseType = RenderType.entityCutoutNoCull(diffuseTex);
        RenderType glowType = RenderType.entityTranslucentEmissive(glowTex);

        Pose[] captured = LIVE_SOCKETS.get(boss.getId());
        Map<ResourceLocation, BakedGeoModel> modelCache = GeckoLibCache.getBakedModels();

        for (SwordSlot slot : SwordSlot.values()) {
            if ((detachedMask & slot.bit) == 0) continue;
            BakedGeoModel bladeModel = modelCache.get(BLADE_GEO_IDS[slot.index]);
            if (bladeModel == null) continue;

            Pose liveSocket = (captured != null && captured[slot.index] != null)
                ? captured[slot.index]
                : VesperBladeTrajectory.estimateSocketPose(bossPos, bodyYaw, slot);
            if (cast.releaseSockets[slot.index] == null) {
                cast.releaseSockets[slot.index] = liveSocket;
            }

            Pose sampled = VesperBladeTrajectory.sample(
                cast.skill, slot, elapsed, cast.activeSlotsMask,
                cast.anchors, cast.releaseSockets[slot.index], liveSocket
            );
            if (sampled == null) continue;

            // 计算 vesper_blade.animation.json 规定的轻幅自转与入地微颤
            float rollDeg = computeBladeRollDegrees(cast.skill, slot, elapsed);
            float bounceY = computeBladeImpactBounceBlocks(cast.skill, slot, elapsed);

            int packedLight = LevelRenderer.getLightColor(
                currentLevel, BlockPos.containing(sampled.pos().x(), sampled.pos().y(), sampled.pos().z())
            );

            poseStack.pushPose();
            try {
                poseStack.translate(
                    sampled.pos().x() - cam.x,
                    sampled.pos().y() - cam.y + bounceY,
                    sampled.pos().z() - cam.z
                );
                Quaternionf q = new Quaternionf(
                    (float) sampled.rot().x(),
                    (float) sampled.rot().y(),
                    (float) sampled.rot().z(),
                    (float) sampled.rot().w()
                );
                q.normalize();
                poseStack.mulPose(q);
                if (Math.abs(rollDeg) > 0.01F) {
                    poseStack.mulPose(Axis.YP.rotationDegrees(rollDeg));
                }

                renderBakedGeoModel(poseStack, batch.getBuffer(diffuseType), bladeModel, packedLight);
                renderBakedGeoModel(poseStack, batch.getBuffer(glowType), bladeModel, LightTexture.FULL_BRIGHT);
            } finally {
                poseStack.popPose();
            }
        }
        batch.endBatch(diffuseType);
        batch.endBatch(glowType);
    }

    private static float computeBladeRollDegrees(SwordSkill skill, SwordSlot slot, float elapsed) {
        String clip = VesperAnimationState.resolveBladeClip(skill, slot, elapsed);
        if (clip.endsWith("planted")) {
            return 1.7F * Mth.sin((elapsed / 20.0F) * Mth.TWO_PI);
        }
        if (clip.endsWith("cross_hold")) {
            return 3.0F * Mth.sin((elapsed / 16.0F) * Mth.TWO_PI);
        }
        if (clip.endsWith("recall")) {
            float local = Math.max(0.0F, elapsed - slot.recallTick(skill));
            return -10.0F * Mth.sin(Mth.clamp(local / 12.0F, 0.0F, 1.0F) * Mth.TWO_PI);
        }
        if (clip.endsWith("impact")) {
            return 4.5F * Mth.sin((elapsed / 6.0F) * Mth.TWO_PI);
        }
        return 6.0F * Mth.sin((elapsed / 16.0F) * Mth.TWO_PI);
    }

    private static float computeBladeImpactBounceBlocks(SwordSkill skill, SwordSlot slot, float elapsed) {
        int impactTick = skill == SwordSkill.SWORD_PRISON
            ? slot.prisonPlantTick()
            : (skill == SwordSkill.SWORD_CONVERGENCE ? slot.convergenceImpactTick() : -999);
        float dt = elapsed - impactTick;
        if (dt >= 0.0F && dt <= 6.0F) {
            return (float) (0.05 * Math.sin((dt / 6.0) * Math.PI));
        }
        return 0.0F;
    }

    /** 将 GeckoLib 4 已烘焙的单骨模型（22 cubes）直接写入 VertexConsumer。 */
    private static void renderBakedGeoModel(PoseStack poseStack, VertexConsumer vc,
                                            BakedGeoModel model, int packedLight) {
        Matrix4f poseMat = poseStack.last().pose();
        Matrix3f normalMat = poseStack.last().normal();
        for (GeoBone bone : model.topLevelBones()) {
            renderGeoBoneCubes(poseStack, poseMat, normalMat, vc, bone, packedLight);
        }
    }

    private static void renderGeoBoneCubes(PoseStack poseStack, Matrix4f poseMat, Matrix3f normalMat,
                                           VertexConsumer vc, GeoBone bone, int packedLight) {
        for (GeoCube cube : bone.getCubes()) {
            poseStack.pushPose();
            try {
                // 使用 GeckoLib 4 原生 RenderUtils 变换接口，确保与主体模型立方体完全同构
                RenderUtils.translateToPivotPoint(poseStack, cube);
                RenderUtils.rotateMatrixAroundCube(poseStack, cube);
                RenderUtils.translateAwayFromPivotPoint(poseStack, cube);
                Matrix4f cPose = poseStack.last().pose();
                Matrix3f cNorm = poseStack.last().normal();
                for (GeoQuad quad : cube.quads()) {
                    if (quad == null) continue;
                    Vector3f n = new Vector3f(quad.normal()).mul(cNorm);
                    for (GeoVertex v : quad.vertices()) {
                        Vector3f p = v.position();
                        vc.vertex(cPose, p.x(), p.y(), p.z())
                            .color(1.0F, 1.0F, 1.0F, 1.0F)
                            .uv(v.texU(), v.texV())
                            .overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(packedLight)
                            .normal(n.x(), n.y(), n.z())
                            .endVertex();
                    }
                }
            } finally {
                poseStack.popPose();
            }
        }
        for (GeoBone child : bone.getChildBones()) {
            renderGeoBoneCubes(poseStack, poseMat, normalMat, vc, child, packedLight);
        }
    }

    // ==================== 预警图形与结界光墙渲染 ====================

    private static void renderCastTelegraphAndField(PoseStack pose, MultiBufferSource.BufferSource batch,
                                                    Vec3 cam, VesperCantorEntity boss, ClientSwordCast cast,
                                                    float elapsed, float pt) {
        boolean p2 = boss.isPhase2Visual(pt);
        float rCol = p2 ? 0.80F : 0.96F;
        float gCol = p2 ? 0.68F : 0.88F;
        float bCol = p2 ? 1.00F : 0.62F;

        RenderType rt = RenderType.entityTranslucentEmissive(WHITE_TEX);
        VertexConsumer vc = batch.getBuffer(rt);

        if (cast.skill == SwordSkill.SWORD_PRISON && elapsed < 76.0F) {
            Vec3[] ring = new Vec3[6];
            for (int k = 0; k < 6; k++) {
                Vec3d v = cast.anchors.floorVertices[SwordSlot.PRISON_VERTEX_ORDER[k].index];
                ring[k] = new Vec3(v.x(), v.y() + 0.05, v.z());
            }
            boolean fieldActive = elapsed >= 32.0F && elapsed < 70.0F;
            float baseAlpha = elapsed < 32.0F
                ? (0.35F + 0.35F * (elapsed / 32.0F))
                : (fieldActive ? 0.82F : Mth.clamp((76.0F - elapsed) / 6.0F, 0.0F, 1.0F) * 0.55F);

            // 六边形贴地光边 + 顶点定位环
            for (int k = 0; k < 6; k++) {
                Vec3 a = ring[k];
                Vec3 b = ring[(k + 1) % 6];
                drawGroundRibbon(pose, vc, cam, a, b, fieldActive ? 0.16F : 0.10F, rCol, gCol, bCol, baseAlpha);
                drawGroundRing(pose, vc, cam, a, 0.42F, 0.08F, 12, rCol, gCol, bCol, baseAlpha * 0.9F);
                // 32..70t 结界激活期：六面半透明竖直光墙（底亮顶羽化，清晰指示边缘触碰伤害）
                if (fieldActive) {
                    drawVerticalGradientWall(pose, vc, cam, a, b, 1.85F, rCol, gCol, bCol, 0.42F, 0.04F);
                }
            }
        } else if (cast.skill == SwordSkill.SWORD_CONVERGENCE && elapsed < 78.0F) {
            Vec3 center = new Vec3(cast.anchors.origin.x(), cast.anchors.origin.y() + 0.05, cast.anchors.origin.z());
            float radius = WhiteNightConfig.CONVERGENCE_RADIUS.get().floatValue();
            float charge = Mth.clamp(elapsed / 69.0F, 0.0F, 1.0F);
            float fade = elapsed <= 71.0F ? (0.42F + 0.48F * charge) : Mth.clamp((78.0F - elapsed) / 7.0F, 0.0F, 1.0F) * 0.75F;

            // 外圈 5 格大预警环 + 内收缩进度环 + 贴地圣十字线
            drawGroundRing(pose, vc, cam, center, radius, 0.18F, 36, rCol, gCol, bCol, fade);
            drawGroundRing(pose, vc, cam, center, radius * (1.0F - 0.82F * charge), 0.10F, 28, 1.0F, 0.96F, 0.85F, fade * 0.85F);

            double c = Math.cos(cast.anchors.headingRad);
            double s = Math.sin(cast.anchors.headingRad);
            Vec3 ax = new Vec3(c * radius * 0.92, 0.0, s * radius * 0.92);
            Vec3 az = new Vec3(-s * radius * 0.92, 0.0, c * radius * 0.92);
            drawGroundRibbon(pose, vc, cam, center.subtract(ax), center.add(ax), 0.22F, rCol, gCol, bCol, fade * 0.9F);
            drawGroundRibbon(pose, vc, cam, center.subtract(az), center.add(az), 0.22F, rCol, gCol, bCol, fade * 0.9F);

            // 48..69t 巨型十字悬空蓄能光辉
            if (elapsed >= 44.0F && elapsed <= 70.0F) {
                float crossAlpha = Mth.clamp((elapsed - 44.0F) / 8.0F, 0.0F, 1.0F) * 0.55F;
                Vec3 airCenter = center.add(0.0, 6.4, 0.0);
                drawGroundRibbon(pose, vc, cam, airCenter.subtract(ax.scale(0.45)), airCenter.add(ax.scale(0.45)),
                    0.18F, 1.0F, 0.95F, 0.82F, crossAlpha);
            }
        } else if (cast.skill == SwordSkill.SWORD_HUNT) {
            for (int h = 0; h < 3; h++) {
                SwordSlot slot = SwordSlot.HUNT_SLOTS[h];
                if ((cast.activeSlotsMask & slot.bit) == 0) continue;
                int strike = slot.huntStrikeTick();
                if (elapsed > strike + 3) continue;
                Vec3d sp = (cast.anchors.huntHasRefresh[h] && cast.anchors.huntRefreshPoints[h] != null)
                    ? cast.anchors.huntRefreshPoints[h]
                    : cast.anchors.huntStrikePoints[h];
                if (sp == null) continue;
                Vec3 mark = new Vec3(sp.x(), sp.y() - 0.75, sp.z());
                drawGroundRing(pose, vc, cam, mark, 0.95F, 0.10F, 18, rCol, gCol, bCol, 0.65F);
            }
        }

        batch.endBatch(rt);
    }

    // ==================== 离散技能视觉事件（银白剑气 / 刀弧 / 冲击柱） ====================

    private static void renderVisualCues(PoseStack pose, MultiBufferSource.BufferSource batch,
                                         Vec3 cam, long now, float pt) {
        RenderType rt = RenderType.entityTranslucentEmissive(WHITE_TEX);
        VertexConsumer vc = batch.getBuffer(rt);

        for (VisualCueInstance c : VISUAL_CUES) {
            float age = (now - c.bornTick()) + pt;
            float prog = Mth.clamp(age / c.duration(), 0.0F, 1.0F);
            float alpha = (1.0F - prog) * (1.0F - prog * 0.35F);
            float r = c.phase2() ? 0.82F : 0.94F;
            float g = c.phase2() ? 0.72F : 0.96F;
            float b = 1.0F;

            switch (c.kind()) {
                case VisualCueS2C.KIND_SILVER_WAVE -> {
                    // 8 格高速推进的银白新月剑气弧（水平宽翼 + 竖直刀脊，任意角度清晰可读）
                    Vec3 head = c.pos().add(c.dir().scale(prog * c.radius()));
                    Vec3 right = new Vec3(-c.dir().z, 0.0, c.dir().x).normalize();
                    Vec3 leftTip = head.subtract(right.scale(2.1)).subtract(c.dir().scale(0.95));
                    Vec3 rightTip = head.add(right.scale(2.1)).subtract(c.dir().scale(0.95));
                    Vec3 backCenter = head.subtract(c.dir().scale(0.60));
                    drawGroundRibbon(pose, vc, cam, leftTip, head, 0.34F, r, g, b, alpha * 0.96F);
                    drawGroundRibbon(pose, vc, cam, head, rightTip, 0.34F, r, g, b, alpha * 0.96F);
                    drawGroundRibbon(pose, vc, cam, leftTip, backCenter, 0.16F, 1.0F, 0.98F, 0.92F, alpha * 0.72F);
                    drawGroundRibbon(pose, vc, cam, backCenter, rightTip, 0.16F, 1.0F, 0.98F, 0.92F, alpha * 0.72F);
                    drawFeatheredCrossBlade(pose, vc, cam, head.subtract(0.0, 0.35, 0.0), right.scale(1.8), 0.75F,
                        r, g, b, alpha * 0.65F);
                }
                case VisualCueS2C.KIND_SLASH_ARC -> {
                    Vec3 right = new Vec3(-c.dir().z, 0.0, c.dir().x).normalize();
                    int segs = 10;
                    float arcR = Math.min(3.6F, c.radius() * 0.82F);
                    Vec3 prev = null;
                    for (int i = 0; i <= segs; i++) {
                        double ang = Math.toRadians(-68.0 + 136.0 * (i / (double) segs));
                        Vec3 p = c.pos()
                            .add(c.dir().scale(Math.cos(ang) * arcR))
                            .add(right.scale(Math.sin(ang) * arcR))
                            .add(0.0, (i - segs * 0.5) * 0.04, 0.0);
                        if (prev != null) {
                            drawGroundRibbon(pose, vc, cam, prev, p, 0.22F * (1.0F - prog * 0.5F), r, g, b, alpha * 0.85F);
                        }
                        prev = p;
                    }
                }
                case VisualCueS2C.KIND_CONVERGENCE_IMPACT -> {
                    float ringR = c.radius() * (0.25F + 0.80F * prog);
                    drawGroundRing(pose, vc, cam, c.pos().add(0, 0.08, 0), ringR, 0.35F * (1.0F - prog * 0.5F),
                        32, r, g, b, alpha * 0.9F);
                    // 左右+顶底四向羽化圣十字光幕（无生硬矩形切边、不过曝）
                    Vec3 ax = new Vec3(c.radius() * 0.68 * (1.0 - prog * 0.22), 0.0, 0.0);
                    Vec3 az = new Vec3(0.0, 0.0, c.radius() * 0.68 * (1.0 - prog * 0.22));
                    float h = 5.4F * (1.0F - prog * 0.28F);
                    drawFeatheredCrossBlade(pose, vc, cam, c.pos(), ax, h, r, g, b, alpha * 0.62F);
                    drawFeatheredCrossBlade(pose, vc, cam, c.pos(), az, h, r, g, b, alpha * 0.62F);
                }
                case VisualCueS2C.KIND_PHASE2_BURST -> {
                    float ringR = 0.8F + c.radius() * prog;
                    drawGroundRing(pose, vc, cam, c.pos().add(0, -1.35, 0), ringR, 0.26F, 28,
                        0.82F, 0.68F, 1.0F, alpha * 0.85F);
                    drawGroundRing(pose, vc, cam, c.pos().add(0, -0.35, 0), ringR * 0.72F, 0.16F, 24,
                        1.0F, 0.90F, 0.60F, alpha * 0.72F);
                }
                case VisualCueS2C.KIND_GUARD_CLANG -> {
                    float starR = 0.45F + 1.25F * prog;
                    drawGroundRing(pose, vc, cam, c.pos(), starR, 0.14F, 16, 1.0F, 0.92F, 0.65F, alpha * 0.92F);
                }
                default -> {}
            }
        }
        batch.endBatch(rt);
    }

    // ==================== 轻量级基础几何图元 ====================

    private static void drawGroundRibbon(PoseStack pose, VertexConsumer vc, Vec3 cam,
                                         Vec3 a, Vec3 b, float halfWidth,
                                         float r, float g, float bl, float alpha) {
        if (alpha <= 0.02F) return;
        Vec3 diff = b.subtract(a);
        Vec3 horiz = new Vec3(diff.x, 0.0, diff.z);
        if (horiz.lengthSqr() < 1.0e-5) return;
        Vec3 perp = new Vec3(-horiz.z, 0.0, horiz.x).normalize().scale(halfWidth);

        Vec3 ar = a.subtract(cam);
        Vec3 br = b.subtract(cam);
        Matrix4f mat = pose.last().pose();
        Matrix3f norm = pose.last().normal();
        quadDouble(vc, mat, norm,
            ar.subtract(perp), ar.add(perp), br.add(perp), br.subtract(perp),
            r, g, bl, alpha, alpha);
    }

    private static void drawGroundRing(PoseStack pose, VertexConsumer vc, Vec3 cam,
                                       Vec3 center, float radius, float halfWidth, int segments,
                                       float r, float g, float bl, float alpha) {
        if (alpha <= 0.02F || radius <= 0.05F) return;
        float rIn = Math.max(0.02F, radius - halfWidth);
        float rOut = radius + halfWidth;
        Vec3 cRel = center.subtract(cam);
        Matrix4f mat = pose.last().pose();
        Matrix3f norm = pose.last().normal();
        for (int i = 0; i < segments; i++) {
            double a0 = (i / (double) segments) * Math.PI * 2.0;
            double a1 = ((i + 1) / (double) segments) * Math.PI * 2.0;
            Vec3 p0In = cRel.add(Math.cos(a0) * rIn, 0.0, Math.sin(a0) * rIn);
            Vec3 p0Out = cRel.add(Math.cos(a0) * rOut, 0.0, Math.sin(a0) * rOut);
            Vec3 p1Out = cRel.add(Math.cos(a1) * rOut, 0.0, Math.sin(a1) * rOut);
            Vec3 p1In = cRel.add(Math.cos(a1) * rIn, 0.0, Math.sin(a1) * rIn);
            quadDouble(vc, mat, norm, p0In, p0Out, p1Out, p1In, r, g, bl, alpha, alpha);
        }
    }

    private static void drawVerticalGradientWall(PoseStack pose, VertexConsumer vc, Vec3 cam,
                                                 Vec3 a, Vec3 b, float height,
                                                 float r, float g, float bl, float bottomAlpha, float topAlpha) {
        if (bottomAlpha <= 0.02F && topAlpha <= 0.02F) return;
        Vec3 ar = a.subtract(cam);
        Vec3 br = b.subtract(cam);
        Vec3 aTop = ar.add(0.0, height, 0.0);
        Vec3 bTop = br.add(0.0, height, 0.0);
        Matrix4f mat = pose.last().pose();
        Matrix3f norm = pose.last().normal();
        quadDouble(vc, mat, norm, ar, br, bTop, aTop, r, g, bl, bottomAlpha, topAlpha);
    }

    /** 中心亮、左右端面与顶部全羽化归零的竖直光幕（杜绝矩形硬边）。 */
    private static void drawFeatheredCrossBlade(PoseStack pose, VertexConsumer vc, Vec3 cam,
                                                Vec3 center, Vec3 halfAxis, float height,
                                                float r, float g, float bl, float centerBottomAlpha) {
        if (centerBottomAlpha <= 0.02F) return;
        Vec3 cRel = center.subtract(cam);
        Vec3 lRel = cRel.subtract(halfAxis);
        Vec3 rRel = cRel.add(halfAxis);
        Vec3 cTop = cRel.add(0.0, height, 0.0);
        Vec3 lTop = lRel.add(0.0, height, 0.0);
        Vec3 rTop = rRel.add(0.0, height, 0.0);
        Matrix4f mat = pose.last().pose();
        Matrix3f norm = pose.last().normal();

        // 左翼：外沿 alpha=0 -> 中轴 alpha=centerBottomAlpha，顶部 alpha=0
        quadCornersDouble(vc, mat, norm, lRel, cRel, cTop, lTop, r, g, bl,
            0.0F, centerBottomAlpha, 0.0F, 0.0F);
        // 右翼：中轴 alpha=centerBottomAlpha -> 外沿 alpha=0，顶部 alpha=0
        quadCornersDouble(vc, mat, norm, cRel, rRel, rTop, cTop, r, g, bl,
            centerBottomAlpha, 0.0F, 0.0F, 0.0F);
    }

    private static void quadCornersDouble(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                                          Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                                          float r, float g, float bl,
                                          float aA, float aB, float aC, float aD) {
        vtx(vc, mat, norm, a, 0.0F, 0.0F, r, g, bl, aA);
        vtx(vc, mat, norm, b, 1.0F, 0.0F, r, g, bl, aB);
        vtx(vc, mat, norm, c, 1.0F, 1.0F, r, g, bl, aC);
        vtx(vc, mat, norm, d, 0.0F, 1.0F, r, g, bl, aD);

        vtx(vc, mat, norm, d, 0.0F, 1.0F, r, g, bl, aD);
        vtx(vc, mat, norm, c, 1.0F, 1.0F, r, g, bl, aC);
        vtx(vc, mat, norm, b, 1.0F, 0.0F, r, g, bl, aB);
        vtx(vc, mat, norm, a, 0.0F, 0.0F, r, g, bl, aA);
    }

    private static void quadDouble(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                                   Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                                   float r, float g, float bl, float bottomAlpha, float topAlpha) {
        vtx(vc, mat, norm, a, 0.0F, 0.0F, r, g, bl, bottomAlpha);
        vtx(vc, mat, norm, b, 1.0F, 0.0F, r, g, bl, bottomAlpha);
        vtx(vc, mat, norm, c, 1.0F, 1.0F, r, g, bl, topAlpha);
        vtx(vc, mat, norm, d, 0.0F, 1.0F, r, g, bl, topAlpha);

        vtx(vc, mat, norm, d, 0.0F, 1.0F, r, g, bl, topAlpha);
        vtx(vc, mat, norm, c, 1.0F, 1.0F, r, g, bl, topAlpha);
        vtx(vc, mat, norm, b, 1.0F, 0.0F, r, g, bl, bottomAlpha);
        vtx(vc, mat, norm, a, 0.0F, 0.0F, r, g, bl, bottomAlpha);
    }

    private static void vtx(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                            Vec3 p, float u, float v, float r, float g, float b, float a) {
        vc.vertex(mat, (float) p.x, (float) p.y, (float) p.z)
            .color(r, g, b, a)
            .uv(u, v)
            .overlayCoords(OverlayTexture.NO_OVERLAY)
            .uv2(LightTexture.FULL_BRIGHT)
            .normal(norm, 0.0F, 1.0F, 0.0F)
            .endVertex();
    }
}
