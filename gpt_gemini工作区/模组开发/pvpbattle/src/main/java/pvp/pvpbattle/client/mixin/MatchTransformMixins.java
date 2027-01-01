package pvp.pvpbattle.client.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.MatchSources;

/**
 * Captures only genuine successful item transformations, on the authoritative native
 * entry. No Forge interact guess, no inventory watcher, no per-tick player lookup.
 * Each independent mixin is installed only for the pinned formal optional mod version.
 */

@Pseudo
@Mixin(targets="pvp.thanos.item.ThanosMorphStorage",remap=false)
abstract class MatchThanosTransformMixin {
    @Inject(method="activateFromMorpher(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),require=0,remap=false)
    private static void aurelia$before(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.beginTransformation(p,"thanos",true);}
    @Inject(method="activateFromMorpher(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("RETURN"),require=0,remap=false)
    private static void aurelia$after(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.finishTransformation(p,"thanos");}
}

@Pseudo
@Mixin(targets="pvp.hulk.item.HulkArmor",remap=false)
abstract class MatchHulkTransformMixin {
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),require=0,remap=false)
    private static void aurelia$before(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.beginTransformation(p,"hulk",true);}
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("RETURN"),require=0,remap=false)
    private static void aurelia$after(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.finishTransformation(p,"hulk");}
}

@Pseudo
@Mixin(targets="pvp.ironman.item.IronManArmor",remap=false)
abstract class MatchIronManTransformMixin {
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),require=0,remap=false)
    private static void aurelia$before(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.beginTransformation(p,"ironman",true);}
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("RETURN"),require=0,remap=false)
    private static void aurelia$after(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.finishTransformation(p,"ironman");}
}

@Pseudo
@Mixin(targets="pvp.captainamerica.item.CaptainAmericaArmor",remap=false)
abstract class MatchCaptainAmericaTransformMixin {
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),require=0,remap=false)
    private static void aurelia$before(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.beginTransformation(p,"captainamerica",true);}
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("RETURN"),require=0,remap=false)
    private static void aurelia$after(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.finishTransformation(p,"captainamerica");}
}

@Pseudo
@Mixin(targets="pvp.joker.item.JokerArmor",remap=false)
abstract class MatchJokerTransformMixin {
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),require=0,remap=false)
    private static void aurelia$before(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.beginTransformation(p,"joker",true);}
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("RETURN"),require=0,remap=false)
    private static void aurelia$after(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.finishTransformation(p,"joker");}
}

@Pseudo
@Mixin(targets="pvp.witherstorm.WitherStormManager",remap=false)
abstract class MatchWitherTransformMixin {
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),require=1,remap=false)
    private static void aurelia$before(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.beginTransformation(p,"witherstorm",true);}
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("RETURN"),require=1,remap=false)
    private static void aurelia$after(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.finishTransformation(p,"witherstorm");}
}

@Pseudo
@Mixin(targets="pvp.spiderman.item.SpiderArmor",remap=false)
abstract class MatchSpiderTransformMixin {
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),require=0,remap=false)
    private static void aurelia$before(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.beginTransformation(p,"spiderman",true);}
    @Inject(method="toggle(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("RETURN"),require=0,remap=false)
    private static void aurelia$after(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.finishTransformation(p,"spiderman");}
}

@Pseudo
@Mixin(targets="pvp.taotie.TaotieManager",remap=false)
abstract class MatchTaotieTransformMixin {
    @Inject(method="activate(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),require=0,remap=false)
    private static void aurelia$before(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.beginTransformation(p,"taotie",true);}
    @Inject(method="activate(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",at=@At("RETURN"),require=0,remap=false)
    private static void aurelia$after(ServerPlayer p,ItemStack device,CallbackInfo ci){MatchSources.finishTransformation(p,"taotie");}
}

@Pseudo
@Mixin(targets="pvp.saiyan.ability.SaiyanManager",remap=false)
abstract class MatchSaiyanTransformMixin {
    @Inject(method="commitForm(Lnet/minecraft/server/level/ServerPlayer;Lpvp/saiyan/ability/SaiyanPlayerData;Lpvp/saiyan/SaiyanForm;JZ)V",at=@At("HEAD"),require=0,remap=false)
    private static void aurelia$before(ServerPlayer p,@Coerce Object data,@Coerce Object form,long now,boolean clearRage,CallbackInfo ci){MatchSources.beginTransformation(p,"saiyan",clearRage);}
    @Inject(method="commitForm(Lnet/minecraft/server/level/ServerPlayer;Lpvp/saiyan/ability/SaiyanPlayerData;Lpvp/saiyan/SaiyanForm;JZ)V",at=@At("RETURN"),require=0,remap=false)
    private static void aurelia$after(ServerPlayer p,@Coerce Object data,@Coerce Object form,long now,boolean clearRage,CallbackInfo ci){MatchSources.finishTransformation(p,"saiyan");}
}
