package net.aurelia.refit;
import net.minecraft.client.Minecraft;
import com.tacz.guns.client.gui.GunRefitScreen;

public final class Gate {
    private Gate() {}
    public static boolean isRefitOpen() {
        return Minecraft.m_91087_().f_91080_ instanceof GunRefitScreen;
    }
}