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
 static final java.util.List<AnimationAccessor<? extends StaticAnimation>> poses=new java.util.ArrayList<>();
 public Dodge(){var bus=FMLJavaModLoadingContext.get().getModEventBus();bus.addListener(this::skills);bus.addListener(this::hooks);bus.addListener(this::animations);Net.init();}
 private static volatile java.util.List<java.util.function.Consumer<net.minecraft.server.level.ServerPlayer>> preempt=java.util.List.of();
 private static volatile java.util.List<java.util.function.Predicate<net.minecraft.server.level.ServerPlayer>> gates=java.util.List.of();
 private static final java.util.Set<Class<?>> failed=java.util.concurrent.ConcurrentHashMap.newKeySet();
 static void bad(Object callback,Throwable failure){if(failed.add(callback.getClass()))com.mojang.logging.LogUtils.getLogger().error("Afterstep integration failed: {}", callback.getClass().getName(),failure);}
 static boolean canInterrupt(net.minecraft.server.level.ServerPlayer p){
  for(var gate:gates)try{if(!gate.test(p))return false;}catch(RuntimeException|LinkageError ex){bad(gate,ex);return false;}
  return true;
 }
 @SuppressWarnings("unchecked") void hooks(net.minecraftforge.fml.event.lifecycle.InterModProcessEvent event){
  var hooks=new java.util.ArrayList<java.util.function.Consumer<net.minecraft.server.level.ServerPlayer>>();
  event.getIMCStream("afterstep_accepted_v1"::equals).forEach(m->{
   Object obj=m.messageSupplier().get(); if(obj instanceof java.util.function.Consumer<?> hook)
    hooks.add((java.util.function.Consumer<net.minecraft.server.level.ServerPlayer>) hook);
  }); preempt=java.util.List.copyOf(hooks);
  var guards=new java.util.ArrayList<java.util.function.Predicate<net.minecraft.server.level.ServerPlayer>>();
  event.getIMCStream("afterstep_permitted_v1"::equals).forEach(m->{Object obj=m.messageSupplier().get();if(obj instanceof java.util.function.Predicate<?> gate)guards.add((java.util.function.Predicate<net.minecraft.server.level.ServerPlayer>)gate);});gates=java.util.List.copyOf(guards);
 }
 static void accepted(net.minecraft.server.level.ServerPlayer player){
  for(var hook:preempt)try{hook.accept(player);}catch(RuntimeException|LinkageError ex){bad(hook,ex);}
 }
 void skills(SkillBuildEvent e){SkillBuilder<Skill> b=Skill.createBuilder();b.setCategory(SkillCategories.DODGE);b.setResource(Skill.Resource.NONE);
 skill=e.createRegistryWorker(ID).build("afterstep",Marker::new,b);}
 static final class Marker extends Skill {Marker(SkillBuilder<Skill> b){super(b);}
 @Override public boolean canExecute(SkillContainer c){return false;}
 @Override public void executeOnServer(SkillContainer c,FriendlyByteBuf b){} }
 void animations(AnimationRegistryEvent e){e.newBuilder(ID,b->{poses.clear();pose(b,"forward",()->Animations.BIPED_STEP_FORWARD.get());pose(b,"back",()->Animations.BIPED_STEP_BACKWARD.get());pose(b,"left",()->Animations.BIPED_STEP_LEFT.get());pose(b,"right",()->Animations.BIPED_STEP_RIGHT.get());});}
 static void pose(AnimationBuilder b,String name,Supplier<StaticAnimation> original){poses.add(b.<VisualStep>nextAccessor("afterstep/"+name,a->new VisualStep(a,original)));}
 /** Share the installed clip, not native DodgeAnimation's root motion, damage state, stamina or AI indicator. */
 static class VisualStep extends MainFrameAnimation{
 final Supplier<StaticAnimation> original;
 VisualStep(AnimationAccessor<VisualStep> a,Supplier<StaticAnimation> original){super(.04f,a,Armatures.BIPED);this.original=original;
  newTimePair(0f,Rules.PROTECTED_INPUT_TICKS*.05f*1.6f);addState(EntityState.CAN_BASIC_ATTACK,false);addState(EntityState.CAN_SKILL_EXECUTION,false); }
 @Override public void loadAnimation(){}
 @Override public AnimationClip getAnimationClip(){return original.get().getAnimationClip();}
 @Override public float getTotalTime(){return original==null?.24f:Math.min(original.get().getTotalTime(),.36f);}
 @Override public float getPlaySpeed(LivingEntityPatch<?> entitypatch,DynamicAnimation animation){return 1.6f;}
 }
}