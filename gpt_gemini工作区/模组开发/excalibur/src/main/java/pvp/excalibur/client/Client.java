package pvp.excalibur.client;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.*;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import pvp.excalibur.*;

@Mod.EventBusSubscriber(modid=Saber.ID,value=Dist.CLIENT)
public final class Client {
    private Client(){}
    static final String[] NAMES={"wind","avalon","light"};
    static final int[] cds=new int[3],total=new int[3];
    static boolean charging;
    static long chargeWaveId;
    static int chargeTicks,chargeMax=60,chargeBaseRange=42,chargeBaseDuration=40;
    static float chargeBaseRadius=6.0f;

    static boolean usable(){var m=Minecraft.getInstance();return m.level!=null&&m.screen==null&&m.isWindowActive()&&!m.isPaused()&&Saber.holding(m.player)&&!m.player.isUsingItem();}
    private static final IKeyConflictContext CTX=new IKeyConflictContext(){
        public boolean isActive(){return usable();}
        public boolean conflicts(IKeyConflictContext o){return o==this;}
    };
    static final KeyMapping[] KEYS=new KeyMapping[3];
    static final ResourceLocation[] ICONS=new ResourceLocation[3];
    static{int[] codes={GLFW.GLFW_KEY_Z,GLFW.GLFW_KEY_X,GLFW.GLFW_KEY_C};for(int i=0;i<3;i++){
        KEYS[i]=new KeyMapping("key.excalibur."+NAMES[i],CTX,InputConstants.Type.KEYSYM,codes[i],"key.categories.excalibur");
        ICONS[i]=new ResourceLocation("excalibur","textures/gui/"+NAMES[i]+".png");
    }}
    @Mod.EventBusSubscriber(modid=Saber.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Reg{
        @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e){e.register(ExcaliburFx.SHEATH);}
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){for(var k:KEYS)e.register(k);}
        @SubscribeEvent public static void hud(RegisterGuiOverlaysEvent e){e.registerAboveAll("saber_skills",(gui,g,pt,w,h)->draw(g,pt,w,h));}
    }
    static void press(InputConstants.Key k,int action){
        if(action==GLFW.GLFW_RELEASE){
            if(charging&&!KEYS[2].isUnbound()&&KEYS[2].getKey().equals(k)){
                charging=false;
                Net.BUS.sendToServer(new Net.Release(3));
            }
            return;
        }
        if(action!=GLFW.GLFW_PRESS||!usable())return;
        for(int i=0;i<3;i++)if(!KEYS[i].isUnbound()&&KEYS[i].getKey().equals(k)&&KEYS[i].getKeyModifier().isActive(CTX)){
            Net.BUS.sendToServer(new Net.Press(i+1));break;
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void key(InputEvent.Key e){press(InputConstants.getKey(e.getKey(),e.getScanCode()),e.getAction());}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void mouse(InputEvent.MouseButton.Pre e){if(e.getButton()>=0)press(InputConstants.Type.MOUSE.getOrCreate(e.getButton()),e.getAction());}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase==TickEvent.Phase.START){ExcaliburFx.tick();return;}
        for(var k:KEYS)while(k.consumeClick()){}
        var mc=Minecraft.getInstance();
        if(!mc.isPaused()){
            for(int i=0;i<3;i++)if(cds[i]>0)cds[i]--;
            if(shake>0)shake--;
            if(charging){
                if(mc.player==null||!Saber.holding(mc.player)||mc.screen!=null){
                    charging=false;
                    Net.BUS.sendToServer(new Net.Release(3));
                }else if(chargeTicks<chargeMax){
                    chargeTicks++;
                }
            }
        }
    }
    @SubscribeEvent public static void departed(net.minecraftforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide() && e.getEntity() instanceof net.minecraft.world.entity.player.Player)
            ExcaliburFx.depart(e.getEntity().getId());
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){
        ExcaliburFx.clear();java.util.Arrays.fill(cds,0);shake=0;charging=false;chargeTicks=0;
    }
    @SubscribeEvent public static void tip(ItemTooltipEvent e){
        if(!e.getItemStack().is(Saber.SWORD.get()))return;
        var tip=e.getToolTip();
        tip.add(Component.literal("§e✦ §6§l传奇圣剑 · 誓约胜利之剑 §e✦"));
        tip.add(Component.literal("§7§o「汇聚星辰之光，斩断一切虚妄的王者之剑」"));
        tip.add(Component.literal("§8──────────────────────────"));
        tip.add(Component.literal("§b[").append(KEYS[0].getTranslatedKeyMessage()).append("] §f§l风王铁槌 §8｜ §7冷却 §f3.2s §8｜ §7伤害 §c21"));
        tip.add(Component.literal("  §7▸ 挥出 §b15 格 / 100° §7扇形狂风剑气，造成穿透魔法伤害"));
        tip.add(Component.literal("§9[").append(KEYS[1].getTranslatedKeyMessage()).append("] §f§l阿瓦隆 §8｜ §7空挡冷却 §f7.0s §8｜ §7反伤 §c12"));
        tip.add(Component.literal("  §7▸ 开启 §e0.7s §7绝对招架，成功格挡立刻§a重置冷却"));
        tip.add(Component.literal("  §7▸ §b6 格内 §7展开圣鞘结界反击、击退并震慑攻击者"));
        tip.add(Component.literal("§6[").append(KEYS[2].getTranslatedKeyMessage()).append("] §f§l誓约光波 §e(三段蓄力) §8｜ §7冷却 §f18.0s §8｜ §7伤害 §c36"));
        tip.add(Component.literal("  §7▸ §e按住蓄力§7（最高 §f3.0s / 3 段§7），松手或满条自动释放"));
        tip.add(Component.literal("  §7▸ 直接释放：半径 §f6 格 §7｜ 长度 §f42 格 §7｜ 持续 §f2.0s"));
        tip.add(Component.literal("  §7▸ 每蓄力 1 段(1s)：§e+3 格半径 §7/ §e+21 格长度 §7/ §e+2.0s 持续"));
        tip.add(Component.literal("  §7▸ 3 段满蓄：§6半径 15 格(直径30格) §7｜ §6105 格 §7｜ §68.0s"));
        tip.add(Component.literal("  §8▸ 持续期间撞入光柱的敌人均受一次伤害；蓄力时切手将取消"));
    }
    public static void receive(Object p){
        if(p instanceof Net.Fx fx){
            ExcaliburFx.receive(fx);
            var me=Minecraft.getInstance().player;
            if(me!=null&&fx.casterId()==me.getId()){
                if(fx instanceof Net.FxLightCharge c){
                    charging=true;chargeWaveId=c.waveId();chargeTicks=0;
                    chargeMax=c.maxChargeTicks();chargeBaseRange=c.baseRange();
                    chargeBaseRadius=c.baseRadius();chargeBaseDuration=c.baseDuration();
                }else if(fx instanceof Net.FxLightCancel c){
                    if(c.waveId()==chargeWaveId){charging=false;chargeTicks=0;}
                }else if(fx instanceof Net.FxLightRelease r){
                    if(r.waveId()==chargeWaveId){charging=false;chargeTicks=0;}
                    kick(11+r.stage()*3,1.8f+r.stage()*.65f);
                }else if(fx instanceof Net.FxRiposte r&&r.countered()){
                    kick(5,1.0f);
                }
            }
        }else if(p instanceof Net.Hud h){cds[0]=h.z();cds[1]=h.x();cds[2]=h.c();total[0]=h.za();total[1]=h.xa();total[2]=h.ca();}
        else if(p instanceof Net.Shake s)kick(Math.min(6,s.ticks()),1.2f);
        else if(p instanceof Net.Motion motion){
            var level=Minecraft.getInstance().level;
            if(level!=null && level.getEntity(motion.entityId()) instanceof net.minecraft.world.entity.player.Player entity
                && Float.isFinite(motion.yaw())&&Math.abs(motion.yaw())<=1e9&&Float.isFinite(motion.pitch())&&Math.abs(motion.pitch())<=90&&motion.charge()>=1
                &&motion.charge()<=60&&motion.phase()<=2)Motions.receiveAim(entity,motion);
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){ExcaliburFx.render(e);}
    static int shake,shakeMax=6;
    static float shakeAmp=1.2f;
    static void kick(int ticks,float amp){shake=Math.max(shake,ticks);shakeMax=Math.max(1,shake);shakeAmp=Math.max(shakeAmp,amp);}
    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e){
        if(shake<=0){shakeAmp=1.2f;return;}
        float t=shake-(float)e.getPartialTick();
        e.setRoll(e.getRoll()+(float)(shakeAmp*Math.sin(t*2.9)*Math.max(0,t)/Math.max(1,shakeMax)));
    }
    private static void draw(GuiGraphics g,float pt,int w,int h){
        var m=Minecraft.getInstance();if(m.options.hideGui||m.screen!=null||!Saber.holding(m.player))return;
        int y=h-66;for(int i=0;i<3;i++){int x=w-90+i*29;g.fill(x-2,y-2,x+25,y+25,0xde211525);g.fill(x-1,y-1,x+24,y+24,0xffd9a151);g.fill(x,y,x+23,y+23,0xff251d2a);
            g.blit(ICONS[i],x,y,23,23,0f,0f,32,32,32,32);
            if(cds[i]>0){int z=(int)Math.ceil(23.0*cds[i]/Math.max(1,total[i]));g.fill(x,y+23-z,x+23,y+23,0xbf180c20);g.drawCenteredString(m.font,Integer.toString((cds[i]+19)/20),x+12,y+8,0xfffff2ca);}
            var k=KEYS[i].getTranslatedKeyMessage();float sc=Math.min(1f,26f/Math.max(1,m.font.width(k)));var pos=g.pose();pos.pushPose();pos.translate(x+12,y+25,0);pos.scale(sc,sc,1);g.drawCenteredString(m.font,k,0,0,0xffffe7ad);pos.popPose();
        }
        if(charging){
            drawChargeBar(g,m,pt,w,h);
        }
    }
    private static void drawChargeBar(GuiGraphics g,Minecraft m,float pt,int w,int h){
        double smoothTicks=Math.min(chargeMax,chargeTicks+(m.isPaused()?0:pt));
        double totalProg=smoothTicks/Math.max(1.0,chargeMax);
        int stage=Math.min(3,(int)(smoothTicks/20.0));
        int segW=44, gap=3, barH=8;
        int totalW=segW*3+gap*2;
        int bx=(w-totalW)/2, by=h/2+20;

        // Outer royal frame
        g.fill(bx-3,by-3,bx+totalW+3,by+barH+3,0xd8120c18);
        int borderCol=stage>=3?0xfffff4b8:(stage==2?0xffffd866:0xffd9a151);
        g.fill(bx-2,by-2,bx+totalW+2,by-1,borderCol);
        g.fill(bx-2,by+barH+1,bx+totalW+2,by+barH+2,borderCol);
        g.fill(bx-2,by-1,bx-1,by+barH+1,borderCol);
        g.fill(bx+totalW+1,by-1,bx+totalW+2,by+barH+1,borderCol);

        int[] segColors={0xffffb830,0xffffd859,0xfffff3a8};
        int[] segBright={0xffffe07a,0xfffff2a6,0xffffffff};
        for(int s=0;s<3;s++){
            int sx=bx+s*(segW+gap);
            g.fill(sx,by,sx+segW,by+barH,0xcc241b2c);
            double local=Math.max(0,Math.min(1,totalProg*3.0-s));
            if(local>0){
                int fw=(int)Math.round(segW*local);
                boolean full=local>=0.999;
                g.fill(sx,by,sx+fw,by+barH,full?segBright[s]:segColors[s]);
                g.fill(sx,by,sx+fw,by+2,0x88ffffff);
            }
        }

        // Stage header & live stats preview
        String tierLabel=switch(stage){
            case 1 -> "§e誓约蓄力 §6§l[ I 段 ]";
            case 2 -> "§6誓约蓄力 §e§l[ II 段 ]";
            case 3 -> "§f§l✦ 誓约满蓄 [ III 段 ] ✦";
            default -> "§7誓约蓄力 §f[ 基础 ]";
        };
        int rad=(int)Math.round(chargeBaseRadius+3.0*stage);
        int rng=(int)Math.round(chargeBaseRange*(1.0+0.5*stage));
        double durSec=(chargeBaseDuration*(1+stage))/20.0;
        String stats=String.format("§7半径 §e%d格 §8| §7长度 §e%d格 §8| §7持续 §e%.1fs",rad,rng,durSec);
        g.drawCenteredString(m.font,tierLabel,w/2,by-13,0xffffe7ad);
        var pos=g.pose();
        pos.pushPose();
        pos.translate(w/2.0f,by+barH+5,0);
        pos.scale(0.82f,0.82f,1f);
        g.drawCenteredString(m.font,stats,0,0,0xffd6ccbf);
        pos.popPose();
    }
}
