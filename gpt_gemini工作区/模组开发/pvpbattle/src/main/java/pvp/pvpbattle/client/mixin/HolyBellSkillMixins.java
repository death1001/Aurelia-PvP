package pvp.pvpbattle.client.mixin;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.pvpbattle.HolyBell;
import pvp.pvpbattle.HolyBellSkillState;

/** Narrow logical-server skill boundaries; vanilla attacks, normal guard and dodge are not intercepted. */

// classskills 1.0.1
@Pseudo
@Mixin(targets="pvp.classskills.ClassSkillsMod",remap=false)
abstract class HolyBellClassCastMixin {
    @Inject(method="handleCast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, UUID target, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// classskills 1.0.1
@Pseudo
@Mixin(targets="pvp.classskills.core.ClassSkillRegistry",remap=false)
abstract class HolyBellClassRegistryMixin {
    @Inject(method="tryExecute",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void aurelia$deny0(ServerPlayer p, String skill, UUID target, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
}

// classskills 1.0.1
@Pseudo
@Mixin(targets="pvp.classskills.SupportSkills",remap=false)
abstract class HolyBellSupportMixin {
    @Inject(method="tryExecute",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, String skill, UUID target, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
}

// saiyan 1.0.0
@Pseudo
@Mixin(targets="pvp.saiyan.ability.SaiyanManager",remap=false)
abstract class HolyBellSaiyanManagerMixin {
    @Inject(method="commitForm",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$commit(ServerPlayer p,@Coerce Object data,@Coerce Object form,long now,boolean rage,CallbackInfo ci){
        if(HolyBellSkillState.denySaiyanCommit(p,data)){HolyBellSkillState.cancelSaiyan(p);ci.cancel();}
    }
    @Inject(method="tryCastSlot",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
    @Inject(method="requestTransformOrAscend",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, InteractionHand hand, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="tryStartFlight",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny2(ServerPlayer p, @Coerce Object data, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="onPlayerTick",at=@At("HEAD"),cancellable=false,require=0,remap=false)
    private static void aurelia$deny3(TickEvent.PlayerTickEvent event, CallbackInfo ci){if(event.phase==TickEvent.Phase.END && event.player instanceof ServerPlayer p && HolyBell.blocksActiveSkill(p)){HolyBellSkillState.cancelSaiyan(p);}}
}

// saiyan 1.0.0
@Pseudo
@Mixin(targets="pvp.saiyan.ability.SaiyanSkills",remap=false)
abstract class HolyBellSaiyanCastMixin {
    @Inject(method="tryCast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, @Coerce Object data, @Coerce Object skill, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
    @Inject(method="tickActiveCast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, @Coerce Object data, long time, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){HolyBellSkillState.cancelSaiyan(p);ci.cancel();}}
}

// thanos 1.0.0
@Pseudo
@Mixin(targets="pvp.thanos.ability.ThanosAbilities",remap=false)
abstract class HolyBellThanosCastMixin {
    @Inject(method="castPrimarySlot",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="castExtraSlot",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// thanos 1.0.0
@Pseudo
@Mixin(targets="pvp.thanos.item.ThanosMorphStorage",remap=false)
abstract class HolyBellThanosMorphMixin {
    @Inject(method="activateFromMorpher",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, ItemStack device, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// thanos 1.0.0
@Pseudo
@Mixin(targets="pvp.thanos.ability.ThanosSkillActions",remap=false)
abstract class HolyBellThanosReleaseMixin {
    @Inject(method="castPowerStone",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
    @Inject(method="executeSnapBurst",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="tickSixStoneBeam",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny2(ServerPlayer p, @Coerce Object session, boolean damage, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// hulk 1.0.0
@Pseudo
@Mixin(targets="pvp.hulk.ability.HulkAbilities",remap=false)
abstract class HolyBellHulkCastMixin {
    @Inject(method="castSlot",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// hulk 1.0.0
@Pseudo
@Mixin(targets="pvp.hulk.item.HulkArmor",remap=false)
abstract class HolyBellHulkMorphMixin {
    @Inject(method="toggle",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, ItemStack device, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)&&!HolyBellSkillState.transformed(p,"hulk")){ci.cancel();}}
}

// ironman 1.2.0
@Pseudo
@Mixin(targets="pvp.ironman.ability.IronManAbilities",remap=false)
abstract class HolyBellIronManCastMixin {
    @Inject(method="firePalmLaser",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$denyPalm(ServerPlayer p,CallbackInfo ci){if(HolyBell.blocksActiveSkill(p))ci.cancel();}
    @Inject(method="castSlot",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="startJetpackFlight",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// ironman 1.2.0
@Pseudo
@Mixin(targets="pvp.ironman.item.IronManArmor",remap=false)
abstract class HolyBellIronManMorphMixin {
    @Inject(method="toggle",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, ItemStack device, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)&&!HolyBellSkillState.transformed(p,"ironman")){ci.cancel();}}
}

// captainamerica 1.0.0
@Pseudo
@Mixin(targets="pvp.captainamerica.ability.CaptainAmericaAbilities",remap=false)
abstract class HolyBellCaptainCastMixin {
    @Inject(method="castSlot",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// captainamerica 1.0.0
@Pseudo
@Mixin(targets="pvp.captainamerica.item.CaptainAmericaArmor",remap=false)
abstract class HolyBellCaptainMorphMixin {
    @Inject(method="toggle",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, ItemStack device, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)&&!HolyBellSkillState.transformed(p,"captainamerica")){ci.cancel();}}
}

// joker 1.1.1
@Pseudo
@Mixin(targets="pvp.joker.ability.JokerAbilities",remap=false)
abstract class HolyBellJokerCastMixin {
    @Inject(method="castSlot",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="startGrapple",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, BlockPos target, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// joker 1.1.1
@Pseudo
@Mixin(targets="pvp.joker.item.JokerArmor",remap=false)
abstract class HolyBellJokerMorphMixin {
    @Inject(method="toggle",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, ItemStack device, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)&&!HolyBellSkillState.transformed(p,"joker")){ci.cancel();}}
}

// spiderman 1.2.1
@Pseudo
@Mixin(targets="pvp.spiderman.ability.SpiderAbilities",remap=false)
abstract class HolyBellSpiderMotionMixin {
    @Inject(method="motionInput",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private static void aurelia$denyMotion(ServerPlayer p,int action,int f,int l,CallbackInfo ci){if(HolyBell.blocksActiveSkill(p))ci.cancel();}
    @Inject(method="superJump(Lnet/minecraft/server/level/ServerPlayer;ZII)V",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private static void aurelia$denyJump(ServerPlayer p,boolean ground,int f,int l,CallbackInfo ci){if(HolyBell.blocksActiveSkill(p))ci.cancel();}
}

@Pseudo
@Mixin(targets="pvp.spiderman.ability.SpiderAbilities",remap=false)
abstract class HolyBellSpiderCastMixin {
    @Inject(method="castSlot",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// spiderman 1.2.1
@Pseudo
@Mixin(targets="pvp.spiderman.item.SpiderArmor",remap=false)
abstract class HolyBellSpiderMorphMixin {
    @Inject(method="toggle",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, ItemStack device, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)&&!HolyBellSkillState.transformed(p,"spiderman")){ci.cancel();}}
}

// hulk 1.0.0
@Pseudo
@Mixin(targets="pvp.hulk.ability.HulkSkillActions",remap=false)
abstract class HolyBellHulkReleaseMixin {
    @Inject(method="executeLandingShockwave",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="executeRoarCone",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// ironman 1.2.0
@Pseudo
@Mixin(targets="pvp.ironman.ability.SkillActions",remap=false)
abstract class HolyBellIronManActionsMixin {
    @Inject(method="execute",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, String action, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// joker 1.1.1
@Pseudo
@Mixin(targets="pvp.joker.ability.SkillActions",remap=false)
abstract class HolyBellJokerActionsMixin {
    @Inject(method="execute",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, String action, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// spiderman 1.2.1
@Pseudo
@Mixin(targets="pvp.spiderman.ability.SkillActions",remap=false)
abstract class HolyBellSpiderActionsMixin {
    @Inject(method="execute",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, String action, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// joker 1.1.1
@Pseudo
@Mixin(targets="pvp.joker.domain.DomainManager",remap=false)
abstract class HolyBellJokerDomainMixin {
    @Inject(method="activate",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// spiderman 1.2.1
@Pseudo
@Mixin(targets="pvp.spiderman.domain.DomainManager",remap=false)
abstract class HolyBellSpiderDomainMixin {
    @Inject(method="activate",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// taotie 1.1.0
@Pseudo
@Mixin(targets="pvp.taotie.TaotieManager",remap=false)
abstract class HolyBellTaotieMorphMixin {
    @Inject(method="activate",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, ItemStack device, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="setDevourHolding",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, boolean down, CallbackInfo ci){if(down&&HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// taotie 1.1.0
@Pseudo
@Mixin(targets="pvp.taotie.TaotieSkills",remap=false)
abstract class HolyBellTaotieCastMixin {
    @Inject(method="cast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// taotie 1.1.0
@Pseudo
@Mixin(targets="pvp.taotie.ClawSkills",remap=false)
abstract class HolyBellClawMixin {
    @Inject(method="tryCast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="tickPlayer",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){HolyBellSkillState.cancelTaotie(p);ci.cancel();}}
}

// witherstorm 1.0.0
@Pseudo
@Mixin(targets="pvp.witherstorm.WitherStormManager",remap=false)
abstract class HolyBellWitherMorphMixin {
    @Inject(method="toggle",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, ItemStack device, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)&&!HolyBellSkillState.transformed(p,"witherstorm")){ci.cancel();}}
}

// witherstorm 1.0.0
@Pseudo
@Mixin(targets="pvp.witherstorm.StormSkills",remap=false)
abstract class HolyBellWitherCastMixin {
    @Inject(method="cast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// EclipseKing: exact audited ABIs in KingCompatibility.
@Pseudo
@Mixin(targets="pvp.eclipseking.Halberd",remap=false)
abstract class HolyBellKingHalberdMixin {
    // Server validated session & sequence upstream. Do not acknowledge a suppressed skill as queued or accepted.
    @Inject(method="cast",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private static void aurelia$cast(ServerPlayer p,@Coerce Object move,@Coerce Object regalia,int op,boolean buffer,CallbackInfo ci){
        if(HolyBell.blocksActiveSkill(p)){HolyBellSkillState.denyKingIntent(p,move,op);ci.cancel();}
    }
    // This is the paid shield counter, not an ordinary attack, raising a guard, blocking an impact or lowering it.
    @Inject(method="input",at=@At(value="INVOKE",target="Lpvp/eclipseking/Regalia;begin(Lpvp/eclipseking/Regalia$Skill;)Z"),cancellable=true,require=1,remap=false)
    private static void aurelia$counter(ServerPlayer p,UUID session,int sequence,int op,CallbackInfo ci){if(HolyBell.blocksActiveSkill(p))ci.cancel();}
    @Inject(method="update",at=@At("HEAD"),require=1,remap=false)
    private static void aurelia$pending(ServerPlayer p,@Coerce Object regalia,CallbackInfo ci){
        if(HolyBell.blocksActiveSkill(p))HolyBellSkillState.cancelKingHalberd(p);
    }
}

@Pseudo
@Mixin(targets="pvp.eclipseking.RoyalSkills",remap=false)
abstract class HolyBellKingCastMixin {
    @Inject(method="input",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="update",at=@At("HEAD"),cancellable=false,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, @Coerce Object regalia, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){HolyBellSkillState.cancelKing(p);}}
}

// EclipseKing: exact audited ABIs in KingCompatibility.
@Pseudo
@Mixin(targets="pvp.eclipseking.Crowning",remap=false)
abstract class HolyBellKingCrownMixin {
    @Inject(method="eligible",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, CallbackInfoReturnable<String> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue("白夜圣钟 · 禁术领域");}}
}

// EclipseKing: exact audited ABIs in KingCompatibility.
@Pseudo
@Mixin(targets="pvp.eclipseking.Transformation",remap=false)
abstract class HolyBellKingTransformMixin {
    @Inject(method="begin",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, InteractionHand hand, boolean consume, CallbackInfoReturnable<String> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue("白夜圣钟 · 禁术领域");}}
    @Inject(method="equip",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, InteractionHand hand, boolean consume, UUID round, int opponents, CallbackInfoReturnable<String> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue("白夜圣钟 · 禁术领域");}}
}

// lumenstaff 1.3.1
@Pseudo
@Mixin(targets="pvp.lumenstaff.Spells",remap=false)
abstract class HolyBellLumenMixin {
    @Inject(method="cast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
    @Inject(method="hold",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, boolean down, CallbackInfo ci){if(down&&HolyBell.blocksActiveSkill(p)){HolyBellSkillState.cancelLumen(p);ci.cancel();}}
    @Inject(method="beam",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny2(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){HolyBellSkillState.cancelLumen(p);ci.cancel();}}
}

// guandao 1.3.2
@Pseudo
@Mixin(targets="pvp.guandao.Magic",remap=false)
abstract class HolyBellGuandaoMixin {
    @Inject(method="cast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
}

// eastaff 2.1.0
@Pseudo
@Mixin(targets="pvp.eastaff.Magic",remap=false)
abstract class HolyBellEaMixin {
    @Inject(method="cast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
    @Inject(method="resolveCast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){HolyBellSkillState.cancelEa(p);ci.cancel();}}
}

// excalibur 1.3.0
@Pseudo
@Mixin(targets="pvp.excalibur.Magic",remap=false)
abstract class HolyBellSaberMixin {
    @Inject(method="cast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
    @Inject(method="releaseInput",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){HolyBellSkillState.cancelSaber(p);ci.cancel();}}
}

// thegaze 1.2.0
@Pseudo
@Mixin(targets="abyss.GazeSkills",remap=false)
abstract class HolyBellGazeMixin {
    @Inject(method="cast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// thegaze 1.2.0
@Pseudo
@Mixin(targets="abyss.Gaze",remap=false)
abstract class HolyBellGazeReleaseMixin {
    @Inject(method="release",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// crescentbow 3.0.0
@Pseudo
@Mixin(targets="pvp.crescentbow.CrescentEngine",remap=false)
abstract class HolyBellCrescentMixin {
    @Inject(method="onSkillPacket",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, byte slot, byte forward, byte strafe, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// starbolt 1.0.0
@Pseudo
@Mixin(targets="pvp.starbolt.StarboltEngine",remap=false)
abstract class HolyBellStarboltMixin {
    @Inject(method="onSkillPacket",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, byte slot, byte forward, byte strafe, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// alexweapon 1.0.0
@Pseudo
@Mixin(targets="com.alexweapon.skill.SkillExecutor",remap=false)
abstract class HolyBellAlexMixin {
    @Inject(method="lambda$executeSkill1$2",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$delay1(List<?> victims,ServerPlayer p,Vec3 origin,CallbackInfo ci){if(HolyBell.blocksActiveSkill(p))ci.cancel();}
    @Inject(method="lambda$executeSkill2$4",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$delay2(List<?> victims,ServerPlayer p,ServerLevel level,CallbackInfo ci){if(HolyBell.blocksActiveSkill(p))ci.cancel();}
    @Inject(method="tryCastSkill",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
}

// swordmagic 1.4.0
@Pseudo
@Mixin(targets="swordmagic.C2SUseWeaponSkillPacket",remap=false)
abstract class HolyBellLandaoMixin {
    @Inject(method="handle",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void aurelia$deny0(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// arcanegrapple 1.2.0
@Pseudo
@Mixin(targets="arcane.Grapples",remap=false)
abstract class HolyBellArcaneMixin {
    @Inject(method="handleRightClick",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){HolyBellSkillState.cancelArcane(p);ci.cancel();}}
    @Inject(method="updateSteer",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, float forward, float strafe, boolean jump, CallbackInfo ci){if(HolyBell.blocksActiveSkill(p)){ci.cancel();}}
}

// infinitygauntlet 1.0.0
@Pseudo
@Mixin(targets="pvp.infinitygauntlet.Snap",remap=false)
abstract class HolyBellInfinitySnapMixin {
    @Inject(method="use",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
}

// infinitygauntlet 1.0.0
@Pseudo
@Mixin(targets="pvp.infinitygauntlet.Effects",remap=false)
abstract class HolyBellInfinityStoneMixin {
    @Inject(method="cast",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, @Coerce Object stone, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
}

// banquet67 2.1.0
@Pseudo
@Mixin(targets="pvp.banquet67.domain.DomainManager",remap=false)
abstract class HolyBellBanquetMixin {
    @Inject(method="activate(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;DLjava/util/Collection;)Z",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerLevel level, Vec3 center, double radius, Collection<ServerPlayer> casters, CallbackInfoReturnable<Boolean> ci){if(HolyBellSkillState.anyBlocked(casters)){ci.setReturnValue(false);}}
    @Inject(method="activate(Lnet/minecraft/server/level/ServerLevel;Ljava/util/List;DLjava/util/Collection;)Z",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerLevel level, List<Vec3> center, double radius, Collection<ServerPlayer> casters, CallbackInfoReturnable<Boolean> ci){if(HolyBellSkillState.anyBlocked(casters)){ci.setReturnValue(false);}}
}

// pvpbattle self
@Pseudo
@Mixin(targets="pvp.pvpbattle.BattleScrolls",remap=false)
abstract class HolyBellScrollMixin {
    @Inject(method="teleport",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, ItemStack stack, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
    @Inject(method="open",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, InteractionHand hand, ItemStack stack, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
    @Inject(method="confirm",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny2(ServerPlayer p, UUID nonce, UUID target, CallbackInfoReturnable<Integer> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(0);}}
}

// pvpbattle self
@Pseudo
@Mixin(targets="pvp.pvpbattle.CombatScrolls",remap=false)
abstract class HolyBellCombatScrollMixin {
    @Inject(method="bind",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, ServerPlayer target, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
    @Inject(method="demon",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny1(ServerPlayer p, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
}

// pvpbattle self
@Pseudo
@Mixin(targets="pvp.pvpbattle.SwapScroll",remap=false)
abstract class HolyBellSwapMixin {
    @Inject(method="executeFromPacket",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int mode, InteractionHand hand, UUID target, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
}

// qinggong 1.1.0
@Pseudo
@Mixin(targets="pvp.Qinggong",remap=false)
abstract class HolyBellQinggongMixin {
    @Inject(method="tryStartGroundJump",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$enhancedGround(ServerPlayer p,CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p))ci.setReturnValue(false);}
    @Inject(method="trySpendExtraJump",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$deny0(ServerPlayer p, int slot, CallbackInfoReturnable<Boolean> ci){if(HolyBell.blocksActiveSkill(p)){ci.setReturnValue(false);}}
}


@Pseudo
@Mixin(targets="starbroom.BroomItem",remap=false)
abstract class HolyBellBroomMixin {
    @Inject(method={"use","m_7203_"},at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void aurelia$start(Level level,Player user,InteractionHand hand,CallbackInfoReturnable<InteractionResultHolder<ItemStack>> ci){
        if(user instanceof ServerPlayer p&&HolyBell.blocksActiveSkill(p))ci.setReturnValue(InteractionResultHolder.fail(p.getItemInHand(hand)));
    }
    @Inject(method={"finishUsingItem","m_5922_"},at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void aurelia$finish(ItemStack stack,Level level,LivingEntity user,CallbackInfoReturnable<ItemStack> ci){
        if(user instanceof ServerPlayer p&&HolyBell.blocksActiveSkill(p))ci.setReturnValue(stack);
    }
}


@Pseudo
@Mixin(targets="pvp.captainamerica.ability.ShieldSkills",remap=false)
abstract class HolyBellCaptainShieldMixin {
    @Inject(method="execute",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void aurelia$shieldAbility(ServerPlayer p,int slot,CallbackInfo ci){if(HolyBell.blocksActiveSkill(p))ci.cancel();}
}


/** Native Epic Fight weapon innates/identity/mover have their own C2S path. */
@Pseudo
@Mixin(targets="yesman.epicfight.skill.SkillContainer",remap=false)
abstract class HolyBellEpicInnateMixin {
    @Inject(method={"requestCasting","requestHold"},at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void aurelia$activeSlot(@Coerce Object serverPatch,FriendlyByteBuf data,CallbackInfoReturnable<Boolean> ci){
        if(HolyBellSkillState.blocksEpicSkill(this,serverPatch))ci.setReturnValue(false);
    }
}
