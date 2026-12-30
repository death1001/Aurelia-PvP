package battleblockguard.client;

import battleblockguard.BattleMode;
import battleblockguard.GuardApi;
import battleblockguard.GuardPose;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.mojang.logging.LogUtils;
import yesman.epicfight.api.animation.LivingMotion;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.animation.ClientAnimator;
import yesman.epicfight.api.client.animation.Layer;
import yesman.epicfight.api.client.forgeevent.UpdatePlayerMotionEvent;
import yesman.epicfight.gameasset.Animations;

/**
 * Use the same BLOCK composite-motion event as EF GuardSkill; no vanilla item-use trick,
 * combat skill activation, movement animation replacement, per-tick packets or ActionAnimation.
 * S2C guard state is read for the owner and all tracking clients, without local-input inference.
 */
@Mod.EventBusSubscriber(modid="battleblockguard",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class GuardPoseClient {
    private GuardPoseClient() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        if (!ModList.get().isLoaded("epicfight")) return;
        event.enqueueWork(() -> {
            try {
                Native.register();
            } catch (RuntimeException | LinkageError ex) {
                LogUtils.getLogger().warn("Unified guard visuals unavailable; gameplay remains independent",ex);
            }
        });
    }

    /** EF linkage exists only inside this lazy client class. */
    private static final class Native {
        private record Applied(AssetAccessor<? extends StaticAnimation> previous,
                               AssetAccessor<? extends StaticAnimation> replacement) {}
        // Animator-owned state. Weak keys do not retain entities, dimensions or sessions.
        private static final Map<ClientAnimator,Applied> APPLIED = new WeakHashMap<>();
        private static Field compositeField;
        private static boolean warned;

        static void register() {
            try {
                // EF 20.14.17's public getter is exact but supplies no remove/restore operation.
                // Access only the BLOCK entry; never reset all living animations or layers.
                compositeField=ClientAnimator.class.getDeclaredField("compositeLivingAnimations");
                if (!compositeField.trySetAccessible()) throw new IllegalStateException("EF composite map inaccessible");
                MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,
                        UpdatePlayerMotionEvent.CompositeLayer.class,Native::motion);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }

        @SuppressWarnings("unchecked")
        private static Map<LivingMotion,AssetAccessor<? extends StaticAnimation>> motions(ClientAnimator animator)
                throws IllegalAccessException {
            return (Map<LivingMotion,AssetAccessor<? extends StaticAnimation>>) compositeField.get(animator);
        }

        private static AssetAccessor<? extends StaticAnimation> select(GuardApi.Stance stance) {
            return switch (GuardPose.motionName(stance)) {
                case "LONGSWORD_GUARD" -> Animations.LONGSWORD_GUARD;
                case "GREATSWORD_GUARD" -> Animations.GREATSWORD_GUARD;
                case "SPEAR_GUARD" -> Animations.SPEAR_GUARD;
                case "UCHIGATANA_GUARD" -> Animations.UCHIGATANA_GUARD;
                case "SWORD_DUAL_GUARD" -> Animations.SWORD_DUAL_GUARD;
                default -> Animations.SWORD_GUARD;
            };
        }

        private static void restore(ClientAnimator animator,Map<LivingMotion,AssetAccessor<? extends StaticAnimation>> map) {
            Applied a=APPLIED.remove(animator);
            if (a==null||map.get(LivingMotions.BLOCK)!=a.replacement()) return;
            // EF's transition checks its old-motion mapping to locate the layer to fade.
            // With no prior BLOCK entry, removing that mapping alone would strand the pose.
            if (a.previous()!=a.replacement()) {
                var layer=animator.getCompositeLayer(a.replacement().get().getPriority());
                if(layer!=null&&!layer.isOff()&&layer.animationPlayer.getRealAnimation()==a.replacement())
                    layer.off(animator.getOwner());
            }
            if (a.previous()==null) map.remove(LivingMotions.BLOCK);
            else map.put(LivingMotions.BLOCK,a.previous());
        }

        private static void motion(UpdatePlayerMotionEvent.CompositeLayer event) {
            try {
                var patch=event.getPlayerPatch();
                Object original=patch.getOriginal();
                if (!(original instanceof Player player)) return;
                ClientAnimator animator=patch.getClientAnimator();
                if (animator==null) return;
                var state=patch.getEntityState();
                var map=motions(animator);
                GuardApi.Profile profile=GuardApi.isGuarding(player)?GuardApi.profile(player):null;
                if (profile==null || !player.isAlive() || player.isSpectator() || !BattleMode.isBattleMode(player)
                        || state==null || state.inaction() || state.attacking() || state.hurt()) {
                    restore(animator,map);
                    return;
                }
                var pose=select(profile.stance());
                // Native guard assets carry the root_upper_joints mask, with no MainFrame
                // state changes. Reject anything incompatible after an EF/resource update.
                if (pose==null || pose.get()==null || !pose.get().isRepeat()
                        || pose.get().isMainFrameAnimation()
                        || pose.get().getLayerType()!=Layer.LayerType.COMPOSITE_LAYER) {
                    restore(animator,map);
                    return;
                }
                Applied old=APPLIED.get(animator);
                var current=map.get(LivingMotions.BLOCK);
                if (old!=null && old.replacement()==current && old.replacement()==pose) {
                    event.setMotion(LivingMotions.BLOCK);
                    return;
                }
                restore(animator,map);
                var previous=map.get(LivingMotions.BLOCK);
                APPLIED.put(animator,new Applied(previous,pose));
                // No addLivingAnimation() side effect (that method can start a new animation
                // immediately). The native animator's normal motion comparison blends in pose.
                if(animator.currentCompositeMotion()==LivingMotions.BLOCK && previous!=pose) {
                    // Same logical motion but a changed weapon template. Only while idle,
                    // use EF's native living-animation change/blend, once (never each tick).
                    animator.addLivingAnimation(LivingMotions.BLOCK,pose);
                } else map.put(LivingMotions.BLOCK,pose);
                event.setMotion(LivingMotions.BLOCK);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                if (!warned) {
                    warned=true;
                    LogUtils.getLogger().warn("Unified guard visual fallback",ex);
                }
            }
        }
    }
}