// 禁用原版 Ctrl+B 复述功能（Narrator）
// 1. 将 GameNarrator 底层 TTS 实例替换为 Narrator.EMPTY，使 isActive() 恒为 false（不朗读、不卡顿、不弹切换提示）
// 2. 强制将 options.narrator 保持为 OFF

var $NarratorMinecraft = Java.loadClass('net.minecraft.client.Minecraft')
var $NarratorStatus = Java.loadClass('net.minecraft.client.NarratorStatus')
var $Narrator = Java.loadClass('com.mojang.text2speech.Narrator')
var $GameNarrator = Java.loadClass('net.minecraft.client.GameNarrator')

var narratorPatched = false
var narratorPatchLogged = false
var narratorTickCounter = 0

function disableNarratorEngine() {
    try {
        var client = $NarratorMinecraft.getInstance()
        if (!client) return

        if (client.options && client.options.narrator().get() != $NarratorStatus.OFF) {
            client.options.narrator().set($NarratorStatus.OFF)
        }

        if (narratorPatched) return
        var gameNarrator = client.getNarrator()
        if (!gameNarrator) return

        var fields = gameNarrator.getClass().getDeclaredFields()
        for (var i = 0; i < fields.length; i++) {
            var field = fields[i]
            if (field.getType().getName() == 'com.mojang.text2speech.Narrator') {
                field.setAccessible(true)
                var current = field.get(gameNarrator)
                if (current && current != $Narrator.EMPTY) {
                    try {
                        current.destroy()
                    } catch (e) {}
                    field.set(gameNarrator, $Narrator.EMPTY)
                }
                narratorPatched = true
                break
            }
        }
    } catch (err) {
        narratorPatched = true
        if (!narratorPatchLogged) {
            narratorPatchLogged = true
            console.warn('[disable_narrator] Failed to patch GameNarrator: ' + err)
        }
    }
}

ClientEvents.loggedIn(function () {
    narratorPatched = false
    disableNarratorEngine()
})

ClientEvents.tick(function () {
    if (!narratorPatched) {
        disableNarratorEngine()
    }
    if (++narratorTickCounter % 20 !== 0) return
    var client = $NarratorMinecraft.getInstance()
    if (client && client.options && client.options.narrator().get() != $NarratorStatus.OFF) {
        client.options.narrator().set($NarratorStatus.OFF)
    }
})
