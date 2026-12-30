package abyss;
import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid="thegaze",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class Sigils {
    static final Minecraft mc=Minecraft.getInstance();
    static final int[] cds=new int[3],total={160,240,2400};
    static final ResourceLocation[] ICONS=new ResourceLocation[3];
    static final KeyMapping[] KEYS=new KeyMapping[3];
    private static final IKeyConflictContext CTX=new IKeyConflictContext(){
        public boolean isActive(){return mc.screen==null&&GazeSkills.holding(mc.player);}
        public boolean conflicts(IKeyConflictContext o){return o==this||o==KeyConflictContext.IN_GAME;}
    };
    static {int[] keys={GLFW.GLFW_KEY_Z,GLFW.GLFW_KEY_X,GLFW.GLFW_KEY_C};String[] ids={"z","x","c"};
        for(int i=0;i<3;i++){KEYS[i]=new KeyMapping("key.thegaze."+ids[i],CTX,InputConstants.Type.KEYSYM,keys[i],"key.categories.thegaze");
            ICONS[i]=new ResourceLocation("thegaze","textures/gui/skill_"+ids[i]+".png");}}
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){for(var k:KEYS)e.register(k);}
    @SubscribeEvent public static void overlay(net.minecraftforge.client.event.RegisterGuiOverlaysEvent e){
        e.registerAboveAll("gaze_skills",(gui,g,partial,w,h)->{
            if(mc.player==null||mc.options.hideGui||mc.screen!=null||!GazeSkills.holding(mc.player))return;
            for(int i=0;i<3;i++){int x=w-70+21*i,y=h-47;
                g.fill(x-1,y-1,x+19,y+19,0xba402044);g.blit(ICONS[i],x,y,18,18,0f,0f,32,32,32,32);
                int mask=(18*cds[i]+total[i]-1)/total[i];if(mask>0)g.fill(x,y+18-mask,x+18,y+18,0xad170c22);
                g.drawCenteredString(mc.font,KEYS[i].getTranslatedKeyMessage(),x+9,y+19,0xffe8cff5);
            }
        });
    }
    record Pulse(Vec3 at,int born){}
    static final Map<Integer,Integer> eyes=new LinkedHashMap<>();static final List<Pulse> pulses=new ArrayList<>();
    static final DustParticleOptions LILAC=new DustParticleOptions(new Vector3f(.65f,.24f,1),.75f), CORAL=new DustParticleOptions(new Vector3f(1,.21f,.44f),.85f);
    static int age,locked;
    static void reset(){Arrays.fill(cds,0);eyes.clear();pulses.clear();locked=0;}
    static void sync(GazeSkills.Sync p){cds[0]=p.z();cds[1]=p.x();cds[2]=p.c();}
    static void receive(GazeSkills.Effect e){
        if(mc.level==null||mc.player==null)return;
        if(e.kind()==2){locked=20;return;}
        if(e.kind()==0){eyes.put(e.entity(),age);if(eyes.size()>12)eyes.remove(eyes.keySet().iterator().next());}
        if(e.kind()==1){pulses.add(new Pulse(e.pos(),age));if(pulses.size()>6)pulses.remove(0);}
        var p=e.pos();mc.level.playLocalSound(p.x,p.y+1,p.z,e.kind()==0?SoundEvents.AMETHYST_BLOCK_CHIME:SoundEvents.EVOKER_CAST_SPELL,SoundSource.PLAYERS,.65f,e.kind()==0?1.45f:.72f,false);
    }
    static void point(Vec3 p,boolean hot){mc.level.addParticle(hot?CORAL:LILAC,p.x,p.y,p.z,0,0,0);}
    static void tick(){
        age++;for(int i=0;i<3;i++){if(cds[i]>0)cds[i]--;boolean press=false;while(KEYS[i].consumeClick())press=true;
            if(press&&CTX.isActive())Gaze.NET.sendToServer(new GazeSkills.Press(i));}
        if(locked>0){locked--;mc.player.setSprinting(false);}
        var view=mc.gameRenderer.getMainCamera().getPosition();
        eyes.entrySet().removeIf(en->{var target=mc.level.getEntity(en.getKey());int t=age-en.getValue();if(t>80||target==null||!target.isAlive())return true;
            return false;});
        pulses.removeIf(p->{int t=age-p.born;if(t>17)return true;if(view.distanceToSqr(p.at)>1296)return false;
            double r=1+11*(1-Math.pow(1-Math.min(1,t/14d),2)),y=.14+Math.sin(Math.min(14,t)*Math.PI/14)*.23;
            if(t%3==0)for(int j=0;j<48;j+=4){if(j%12==0)continue;double a=j*Math.PI/24+.12*t/15;
                point(p.at.add(Math.cos(a)*r,y,Math.sin(a)*r),j%6==0);
                if(j%6==0){point(p.at.add(Math.cos(a)*(r-.45),y+.27,Math.sin(a)*(r-.45)),false);}}
            return false;});
    }
}