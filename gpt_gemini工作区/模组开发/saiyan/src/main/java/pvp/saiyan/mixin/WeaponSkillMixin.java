package pvp.saiyan.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pvp.saiyan.ability.SaiyanManager;

// 独立技能包可绕过物品 use 和 AttackEntityEvent，需在各武器的技能入口检查。
@Pseudo
@Mixin(targets = {"pvp.crescentbow.BowHand", "pvp.starbolt.CrossbowHand"}, remap = false)
abstract class WeaponSkillMixin {
    @Inject(method = "active", at = @At("HEAD"), cancellable = true, require = 0)
    private static void saiyanBow(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (SaiyanManager.isWeaponLocked(player)) cir.setReturnValue(false);
    }
}

@Pseudo
@Mixin(targets = "com.alexweapon.skill.SkillExecutor", remap = false)
abstract class AxeSkillMixin {
    @Inject(method = "tryCastSkill", at = @At("HEAD"), cancellable = true, require = 0)
    private static void saiyanAxe(ServerPlayer player, int slot, CallbackInfoReturnable<Boolean> cir) {
        if (SaiyanManager.isWeaponLocked(player)) cir.setReturnValue(false);
    }
}

@Pseudo
@Mixin(targets = "swordmagic.C2SUseWeaponSkillPacket", remap = false)
abstract class SwordSkillMixin {
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true, require = 0)
    private void saiyanSword(ServerPlayer player, CallbackInfo ci) {
        if (SaiyanManager.isWeaponLocked(player)) ci.cancel();
    }
}
