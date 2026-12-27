// Minecraft 1.20.1 / KubeJS 2001: ForgeEvents exists only in the startup realm.
// Resolve the server callback at event time so server data reloads do not multiply listeners.
(function () {
    function forward(eventName, callbackName) {
        // One log window per callback so a failing skill cannot flood the server log.
        var nextLog = 0, suppressed = 0;
        ForgeEvents.onEvent(eventName, function (event) {
            var fn = global[callbackName];
            if (typeof fn !== 'function') return;
            try {
                fn(event);
            } catch (err) {
                var now = Date.now();
                if (now < nextLog) {
                    suppressed++;
                    return;
                }
                nextLog = now + 10000;
                console.error('[Aurelia Combat] ' + callbackName + ' (' + eventName + ')' +
                    ' suppressed=' + suppressed + ' ' + String(err) + (err && err.stack ? '\n' + err.stack : ''));
                suppressed = 0;
            }
        });
    }
    forward('net.minecraftforge.event.entity.living.LivingEntityUseItemEvent$Finish', 'aureliaOnStaffFinished');
    forward('net.minecraftforge.event.entity.living.MobEffectEvent$Added', 'aureliaOnMarkedEffect');
    forward('net.minecraftforge.event.entity.living.LivingHurtEvent', 'aureliaOnWeaponHurt');
    forward('net.minecraftforge.event.entity.living.LivingDamageEvent', 'aureliaOnSignatureDamage');
    forward('net.minecraftforge.event.entity.player.PlayerEvent$PlayerChangedDimensionEvent', 'aureliaSignatureDimension');
    forward('net.minecraftforge.event.entity.player.PlayerEvent$PlayerChangedDimensionEvent', 'aureliaEnsureDefaultRollDimension');
})();
