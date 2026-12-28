package pvp.dodge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraft.network.FriendlyByteBuf;
import yesman.epicfight.api.forgeevent.SkillBuildEvent;
import yesman.epicfight.skill.*;
import yesman.epicfight.api.animation.AnimationManager.*;
import yesman.epicfight.api.animation.types.*;
import yesman.epicfight.api.animation.AnimationClip;
import yesman.epicfight.gameasset.*;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import java.util.function.Supplier;
@Mod(Dodge.ID) public final class Dodge {
 public static final String ID="aureliadodge";
 static Skill skill;
 static final java.util.List<AnimationAccessor<StaticAnimation>> poses=new java.util.ArrayList<>();
 public Dodge(){var bus=FMLJavaModLoadingContext.get().getModEventBus();bus.addListener(this::skills);bus.addListener(this::animations);Net.init();}
 void skills(SkillBuildEvent e){SkillBuilder<Skill> b=Skill.createBuilder();b.setCategory(SkillCategories.DODGE);b.setResource(Skill.Resource.NONE);
 skill=e.createRegistryWorker(ID).build("afterstep",Marker::new,b);}
 static final class Marker extends Skill {Marker(SkillBuilder<Skill> b){super(b);}
 @Override public boolean canExecute(SkillContainer c){return false;}
 @Override public void executeOnServer(SkillContainer c,FriendlyByteBuf b){} }
 void animations(AnimationRegistryEvent e){e.newBuilder(ID,b->{poses.clear();pose(b,"forward",()->Animations.BIPED_STEP_FORWARD.get());pose(b,"back",()->Animations.BIPED_STEP_BACKWARD.get());pose(b,"left",()->Animations.BIPED_STEP_LEFT.get());pose(b,"right",()->Animations.BIPED_STEP_RIGHT.get());});}
 static void pose(AnimationBuilder b,String name,Supplier<StaticAnimation> original){poses.add(b.nextAccessor("afterstep/"+name,a->new VisualStep(a,original)));}
 /** Share the installed clip, not native DodgeAnimation's root motion, damage state, stamina or AI indicator. */
 static class VisualStep extends StaticAnimation{
 final Supplier<StaticAnimation> original;
 VisualStep(AnimationAccessor<StaticAnimation> a,Supplier<StaticAnimation> original){super(.04f,false,a,Armatures.BIPED);this.original=original;}
 @Override public void loadAnimation(){}
 @Override public AnimationClip getAnimationClip(){return original.get().getAnimationClip();}
 @Override public float getTotalTime(){return original==null?.24f:Math.min(original.get().getTotalTime(),.36f);}
 @Override public float getPlaySpeed(LivingEntityPatch<?> entitypatch,DynamicAnimation animation){return 1.6f;}
 }
}