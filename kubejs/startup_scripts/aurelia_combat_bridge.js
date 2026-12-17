// Minecraft 1.20.1 / KubeJS 2001: ForgeEvents exists only in the startup realm.
// Resolve the server callback at event time so server data reloads do not multiply listeners.
(function () {
    function forward(eventName, callbackName) {
        ForgeEvents.onEvent(eventName, function (event) {
            var fn = global[callbackName];
            if (typeof fn === 'function') fn(event);
        });
    }
    forward('net.minecraftforge.event.entity.living.LivingEntityUseItemEvent$Finish', 'aureliaOnStaffFinished');
    forward('net.minecraftforge.event.entity.living.MobEffectEvent$Added', 'aureliaOnMarkedEffect');
    forward('net.minecraftforge.event.entity.living.LivingHurtEvent', 'aureliaOnWeaponHurt');
    forward('net.minecraftforge.event.entity.living.LivingDamageEvent', 'aureliaOnSignatureDamage');
    forward('net.minecraftforge.event.entity.player.PlayerEvent$PlayerChangedDimensionEvent', 'aureliaSignatureDimension');
})();
