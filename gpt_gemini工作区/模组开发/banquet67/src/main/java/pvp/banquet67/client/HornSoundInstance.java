package pvp.banquet67.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import pvp.banquet67.Banquet67Mod;

/**
 * 折磨状态循环播放的 67 喇叭音效实例：离开领域或解除折磨时立刻停止。
 */
public class HornSoundInstance extends AbstractTickableSoundInstance {
    public HornSoundInstance() {
        super(Banquet67Mod.SOUND_HORN_67.get(), SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
        this.looping = true;
        this.delay = 0;
        this.volume = 0.38F;
        this.pitch = 1.0F;
        this.relative = true;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isAlive() || !ClientDomainHandler.isTormentActive()) {
            this.stop();
        }
    }
}
