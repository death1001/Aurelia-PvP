package pvp.starbolt.client;

import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import pvp.starbolt.CrossbowHand;
import pvp.starbolt.StarboltMod;
import pvp.starbolt.StarboltNet;

/** Bottom-right 3-slot skill HUD + 6-pip energy magazine bar (matches Aurelia unified HUD layout). */
public final class StarboltHud {
    private static final ResourceLocation[] ICONS = Arrays.stream(StarboltKeys.NAMES)
        .map(n -> new ResourceLocation(StarboltMod.ID, "textures/gui/" + n + ".png"))
        .toArray(ResourceLocation[]::new);

    private static int ammo = 6;
    private static int maxAmmo = 6;
    private static int rechargeRem = 0;
    private static int rechargeTotal = 16;
    private static int heavyRem = 0;
    private static int heavyTotal = 50;
    private static final int[] skillRem = new int[3];
    private static final int[] skillTotal = {160, 220, 320};
    private static int overdriveRem = 0;
    private static int overdriveTotal = 90;

    private StarboltHud() {}
    static boolean gold(){return overdriveRem>0;}
    static int rounds(){return ammo;}

    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=StarboltMod.ID, value=net.minecraftforge.api.distmarker.Dist.CLIENT,
        bus=net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModelSetup {
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
            event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(
                StarboltMod.STARBOLT_CROSSBOW.get(), new ResourceLocation(StarboltMod.ID, "overdrive"),
                (stack, level, entity, seed) -> entity != null && entity == Minecraft.getInstance().player && overdriveRem > 0 ? 1f : 0f));
        }
    }

    public static void receive(StarboltNet.S2CHudPacket p) {
        ammo = p.ammo();
        maxAmmo = Math.max(1, p.maxAmmo());
        rechargeRem = p.rechargeRem();
        rechargeTotal = Math.max(1, p.rechargeTotal());
        heavyRem = p.heavyRem();
        heavyTotal = Math.max(1, p.heavyTotal());
        skillRem[0] = p.cd1();
        skillRem[1] = p.cd2();
        skillRem[2] = p.cd3();
        skillTotal[0] = Math.max(1, p.max1());
        skillTotal[1] = Math.max(1, p.max2());
        skillTotal[2] = Math.max(1, p.max3());
        overdriveRem = p.overdriveRem();
        overdriveTotal = Math.max(1, p.overdriveTotal());
    }

    static void tick() {
        for (int i = 0; i < 3; i++) {
            if (skillRem[i] > 0) skillRem[i]--;
        }
        if (heavyRem > 0) heavyRem--;
        if (rechargeRem > 0) rechargeRem--;
        if (overdriveRem > 0) overdriveRem--;
    }

    static void clear() {
        ammo = 6;
        maxAmmo = 6;
        rechargeRem = 0;
        heavyRem = 0;
        overdriveRem = 0;
        Arrays.fill(skillRem, 0);
    }

    static void draw(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || !CrossbowHand.active(mc.player)) {
            return;
        }

        int baseX = w - 92;
        int baseY = h - 68;
        boolean over = overdriveRem > 0;

        // Magazine bar directly above the 3 skill slots
        int barX = baseX - 2;
        int barW = 86;
        int barY = baseY - 18;
        g.fill(barX, barY, barX + barW, barY + 13, 0xce101a28);
        g.fill(barX, barY, barX + barW, barY + 1, over ? 0xffffd85e : 0xff4df7d4);

        int count = Math.min(12, maxAmmo);
        int gap = 2;
        int innerW = barW - 6;
        int pipW = Math.max(4, (innerW - (count - 1) * gap) / count);
        for (int i = 0; i < count; i++) {
            int px = barX + 3 + i * (pipW + gap);
            int color = i < ammo ? (over ? 0xffffd85e : 0xff4df7d4) : 0xff223146;
            g.fill(px, barY + 4, px + pipW, barY + 8, i < ammo ? (over ? 0xffa66222 : 0xff167686) : 0xff243447);
            g.fill(px + 1, barY + 3, px + pipW - 1, barY + 7, color);
            if (i < ammo) g.fill(px + 2, barY + 4, px + pipW - 2, barY + 5, 0xfff0fff7);
        }

        // Recharge progress strip under pips
        if (ammo < maxAmmo) {
            float prog = 1.0f - (float) rechargeRem / Math.max(1, rechargeTotal);
            int fillW = (int) Math.ceil(innerW * Math.max(0f, Math.min(1f, prog)));
            g.fill(barX + 3, barY + 10, barX + 3 + innerW, barY + 11, 0xff1c2b3d);
            g.fill(barX + 3, barY + 10, barX + 3 + fillW, barY + 11, over ? 0xffffe066 : 0xff7df9ff);
        } else if (heavyRem > 0) {
            float prog = 1.0f - (float) heavyRem / Math.max(1, heavyTotal);
            int fillW = (int) Math.ceil(innerW * Math.max(0f, Math.min(1f, prog)));
            g.fill(barX + 3, barY + 10, barX + 3 + innerW, barY + 11, 0xff2d2438);
            g.fill(barX + 3, barY + 10, barX + 3 + fillW, barY + 11, 0xffffb84d);
        }

        // Unified 3-slot Z / X / C skill HUD
        for (int i = 0; i < 3; i++) {
            int x = baseX + i * 29;
            int y = baseY;
            int rem = skillRem[i];
            int accent = i == 0 ? 0xff4df7d4 : i == 1 ? 0xffba94ff : 0xffffe066;
            int borderColor = rem > 0 && !(i == 2 && over) ? 0xff5a6678 : accent;

            g.fill(x - 2, y - 2, x + 26, y + 26, 0xce101a28);
            g.fill(x - 1, y - 1, x + 25, y + 25, borderColor);
            g.fill(x, y, x + 24, y + 24, 0xff162336);
            g.blit(ICONS[i], x, y, 24, 24, 0f, 0f, 48, 48, 48, 48);

            g.fill(x - 1, y - 1, x + 5, y, accent);
            g.fill(x + 19, y + 24, x + 25, y + 25, accent);
            if (i == 2 && over) {
                g.fill(x, y + 22, x + Math.round(24f * overdriveRem / overdriveTotal), y + 24, accent);
            } else if (rem > 0) {
                int hh = Math.min(24, (int) Math.ceil(24.0 * rem / Math.max(1, skillTotal[i])));
                g.fill(x, y + 24 - hh, x + 24, y + 24, 0xb20d1624);
                g.drawCenteredString(mc.font, Integer.toString((rem + 19) / 20), x + 12, y + 8, 0xffffffff);
            }

            Component key = StarboltKeys.KEYS[i].getTranslatedKeyMessage();
            int kw = Math.max(1, mc.font.width(key));
            var pose = g.pose();
            pose.pushPose();
            pose.translate(x + 12, y + 27, 0);
            float scale = Math.min(1f, 26f / kw);
            pose.scale(scale, scale, 1f);
            g.drawCenteredString(mc.font, key, 0, 0, 0xffd8fff7);
            pose.popPose();
        }
    }
}


