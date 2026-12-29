package pvp.hud.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.client.gameplay.ClientAmmoCount;
import com.tacz.guns.client.resource.pojo.display.gun.AmmoCountStyle;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import com.tacz.guns.util.AttachmentDataUtils;

final class ShootingCard {
    record Readout(ResourceLocation silhouette,String rounds,String reserve,String mode,boolean warning) {}
    private static Object lastPlayer; private static ItemStack lastStack; private static int lastTick;
    private static Readout cached;
    static Readout read(Minecraft mc){
        if(mc.player==null || !ModList.get().isLoaded("tacz"))return null;
        var p=mc.player;var stack=p.getMainHandItem();
        if(lastPlayer!=p||lastStack!=stack||lastTick!=p.tickCount){
            lastPlayer=p;lastStack=stack;lastTick=p.tickCount;
            try {cached=Access.read(mc,stack);}catch(LinkageError | RuntimeException e){cached=null;}
        }
        return cached;
    }
    // Lazy inner class keeps TaCZ optional. No mutations, input listeners or packets.
    private static final class Access{
        static Readout read(Minecraft mc,ItemStack s){
            if(!(s.getItem() instanceof IGun g)||!RenderConfig.GUN_HUD_ENABLE.get())return null;
            var index=TimelessAPI.getClientGunIndex(g.getGunId(s)).orElse(null);
            var display=TimelessAPI.getGunDisplay(s).orElse(null);
            if(index==null||display==null||index.getGunData()==null)return null;
            var data=index.getGunData(); int reserve=Math.max(0,ClientAmmoCount.getCached(mc.player,s,g));
            boolean feed=g.useInventoryAmmo(s);
            int current=Math.max(0,(feed?reserve:g.getCurrentAmmoCount(s))+(g.hasBulletInBarrel(s)&&data.getBolt()!=Bolt.OPEN_BOLT?1:0));
            int cap=Math.max(1,AttachmentDataUtils.getAmmoCountWithAttachment(s,data));
            String rounds=display.getAmmoCountStyle()==AmmoCountStyle.PERCENT?Math.round(100f*current/cap)+"%":Integer.toString(current);
            String spare=feed?"":data.getReloadData().isInfinite()?"∞":Integer.toString(reserve);
            String mode=switch(IGun.getMainHandFireMode(mc.player).name()){case "AUTO"->"连发";case "BURST"->"点射";case "SEMI"->"单发";default->"待机";};
            boolean hot=data.hasHeatData() && g.isOverheatLocked(s);
            return new Readout(current==0&&display.getHudEmptyTexture()!=null?display.getHudEmptyTexture():display.getHUDTexture(),rounds,spare,hot?"过热":mode,current==0||hot);
        }
    }
    static void draw(GuiGraphics g,Minecraft mc,Readout r,int x,int y){
        final int accent=0xFF82BAB8;
        BattlePanel.frame(g,x,y,83,34,0xFF638E90,accent);
        var f=mc.font;
        g.fill(x+2,y+2,x+81,y+32,0xFF17272C);
        if(r.silhouette!=null) g.blit(r.silhouette,x+4,y+3,35,14,0,0,64,32,64,32);
        g.drawString(f,r.mode,x+5,y+20,r.warning?0xFFFF9D85:accent,false);
        int end=x+78;String number=r.rounds;
        g.drawString(f,number,end-f.width(number),y+5,r.warning?0xFFFF9D85:0xFFFFF1CF,false);
        g.fill(x+42,y+16,end,y+17,0xFF476267);
        if(!r.reserve.isEmpty())g.drawString(f,"/ "+r.reserve,end-f.width("/ "+r.reserve),y+20,0xFFAAC0C1,false);
    }
    static boolean nativeOverlay(Object overlay){return overlay!=null && overlay.getClass().getName().equals("com.tacz.guns.client.gui.overlay.GunHudOverlay");}
    static void reset(){lastPlayer=null;lastStack=null;cached=null;}
}
