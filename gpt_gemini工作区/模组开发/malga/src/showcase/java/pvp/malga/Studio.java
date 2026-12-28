package pvp.malga;

import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.*;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import com.mojang.blaze3d.vertex.*;

@Mod("malga")
public class Studio {
    static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,"malga");
    static final RegistryObject<EntityType<Stand>> STAND=TYPES.register("studio",()->EntityType.Builder.of(Stand::new,MobCategory.MISC).sized(2,5.5f).build("malga:studio"));
    static final String OUT=System.getProperty("taotie.vfx.capture","");
    static volatile boolean hot,done;
    static volatile String shot;
    public Studio(){
        software.bernie.geckolib.GeckoLib.initialize();
        var bus=FMLJavaModLoadingContext.get().getModEventBus();
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e)->e.put(STAND.get(),Mob.createMobAttributes().build()));
    }
    public static class Stand extends PathfinderMob implements GeoEntity {
        final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
        public Stand(EntityType<? extends PathfinderMob> t,Level w){super(t,w);setNoAi(true);setPersistenceRequired();}
        @Override public boolean isPickable(){return false;}
        public void registerControllers(AnimatableManager.ControllerRegistrar c){}
        public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    }
    @Mod.EventBusSubscriber(modid="malga",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static class Render {
        static ResourceLocation id(String p){return new ResourceLocation("malga",p);}
        @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
            e.registerEntityRenderer(STAND.get(),ctx->{
                var r=new GeoEntityRenderer<Stand>(ctx,new GeoModel<Stand>(){
                    @Override public void setCustomAnimations(Stand b,long id,software.bernie.geckolib.core.animation.AnimationState<Stand> state){Reel.sample(this);}
                    public ResourceLocation getModelResource(Stand b){return id("geo/malga.geo.json");}
                    public ResourceLocation getTextureResource(Stand b){return id(Reel.emission<.45f?"textures/entity/malga_cold.png":"textures/entity/malga.png");}
                    public ResourceLocation getAnimationResource(Stand b){return id("animations/malga.animation.json");}
                });
                r.addRenderLayer(new GeoRenderLayer<Stand>(r){
                    public void render(PoseStack s,Stand b,BakedGeoModel model,RenderType type,MultiBufferSource src,VertexConsumer v,float t,int l,int o){
                        var glow=RenderType.entityTranslucentEmissive(id("textures/entity/malga"+(hot?"_phase2":"")+"_glowmask.png"));
                        getRenderer().reRender(model,s,src,b,glow,src.getBuffer(glow),t,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,1,1,1,Reel.emission);
                    }
                });
                return r;
            });
        }
    }
    @Mod.EventBusSubscriber(modid="malga",value=Dist.CLIENT)
    public static class Camera {
        static int tick;
        static final String[] labels={"front","back","left","right","threequarter","low","overload","detail","scale"};
        static final double[] angles={0,180,90,-90,38,-26,0,0,0};
        @SubscribeEvent public static void stage(TickEvent.ServerTickEvent e){
            if(OUT.isBlank() || done || e.phase!=TickEvent.Phase.END || !e.getServer().isSingleplayer()) return;
            var players=e.getServer().getPlayerList().getPlayers();
            if(players.size()!=1)return;
            var p=players.get(0);
            var w=p.serverLevel();
            if(++tick==10){
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying=true;p.onUpdateAbilities();
                p.teleportTo(w,0,162,-6,0,0);
                w.setDayTime(5700);w.setWeatherParameters(100000,0,false,false);
                w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,w.getServer());
                for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++)
                    w.setBlockAndUpdate(new BlockPos(x,159,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                Stand b=STAND.get().create(w);
                b.moveTo(.5,160,.5,180,0);b.yBodyRot=b.yHeadRot=180;
                w.addFreshEntity(b);
            }

            if(tick==160)p.teleportTo(w,.5,162.52,-2.35,0,0);
            if(tick==205)shot="detail.png";
            if(tick==214)p.teleportTo(w,.5,161.18,-5.1,0,0);
            if(tick==244)shot="front.png";
            if(tick==252)p.teleportTo(w,.5,161.18,6.1,180,0);
            if(tick==276)shot="back.png";
            if(tick==282)p.teleportTo(w,8.6,161.18,.5,90,-6);
            if(tick==306)shot="left.png";
            if(tick==312)p.teleportTo(w,-7.6,161.18,.5,-90,-6);
            if(tick==336)shot="right.png";
            if(tick==342)p.teleportTo(w,-2.22,160,-5.08,-26,-10);
            if(tick==366)shot="low.png";
            if(tick==372)p.teleportTo(w,1.88,161.58,-7.36,10,1);
            if(tick==405)Reel.ready=true;
        }
        @SubscribeEvent public static void capture(TickEvent.RenderTickEvent e){
            if(OUT.isBlank() || e.phase!=TickEvent.Phase.END)return;
            var mc=Minecraft.getInstance();
            if(mc.player==null)return;
            mc.options.hideGui=true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            String f=shot;
            if(f!=null){
                shot=null;
                System.out.println("[MALGA] "+f+" "+mc.options.graphicsMode().get());
                Screenshot.grab(new java.io.File(OUT),f,mc.getMainRenderTarget(),msg->{});
            }
            Reel.record(mc);
            if(Reel.start>0 && System.currentTimeMillis()-Reel.start>3500){done=true;mc.stop();}
        }
    }
}





