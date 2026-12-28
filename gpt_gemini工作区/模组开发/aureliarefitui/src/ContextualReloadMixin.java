package net.aurelia.refit.mixins;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.GunInputHandler;
import com.tacz.guns.client.input.ReloadKey;
import com.tacz.guns.util.InputExtraCheck;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Share the player's vanilla swap key; never register a second conflicting shortcut. */
@Mixin(value=GunInputHandler.class, remap=false)
public abstract class ContextualReloadMixin {
    @Inject(method="onKeyPress", at=@At("HEAD"))
    private static void aurelia$key(InputEvent.Key e, CallbackInfo ci) {
        aurelia$route(InputConstants.m_84827_(e.getKey(),e.getScanCode()),e.getAction());
    }

    @Inject(method="onMousePress", at=@At("HEAD"))
    private static void aurelia$mouse(InputEvent.MouseButton.Post e, CallbackInfo ci) {
        aurelia$route(InputConstants.Type.MOUSE.m_84895_(e.getButton()),e.getAction());
    }

    @Unique
    private static void aurelia$route(InputConstants.Key pressed, int action) {
        if (action==0 || !InputExtraCheck.isInGame()) return;
        Minecraft mc=Minecraft.m_91087_();
        if (mc.f_91074_==null || mc.f_91074_.m_5833_() || !(mc.f_91074_.m_21205_().m_41720_() instanceof IGun)) return;
        KeyMapping swap=mc.f_91066_.f_92093_;
        if (!swap.isActiveAndMatches(pressed) || !swap.m_90859_()) return;
        // The Forge input event follows vanilla's key queueing. Take just this click.
        // On OS repeat suppress swap, but trigger only on the initial press.
        // If the native binding was also moved here, let TaCZ handle it exactly once.
        if (action==1 && !ReloadKey.RELOAD_KEY.isActiveAndMatches(pressed)) ReloadKey.onReloadPress();
    }
}
