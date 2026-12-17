# The Gaze

```text

build.gradle

generate_assets.py

gradle/wrapper/gradle-wrapper.jar

gradle/wrapper/gradle-wrapper.properties

gradle.properties

gradlew

gradlew.bat

README.md

settings.gradle

src/main/java/abyss/Client.java

src/main/java/abyss/Gaze.java

src/main/java/abyss/S2CGazeEclipsePacket.java

src/main/java/abyss/Sky.java

src/main/resources/assets/thegaze/item_skins/gaze_staff.json

src/main/resources/assets/thegaze/lang/en_us.json

src/main/resources/assets/thegaze/lang/zh_cn.json

src/main/resources/assets/thegaze/models/item/gaze_staff.json

src/main/resources/assets/thegaze/models/item/gaze_staff_held.json

src/main/resources/assets/thegaze/textures/fx/gaze_eye_iris.png

src/main/resources/assets/thegaze/textures/fx/gaze_eyelid.png

src/main/resources/assets/thegaze/textures/fx/gaze_halo.png

src/main/resources/assets/thegaze/textures/fx/gaze_pupil.png

src/main/resources/assets/thegaze/textures/fx/trail.png

src/main/resources/assets/thegaze/textures/item/gaze_staff_3d.png

src/main/resources/assets/thegaze/textures/item/gaze_staff_icon.png

src/main/resources/data/thegaze/capabilities/weapons/gaze_staff.json

src/main/resources/META-INF/mods.toml

src/main/resources/pack.mcmeta

verify.py

```

## build.gradle

```gradle

plugins { id 'net.minecraftforge.gradle' version '6.0.54' }
version = '1.0.0'
group = 'pvp'
java.toolchain.languageVersion = JavaLanguageVersion.of(17)
minecraft { mappings channel: 'official', version: '1.20.1' }
dependencies {
 minecraft 'net.minecraftforge:forge:1.20.1-47.4.10'
}
tasks.withType(JavaCompile).configureEach { options.encoding='UTF-8' }
jar.finalizedBy('reobfJar')


```

## generate_assets.py

```py

"""Generate all The Gaze resources. Python 3.9+, Pillow."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFilter
from math import sin,cos,atan2,hypot,exp,pi
import random,json
random.seed(4710)
root=Path(__file__).resolve().parent/'src/main/resources'
assets=root/'assets/thegaze'
fx=assets/'textures/fx'
items=assets/'textures/item'
for directory in (fx,items):directory.mkdir(parents=True,exist_ok=True)
def write(path,obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
def layer(n=256):
    return Image.new('RGBA',(n,n))
def clamp(x):
    return min(255,max(0,int(x)))
def rgba(*values):return tuple(map(clamp,values))
eye,halo,lid,pupil=[layer() for i in range(4)]
for j in range(256):
    for i in range(256):
        x,y=(i-127.5)/128,(j-127.5)/128
        r=hypot(x,y)
        a=atan2(y,x)
        grain=random.uniform(-1,1)
        edge=(1-x*x)**.74*.74-abs(y)
        d=hypot(x*1.3,y)
        if edge>0:
            shade=min(1,edge*5)*(.94-.54*r)+grain*.055
            color=rgba(108+158*shade,15+237*shade,36+192*shade,edge*5200)
            if d<.575:
                fire=sin(94*a+7*d)+.7*sin(161*a-12*d)+.5*sin(307*a)+grain*.6
                glow=exp(-((d-.24)*9)**2)+.62*exp(-((d-.49)*45)**2)
                color=rgba((169+54*fire+135*glow)*min(1,(.59-d)*15),
                           4+glow*(47+28*fire),20+grain*12+glow*4,255)
                if abs(x)<.031*(1-(y/.39)**2):color=(6,1,8,255)
            eye.putpixel((i,j),color)
        blade=(1-abs(y)**1.55)-abs(x)*1.12
        if blade>0:
            pupil.putpixel((i,j),rgba(3+170*exp(-blade*14),0,8,blade*4200))
        boundary=.777+.21*x*x+.006*sin(56*x)+.003*grain
        h=boundary-y
        if h>=0:
            glint=exp(-h*70)
            lid.putpixel((i,j),rgba(2+glint*193,1+glint*23,5+glint*63,255*min(1,(1-abs(x))*15,(y+1)*6)))
        glow=exp(-r*r*4)*(1+.45*sin(a*17+r*8)+.21*grain)
        ring=sum(exp(-abs(r-k)*190) for k in (.465,.49,.714,.73))
        flare=exp(-abs(y+.02*sin(x*13))*24)*(1-abs(x))
        halo.putpixel((i,j),rgba(118*glow+175*ring+210*flare,9*glow+25*ring,212*glow+52*ring,255*min(1,(1-r)*5)))
veins=layer()
v=ImageDraw.Draw(veins)
for side in (-1,1):
    for k in range(45):
        x=128+side*random.randint(98,127)
        y=random.randint(75,181)
        for n in range(random.randint(6,16)):
            nx,ny=x-side*random.randint(2,6),y+random.randint(-5,5)
            if hypot((nx-128)*1.3,ny-128)<75:break
            v.line((x,y,nx,ny),(124,0,18,random.randint(44,155)))
            if random.random()<.26:v.line((nx,ny,nx-side*6,ny+random.randint(-8,8)),(146,4,22,76))
            x,y=nx,ny
alpha=eye.getchannel('A')
eye=Image.alpha_composite(eye,veins)
eye.putalpha(alpha)
draw=ImageDraw.Draw(eye)
for x,y,s in [(100,92,6),(112,86,2),(155,165,2)]:
    draw.ellipse((x-s,y-s,x+s,y+s),'#ffe3ca')
runes=layer()
draw=ImageDraw.Draw(runes)
def point(a,r):return (128+cos(a)*r,128+sin(a)*r)
for k in range(64):
    a=k*pi/32
    draw.line([point(a,68),point(a+.028,84),point(a+.058,72),point(a+.044,79)],'#ab1648')
    if k%4:continue
    path=[point(a,48)]
    for r in range(51,124,5):
        a+=random.uniform(-.095,.095)
        path.append(point(a,r))
        if random.random()<.37:draw.line([path[-1],point(a+.1,r+7),point(a+.13,r+11)],'#66207b')
    draw.line(path,'#ef2957')
halo=Image.alpha_composite(Image.alpha_composite(halo,runes.filter(ImageFilter.GaussianBlur(3))),runes)
for name,image in [('eye_iris',eye),('pupil',pupil),('halo',halo),('eyelid',lid)]:
    image.save(fx/f'gaze_{name}.png')

icon=layer(32)
d=ImageDraw.Draw(icon)
black='#100919'
gold='#ad6434'
light='#ffe291'
def line(points,c,w=1):d.line(points,c,width=w)
line([(2,29),(21,10)],black,4)
line([(2,29),(21,10)],'#542b68',2)
line([(3,29),(20,12)],'#271833')
for i in range(4,20,4):
    line([(i-2,30-i),(i+1,32-i)],gold,2)
    d.point((i-2,30-i),light)
for flip in (False,True):
    def claw(points,c,w):line([(31-y,31-x) if flip else (x,y) for x,y in points],c,w)
    for c,w in [(black,4),(gold,2),(light,1)]:
        claw([(15,16),(13,10),(14,6),(20,2)],c,w)
        claw([(16,14),(12,14),(9,10)],c,w)
        claw([(21,6),(24,2),(29,2)],c,w)
d.polygon([(14,10),(19,5),(26,5),(26,12),(21,17),(17,14)],black)
d.polygon([(15,10),(19,6),(25,6),(25,11),(21,16)],'#950331')
d.ellipse((17,7,24,14),'#ff2630')
d.polygon([(22,6),(22,11),(19,15),(19,10)],black)
line([(18,10),(20,8)],'#fff1a1')
d.point((23,12),'#ffb530')
icon.save(items/'gaze_staff_icon.png')

sheet=layer(64)
for y in range(64):
    for x in range(64):
        if x<32:
            b=(x+y//2)%8
            color=['#100b1b','#1f152d','#302041','#51375f','#261534','#170e23','#120919','#742047'][b]
        elif x<48:
            color=['#573025','#93502d','#c57c39','#efb859','#ffe3a0','#b16a38','#8a492e','#50222a'][(x+y//9)%8]
        else:color='#241127'
        sheet.putpixel((x,y),Image.new('RGB',(1,1),color).getpixel((0,0))+(255,))
for y in range(16):
    for x in range(16):
        r=hypot(x-7.5,y-7.5)
        c=rgba(255-(r-4)*45,12+120*exp(-abs(r-3)),26,255)
        if abs(x-7.5)<2*(1-((y-7.5)/7)**2):c=(9,0,16,255)
        sheet.putpixel((48+x,y),c)
ImageDraw.Draw(sheet).rectangle((51,3,52,4),'#ffefb4')
sheet.save(items/'gaze_staff_3d.png')

elements=[]
def box(x,y,z,w,h,depth,mat=0,angle=0):
    uv=[[0,0,2,16],[8,0,10,5],[12,0,16,4],[12,6,15,9]][mat]
    faces={}
    for side in ['up','down','north','south','west','east']:
        face={'uv':uv,'texture':'#staff'}
        if mat==2:face['forge_data']={'block_light':15,'sky_light':15}
        faces[side]=face
    part={'from':[x-w/2,y-h/2,z-depth/2],'to':[x+w/2,y+h/2,z+depth/2],'faces':faces}
    if angle:part['rotation']={'origin':[x,y,z],'axis':'z','angle':angle}
    elements.append(part)
box(8,5,8,1.65,38,1.65)
for y in [-14,-12,-5,4,11,17,19,21]:
    box(8,y,8,2.25,1,2.25,1)
for y in range(-10,18,3):
    box(8,y,8.88,1.94,.47,.23,1 if y%2 else 3,22.5)
    box(8,y,7.12,1.94,.47,.23,1 if y%2 else 3,-22.5)
box(8,23,8,4,2,3,1)
box(8,26,8,5,5,4,3,45)
box(8,26,8,4.55,4.55,4.3,2)
for s in [-1,1]:
    for x,y,w,h,a in [(2.8,22.8,1.4,5,-45),(4.5,26,1.4,5,-22.5),(4.6,29.5,.9,4,22.5),(2.5,29.4,.7,3,45),(3.7,21,.85,4,-45)]:
        box(8+s*x,y,8,w,h,2,1,s*a)
box(8,30.3,8,1.9,1.9,1.9,1,45)
models=assets/'models/item'
display={}
for hand in ('lefthand','righthand'):
    display['thirdperson_'+hand]={'rotation':[0,90,0],'translation':[0,2,1],'scale':[.91]*3}
    display['firstperson_'+hand]={'rotation':[0,-12,-19],'translation':[1,-2,-4],'scale':[.55]*3}
write(models/'gaze_staff_held.json',{'textures':{'staff':'thegaze:item/gaze_staff_3d','particle':'#staff'},
    'elements':elements,'display':display})
write(models/'gaze_staff.json',{'loader':'forge:separate_transforms',
    'textures':{'particle':'thegaze:item/gaze_staff_icon'},
    'base':{'parent':'thegaze:item/gaze_staff_held'},
    'perspectives':{k:{'parent':'minecraft:item/generated','textures':{'layer0':'thegaze:item/gaze_staff_icon'}}
                    for k in ['gui','ground','fixed']}})
write(root/'data/thegaze/capabilities/weapons/gaze_staff.json',{'type':'epicfight:spear','attributes':{
    'one_hand':{'impact':2.3,'max_strikes':1,'armor_negation':12.0},
    'two_hand':{'impact':1.6,'max_strikes':3,'armor_negation':0.0}}})
trail=layer(64)
for j in range(64):
    for i in range(64):
        t=j/63
        trail.putpixel((i,j),rgba(120+135*t,11+58*t**7,226-175*t,255*(i/63)**.55*sin(pi*t)**.45))
trail.save(fx/'trail.png')
write(assets/'item_skins/gaze_staff.json',{'trail':{'color':[255,230,255],'begin_pos':[0,.2,-.63],
    'end_pos':[0,.25,-1.58],'lifetime':6,'interpolations':5,
    'texture_path':'thegaze:textures/fx/trail.png','particle_type':'epicfight:swing_trail'}})
for lang,name,cd,tips in [
    ('zh_cn','凝视','凝视冷却: %ss',['§d主手长按右键 1.5 秒，松手取消','§5同维度天穹坠黑，爆发 2 秒后巨眼降罚',
    '§c其他玩家及附近 64 格敌对与中立生物受到 28 点魔法伤害','§7失明 10 秒 · 黑暗 2 秒 · 冷却 120 秒']),
    ('en_us','The Gaze','Gaze cooldown: %ss',['§dHold right-click in the main hand for 1.5s. Release early to cancel.',
    '§5The sky darkens across the dimension. The eye strikes after 2s.',
    '§c28 magic damage to other players and hostile or neutral mobs within 64 blocks of the cast.',
    '§7Blindness 10s · Darkness 2s · Cooldown 120s'])]:
    write(assets/'lang'/f'{lang}.json',{'item.thegaze.gaze_staff':name,'thegaze.cooldown':cd,
        **{f'thegaze.tip.{i}':v for i,v in enumerate(tips)}})
print('The Gaze assets generated.')


```

## gradle/wrapper/gradle-wrapper.properties

```properties

distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.8-bin.zip
networkTimeout=10000
validateDistributionUrl=false
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists


```

## gradle.properties

```properties

org.gradle.jvmargs=-Xmx3G -Dfile.encoding=UTF-8


```

## settings.gradle

```gradle

pluginManagement {
 repositories { gradlePluginPortal(); maven { url = 'https://maven.minecraftforge.net/' } }
}
rootProject.name='thegaze'


```

## src/main/java/abyss/Client.java

```java

package abyss;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid="thegaze",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class Client {
    private static final Minecraft mc=Minecraft.getInstance();
    private static final Random rng=new Random();
    private static final Map<Integer,Integer> charging=new LinkedHashMap<>();
    private static final Map<Integer,Integer> eclipses=new LinkedHashMap<>();
    private static ClientLevel world;
    private static int clock, hit=-100, cooldown=2400;
    private static final DustParticleOptions[] dust={
        new DustParticleOptions(new Vector3f(.86f,.016f,.05f),.85f),
        new DustParticleOptions(new Vector3f(.18f,.02f,.29f),1.15f),
        new DustParticleOptions(new Vector3f(.034f,.008f,.052f),1.3f)};
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        event.enqueueWork(()->{
            Gaze.receive=Client::packet;
            var bus=MinecraftForge.EVENT_BUS;
            bus.addListener(Client::tick);
            bus.addListener(Client::camera);
            bus.addListener(Client::fog);
            bus.addListener(Client::hud);
            bus.addListener(Client::render);
        });
    }
    private static void reset(){
        if(world!=mc.level){
            world=mc.level;
            charging.clear();
            eclipses.clear();
            hit=-100;
            if(world==null)cooldown=2400;
        }
    }
    private static void packet(S2CGazeEclipsePacket p){
        reset();
        if(world==null)return;
        int id=p.casterId(),d=p.durationTicks();
        if(d<=-100){cooldown=-100-d;return;}
        if(d==S2CGazeEclipsePacket.IMPACT){
            if(eclipses.containsKey(id))eclipses.put(id,clock-Gaze.HIT);
            if(hit!=clock) {
                sound(SoundEvents.WARDEN_SONIC_BOOM,.94f,.73f);
                sound(SoundEvents.WITHER_SPAWN,.53f,.59f);
            }
            hit=clock;
        } else if(d==S2CGazeEclipsePacket.START){
            charging.put(id,clock);
            if(mc.player!=null&&mc.player.distanceToSqr(p.centerPos())<1024)
                sound(SoundEvents.WARDEN_HEARTBEAT,.68f,.55f);
        } else {
            charging.remove(id);
            if(d==Gaze.DURATION){
                eclipses.put(id,clock);
                if(mc.player!=null&&id==mc.player.getId())cooldown=2400;
                sound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),.65f,.52f);
            }
        }
    }
    private static void sound(SoundEvent event,float volume,float pitch){
        Vec3 v=mc.gameRenderer.getMainCamera().getPosition();
        world.playLocalSound(v.x,v.y,v.z,event,SoundSource.PLAYERS,volume,pitch,false);
    }
    private static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        reset();
        if(world==null||mc.player==null||mc.isPaused())return;
        clock++;
        charging.values().removeIf(start->clock-start>32);
        eclipses.values().removeIf(start->clock-start>=Gaze.DURATION);
        int budget=16;
        for(var entry:charging.entrySet()){
            if(budget<=0)break;
            if(!(world.getEntity(entry.getKey()) instanceof LivingEntity p)||p.distanceToSqr(mc.player)>1024)continue;
            if(clock-entry.getValue()==16)sound(SoundEvents.BEACON_AMBIENT,.52f,.55f);
            Vec3 dir=p.getLookAngle();
            Vec3 tip=p.getEyePosition().add(dir.scale(.74)).add(dir.yRot(-Mth.HALF_PI).scale(
                p.getMainArm()==HumanoidArm.RIGHT?.37:-.37)).add(0,.28,0);
            for(int i=0;i<4;i++,budget--){
                Vec3 start=tip.add(rng.nextGaussian()*.27,rng.nextGaussian()*.3,rng.nextGaussian()*.27);
                Vec3 speed=tip.subtract(start).scale(.125);
                world.addParticle(net.minecraft.core.particles.ParticleTypes.ENCHANT,
                    tip.x,tip.y,tip.z,-8*speed.x,-8*speed.y,-8*speed.z);
                Vec3 dot=tip.lerp(start,(30-(clock-entry.getValue()))/30.0);
                particle(dot);
            }
        }
        if(eclipses.isEmpty())return;
        for(int age:new HashSet<>(eclipses.values())) {
            switch(clock-age){
                case 15 -> sound(SoundEvents.WARDEN_ROAR,.83f,.55f);
                case 22 -> sound(SoundEvents.ELDER_GUARDIAN_CURSE,.65f,.6f);
                case 30 -> sound(SoundEvents.ENDERMAN_SCREAM,.52f,.45f);
                case 38 -> sound(SoundEvents.ENDERMAN_SCREAM,.47f,1.35f);
                case 72 -> sound(SoundEvents.WARDEN_HEARTBEAT,.55f,.56f);
            }
        }
        for(int i=0;i<6;i++)particle(mc.player.position().add(rng.nextDouble()*22-11,
            4+rng.nextDouble()*10,rng.nextDouble()*22-11));
    }
    private static void particle(Vec3 v){
        world.addParticle(dust[rng.nextInt(3)],v.x,v.y,v.z,0,-.08,0);
    }
    static float smooth(float t){t=Mth.clamp(t,0,1);return t*t*(3-2*t);}
    private static float age(float partial){
        float best=-1,weight=-1;
        for(int start:eclipses.values()){
            float t=clock-start+partial;
            float w=Math.min(smooth(t/15),smooth((115-t)/30));
            if(w>weight){best=t;weight=w;}
        }
        return best;
    }
    private static float dark(float t){
        float a=0;
        for(int start:charging.values())a=Math.max(a,.22f*smooth((clock-start)/30f));
        return Math.max(a,smooth(t/15)*smooth((115-t)/30));
    }
    private static void fog(ViewportEvent.ComputeFogColor e){
        float f=1-dark(age((float)e.getPartialTick()));
        e.setRed(e.getRed()*f);e.setGreen(e.getGreen()*f);e.setBlue(e.getBlue()*f);
    }
    private static void camera(ViewportEvent.ComputeCameraAngles e){
        float t=age((float)e.getPartialTick());
        if(t<0)return;
        float shock=clock-hit+(float)e.getPartialTick();
        float a=.15f*smooth(t/10)+.75f*smooth((t-15)/25)*smooth((85-t)/45)
            +2.55f*smooth(1-shock/22);
        a*=smooth((115-t)/30);
        e.setPitch(e.getPitch()+a*(rng.nextFloat()*2-1));
        e.setYaw(e.getYaw()+a*(rng.nextFloat()*2-1));
        e.setRoll(e.getRoll()+a*(rng.nextFloat()*2-1)*.7f);
    }
    private static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL||world!=mc.level)return;
        float t=age(e.getPartialTick()),a=dark(t);
        if(a>0)Sky.draw(e,t,a);
    }
    private static void hud(RenderGuiEvent.Post e){
        var p=mc.player;
        if(p==null||mc.options.hideGui||!p.getMainHandItem().is(Gaze.STAFF.get()))return;
        var g=e.getGuiGraphics();
        int x=g.guiWidth()/2,y=g.guiHeight()/2+15;
        if(p.isUsingItem()&&p.getUseItem().is(Gaze.STAFF.get())){
            g.fill(x-42,y-1,x+42,y+4,0xee100717);
            g.fill(x-40,y,x-40+80*p.getTicksUsingItem()/30,y+3,0xfffc2448);
        }
        float left=p.getCooldowns().getCooldownPercent(Gaze.STAFF.get(),0);
        if(left>0)g.drawCenteredString(mc.font,Component.translatable("thegaze.cooldown",
            Mth.ceil(left*cooldown/20f-.00001f)),x,y,0xffff998d);
    }
}


```

## src/main/java/abyss/Gaze.java

```java

package abyss;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;

@Mod("thegaze")
public final class Gaze {
    static final int CHARGE=30, COOLDOWN=2400, DURATION=115, HIT=40;
    static final boolean AFFECT_CASTER=false;
    static final float DAMAGE=28.0F;
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,"thegaze");
    static final RegistryObject<Item> STAFF=ITEMS.register("gaze_staff",Staff::new);
    static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath("thegaze","eclipse"),()->"1","1"::equals,"1"::equals);
    // Installed exclusively by the physical client.
    static Consumer<S2CGazeEclipsePacket> receive=p->{throw new IllegalStateException("No client listener");};
    record Strike(ServerLevel level,UUID caster,int id,Vec3 center,long due) {}
    private static final List<Strike> pending=new ArrayList<>();

    public Gaze(FMLJavaModLoadingContext context) {
        var bus=context.getModEventBus();
        ITEMS.register(bus);
        bus.addListener(this::creative);
        var events=MinecraftForge.EVENT_BUS;
        events.addListener(this::tick);
        events.addListener(this::stop);
        events.addListener(this::login);
        events.addListener(this::respawn);
        NET.messageBuilder(S2CGazeEclipsePacket.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CGazeEclipsePacket::encode).decoder(S2CGazeEclipsePacket::decode)
            .consumerMainThread((packet,ctx)->receive.accept(packet)).add();
    }
    private void creative(BuildCreativeModeTabContentsEvent e) {
        if(e.getTabKey()==CreativeModeTabs.COMBAT) e.accept(STAFF.get());
    }
    private void stop(ServerStoppedEvent e){pending.clear();}
    private void tick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        for(Strike s:List.copyOf(pending)) {
            if(s.level.getGameTime()<s.due)continue;
            pending.remove(s);
            var level=s.level;
            if(e.getServer().getLevel(level.dimension())!=level)continue;
            send(level,s.id,s.center,S2CGazeEclipsePacket.IMPACT);
            for(ServerPlayer p:List.copyOf(level.players()))
                if(AFFECT_CASTER||!p.getUUID().equals(s.caster)) punish(p);
            for(Mob m:level.getEntitiesOfClass(Mob.class,new AABB(s.center,s.center).inflate(64)))
                if((m instanceof Enemy||m instanceof NeutralMob||m.getType().getCategory()==MobCategory.MONSTER)
                        &&m.distanceToSqr(s.center)<=4096)punish(m);
        }
    }
    private static void punish(LivingEntity target) {
        if(!target.isAlive()||target.isSpectator())return;
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,200));
        target.addEffect(new MobEffectInstance(MobEffects.DARKNESS,40));
        target.invulnerableTime=0;
        target.hurt(target.damageSources().magic(),DAMAGE);
    }
    static void send(ServerLevel level,int id,Vec3 pos,int duration) {
        NET.send(PacketDistributor.DIMENSION.with(level::dimension),new S2CGazeEclipsePacket(id,pos,duration));
    }
    private static final String KEY="thegaze.until";
    static long now(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    static int remaining(ServerPlayer p){
        return (int)Math.max(0,Math.min(COOLDOWN,p.getPersistentData()
            .getCompound(Player.PERSISTED_NBT_TAG).getLong(KEY)-now(p)));
    }
    private void login(PlayerEvent.PlayerLoggedInEvent e){restore(e.getEntity());}
    private void respawn(PlayerEvent.PlayerRespawnEvent e){restore(e.getEntity());}
    private void restore(Player player){
        if(player instanceof ServerPlayer p && remaining(p)>0){
            p.getCooldowns().addCooldown(STAFF.get(),remaining(p));
            NET.send(PacketDistributor.PLAYER.with(()->p),new S2CGazeEclipsePacket(p.getId(),p.position(),-100-remaining(p)));
        }
    }

    static final class Staff extends Item {
        Staff(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());}
        @Override public int getUseDuration(ItemStack stack){return CHARGE;}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
            var stack=p.getItemInHand(hand);
            if(hand!=InteractionHand.MAIN_HAND||p.getCooldowns().isOnCooldown(this)
                ||(p instanceof ServerPlayer sp&&remaining(sp)>0))return InteractionResultHolder.fail(stack);
            p.startUsingItem(hand);
            if(p instanceof ServerPlayer sp && p.isUsingItem())
                send(sp.serverLevel(),p.getId(),p.position(),S2CGazeEclipsePacket.START);
            return InteractionResultHolder.consume(stack);
        }
        @Override public void releaseUsing(ItemStack stack,Level level,LivingEntity entity,int left){
            if(entity instanceof ServerPlayer p)send(p.serverLevel(),p.getId(),p.position(),S2CGazeEclipsePacket.CANCEL);
        }
        @Override public ItemStack finishUsingItem(ItemStack stack,Level world,LivingEntity user){
            if(user instanceof ServerPlayer p && p.isAlive() && p.getUsedItemHand()==InteractionHand.MAIN_HAND
                &&p.getMainHandItem()==stack && remaining(p)==0 && !p.getCooldowns().isOnCooldown(this)){
                var data=p.getPersistentData();
                var saved=data.getCompound(Player.PERSISTED_NBT_TAG);
                saved.putLong(KEY,now(p)+COOLDOWN);
                data.put(Player.PERSISTED_NBT_TAG,saved);
                p.getCooldowns().addCooldown(this,2400);
                var level=p.serverLevel();
                pending.add(new Strike(level,p.getUUID(),p.getId(),p.position(),level.getGameTime()+HIT));
                send(level,p.getId(),p.position(),DURATION);
            }
            return stack;
        }
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
            for(int i=0;i<4;i++)lines.add(Component.translatable("thegaze.tip."+i));
        }
    }
}


```

## src/main/java/abyss/S2CGazeEclipsePacket.java

```java

package abyss;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

public record S2CGazeEclipsePacket(int casterId,Vec3 centerPos,int durationTicks) {
    static final int START=-1,CANCEL=0,IMPACT=-2;
    void encode(FriendlyByteBuf buf){
        buf.writeVarInt(casterId).writeDouble(centerPos.x).writeDouble(centerPos.y).writeDouble(centerPos.z).writeInt(durationTicks);
    }
    static S2CGazeEclipsePacket decode(FriendlyByteBuf buf){
        return new S2CGazeEclipsePacket(buf.readVarInt(),new Vec3(buf.readDouble(),buf.readDouble(),buf.readDouble()),buf.readInt());
    }
}

```

## src/main/java/abyss/Sky.java

```java

package abyss;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import static abyss.Client.smooth;

final class Sky {
    private static ResourceLocation fx(String file){
        return ResourceLocation.fromNamespaceAndPath("thegaze","textures/fx/gaze_"+file+".png");
    }
    private static final ResourceLocation HALO=fx("halo"),EYE=fx("eye_iris"),LID=fx("eyelid"),PUPIL=fx("pupil");
    private static final BufferBuilder b=Tesselator.getInstance().getBuilder();
    static void draw(RenderLevelStageEvent e,float t,float alpha){
        // AFTER_LEVEL supplies the projection stack in Forge 47.4.10.
        // Our sky is rotationally symmetric and the eye follows the viewer in yaw.
        PoseStack pose=new PoseStack();
        pose.mulPose(Axis.XP.rotationDegrees(e.getCamera().getXRot()));
        var shader=RenderSystem.getShader();
        int tex=RenderSystem.getShaderTexture(0);
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND),cull=GL11.glIsEnabled(GL11.GL_CULL_FACE),
            test=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),write=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        pose.pushPose();
        try{
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            Matrix4f m=pose.last().pose();
            b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(int j=0;j<10;j++){
                float a=(j-1)*Mth.HALF_PI/9,d=j*Mth.HALF_PI/9;
                for(int i=0;i<48;i++){
                    float u=i*Mth.TWO_PI/48,v=(i+1)*Mth.TWO_PI/48;
                    dome(m,u,a,alpha);dome(m,u,d,alpha);dome(m,v,d,alpha);dome(m,v,a,alpha);
                }
            }
            flush();
            if(t<0)return;
            
            pose.mulPose(Axis.XP.rotationDegrees(36));
            pose.translate(0,0,-21);
            m=pose.last().pose();
            float open=smooth((t-15)/25)*smooth((112-t)/27);
            float fade=alpha*smooth(t/12)*smooth((115-t)/20);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.blendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE);
            quad(m,HALO,0,0,24,19,fade);
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(t*.52f));
            quad(pose.last().pose(),HALO,0,0,21,21,fade*.44f);
            pose.popPose();
            RenderSystem.defaultBlendFunc();
            if(t>=15){
                float focus=smooth((t-37)/3);
                float jitter=focus*.085f*Mth.sin(t*2.8f);
                quad(m,EYE,jitter,0,13,10,fade);
                quad(m,PUPIL,jitter*2,jitter,3.1f-1.92f*focus,5.3f-focus,fade);
                float gap=.05f+open*7;
                quad(m,LID,0,gap+7,14,9,fade);
                quad(m,LID,0,-gap-7,14,-9,fade);
            }
            RenderSystem.blendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE);
            b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            RenderSystem.setShaderTexture(0,HALO);
            for(int i=0;i<87;i++){
                float x=(i*17.13f%52)-26,y=23-((i*31.77f+t*(.19f+i%5*.07f))%49);
                float w=.025f+i%3*.014f,h=.18f+i%6*.19f;
                vertex(m,x-w,y,0.48f,.41f,fade);vertex(m,x+w,y,.52f,.41f,fade);
                vertex(m,x+w,y-h,.52f,.59f,0);vertex(m,x-w,y-h,.48f,.59f,0);
            }
            flush();
        }finally{
            pose.popPose();
            RenderSystem.defaultBlendFunc();
            if(!blend)RenderSystem.disableBlend();
            if(cull)RenderSystem.enableCull();
            if(!test)RenderSystem.disableDepthTest();
            RenderSystem.depthMask(write);
            RenderSystem.setShaderTexture(0,tex);
            RenderSystem.setShader(()->shader);
        }
    }
    private static void dome(Matrix4f m,float u,float v,float alpha){
        float r=54*Mth.cos(v);
        b.vertex(m,r*Mth.cos(u),54*Mth.sin(v),r*Mth.sin(u)).color(0,0,0,(int)(alpha*255)).endVertex();
    }
    private static void quad(Matrix4f m,ResourceLocation tex,float x,float y,float w,float h,float alpha){
        RenderSystem.setShaderTexture(0,tex);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        vertex(m,x-w,y+h,0,0,alpha);vertex(m,x-w,y-h,0,1,alpha);
        vertex(m,x+w,y-h,1,1,alpha);vertex(m,x+w,y+h,1,0,alpha);
        flush();
    }
    private static void vertex(Matrix4f m,float x,float y,float u,float v,float a){
        b.vertex(m,x,y,0).uv(u,v).color(255,255,255,(int)(a*255)).endVertex();
    }
    private static void flush(){BufferUploader.drawWithShader(b.end());}
}



```

## src/main/resources/assets/thegaze/item_skins/gaze_staff.json

```json

{
  "trail": {
    "color": [
      255,
      230,
      255
    ],
    "begin_pos": [
      0,
      0.2,
      -0.63
    ],
    "end_pos": [
      0,
      0.25,
      -1.58
    ],
    "lifetime": 6,
    "interpolations": 5,
    "texture_path": "thegaze:textures/fx/trail.png",
    "particle_type": "epicfight:swing_trail"
  }
}


```

## src/main/resources/assets/thegaze/lang/en_us.json

```json

{
  "item.thegaze.gaze_staff": "The Gaze",
  "thegaze.cooldown": "Gaze cooldown: %ss",
  "thegaze.tip.0": "§dHold right-click in the main hand for 1.5s. Release early to cancel.",
  "thegaze.tip.1": "§5The sky darkens across the dimension. The eye strikes after 2s.",
  "thegaze.tip.2": "§c28 magic damage to other players and hostile or neutral mobs within 64 blocks of the cast.",
  "thegaze.tip.3": "§7Blindness 10s · Darkness 2s · Cooldown 120s"
}


```

## src/main/resources/assets/thegaze/lang/zh_cn.json

```json

{
  "item.thegaze.gaze_staff": "凝视",
  "thegaze.cooldown": "凝视冷却: %ss",
  "thegaze.tip.0": "§d主手长按右键 1.5 秒，松手取消",
  "thegaze.tip.1": "§5同维度天穹坠黑，爆发 2 秒后巨眼降罚",
  "thegaze.tip.2": "§c其他玩家及附近 64 格敌对与中立生物受到 28 点魔法伤害",
  "thegaze.tip.3": "§7失明 10 秒 · 黑暗 2 秒 · 冷却 120 秒"
}


```

## src/main/resources/assets/thegaze/models/item/gaze_staff.json

```json

{
  "loader": "forge:separate_transforms",
  "textures": {
    "particle": "thegaze:item/gaze_staff_icon"
  },
  "base": {
    "parent": "thegaze:item/gaze_staff_held"
  },
  "perspectives": {
    "gui": {
      "parent": "minecraft:item/generated",
      "textures": {
        "layer0": "thegaze:item/gaze_staff_icon"
      }
    },
    "ground": {
      "parent": "minecraft:item/generated",
      "textures": {
        "layer0": "thegaze:item/gaze_staff_icon"
      }
    },
    "fixed": {
      "parent": "minecraft:item/generated",
      "textures": {
        "layer0": "thegaze:item/gaze_staff_icon"
      }
    }
  }
}


```

## src/main/resources/assets/thegaze/models/item/gaze_staff_held.json

```json

{
  "textures": {
    "staff": "thegaze:item/gaze_staff_3d",
    "particle": "#staff"
  },
  "elements": [
    {
      "from": [
        7.175,
        -14.0,
        7.175
      ],
      "to": [
        8.825,
        24.0,
        8.825
      ],
      "faces": {
        "up": {
          "uv": [
            0,
            0,
            2,
            16
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            0,
            0,
            2,
            16
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            0,
            0,
            2,
            16
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            0,
            0,
            2,
            16
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            0,
            0,
            2,
            16
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            0,
            0,
            2,
            16
          ],
          "texture": "#staff"
        }
      }
    },
    {
      "from": [
        6.875,
        -14.5,
        6.875
      ],
      "to": [
        9.125,
        -13.5,
        9.125
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      }
    },
    {
      "from": [
        6.875,
        -12.5,
        6.875
      ],
      "to": [
        9.125,
        -11.5,
        9.125
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      }
    },
    {
      "from": [
        6.875,
        -5.5,
        6.875
      ],
      "to": [
        9.125,
        -4.5,
        9.125
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      }
    },
    {
      "from": [
        6.875,
        3.5,
        6.875
      ],
      "to": [
        9.125,
        4.5,
        9.125
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      }
    },
    {
      "from": [
        6.875,
        10.5,
        6.875
      ],
      "to": [
        9.125,
        11.5,
        9.125
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      }
    },
    {
      "from": [
        6.875,
        16.5,
        6.875
      ],
      "to": [
        9.125,
        17.5,
        9.125
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      }
    },
    {
      "from": [
        6.875,
        18.5,
        6.875
      ],
      "to": [
        9.125,
        19.5,
        9.125
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      }
    },
    {
      "from": [
        6.875,
        20.5,
        6.875
      ],
      "to": [
        9.125,
        21.5,
        9.125
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      }
    },
    {
      "from": [
        7.03,
        -10.235,
        8.765
      ],
      "to": [
        8.97,
        -9.765,
        8.995000000000001
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          -10,
          8.88
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.03,
        -10.235,
        7.005
      ],
      "to": [
        8.97,
        -9.765,
        7.235
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          -10,
          7.12
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        7.03,
        -7.235,
        8.765
      ],
      "to": [
        8.97,
        -6.765,
        8.995000000000001
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          -7,
          8.88
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.03,
        -7.235,
        7.005
      ],
      "to": [
        8.97,
        -6.765,
        7.235
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          -7,
          7.12
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        7.03,
        -4.235,
        8.765
      ],
      "to": [
        8.97,
        -3.765,
        8.995000000000001
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          -4,
          8.88
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.03,
        -4.235,
        7.005
      ],
      "to": [
        8.97,
        -3.765,
        7.235
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          -4,
          7.12
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        7.03,
        -1.2349999999999999,
        8.765
      ],
      "to": [
        8.97,
        -0.765,
        8.995000000000001
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          -1,
          8.88
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.03,
        -1.2349999999999999,
        7.005
      ],
      "to": [
        8.97,
        -0.765,
        7.235
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          -1,
          7.12
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        7.03,
        1.7650000000000001,
        8.765
      ],
      "to": [
        8.97,
        2.235,
        8.995000000000001
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          2,
          8.88
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.03,
        1.7650000000000001,
        7.005
      ],
      "to": [
        8.97,
        2.235,
        7.235
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          2,
          7.12
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        7.03,
        4.765,
        8.765
      ],
      "to": [
        8.97,
        5.235,
        8.995000000000001
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          5,
          8.88
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.03,
        4.765,
        7.005
      ],
      "to": [
        8.97,
        5.235,
        7.235
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          5,
          7.12
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        7.03,
        7.765,
        8.765
      ],
      "to": [
        8.97,
        8.235,
        8.995000000000001
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          8,
          8.88
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.03,
        7.765,
        7.005
      ],
      "to": [
        8.97,
        8.235,
        7.235
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          8,
          7.12
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        7.03,
        10.765,
        8.765
      ],
      "to": [
        8.97,
        11.235,
        8.995000000000001
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          11,
          8.88
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.03,
        10.765,
        7.005
      ],
      "to": [
        8.97,
        11.235,
        7.235
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          11,
          7.12
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        7.03,
        13.765,
        8.765
      ],
      "to": [
        8.97,
        14.235,
        8.995000000000001
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          14,
          8.88
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.03,
        13.765,
        7.005
      ],
      "to": [
        8.97,
        14.235,
        7.235
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          14,
          7.12
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        7.03,
        16.765,
        8.765
      ],
      "to": [
        8.97,
        17.235,
        8.995000000000001
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          17,
          8.88
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.03,
        16.765,
        7.005
      ],
      "to": [
        8.97,
        17.235,
        7.235
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          17,
          7.12
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        6.0,
        22.0,
        6.5
      ],
      "to": [
        10.0,
        24.0,
        9.5
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      }
    },
    {
      "from": [
        5.5,
        23.5,
        6.0
      ],
      "to": [
        10.5,
        28.5,
        10.0
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            12,
            6,
            15,
            9
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          26,
          8
        ],
        "axis": "z",
        "angle": 45
      }
    },
    {
      "from": [
        5.725,
        23.725,
        5.85
      ],
      "to": [
        10.275,
        28.275,
        10.15
      ],
      "faces": {
        "up": {
          "uv": [
            12,
            0,
            16,
            4
          ],
          "texture": "#staff",
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "uv": [
            12,
            0,
            16,
            4
          ],
          "texture": "#staff",
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "uv": [
            12,
            0,
            16,
            4
          ],
          "texture": "#staff",
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "uv": [
            12,
            0,
            16,
            4
          ],
          "texture": "#staff",
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "uv": [
            12,
            0,
            16,
            4
          ],
          "texture": "#staff",
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "uv": [
            12,
            0,
            16,
            4
          ],
          "texture": "#staff",
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        4.5,
        20.3,
        7.0
      ],
      "to": [
        5.9,
        25.3,
        9.0
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          5.2,
          22.8,
          8
        ],
        "axis": "z",
        "angle": 45
      }
    },
    {
      "from": [
        2.8,
        23.5,
        7.0
      ],
      "to": [
        4.2,
        28.5,
        9.0
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          3.5,
          26,
          8
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        2.95,
        27.5,
        7.0
      ],
      "to": [
        3.8500000000000005,
        31.5,
        9.0
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          3.4000000000000004,
          29.5,
          8
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        5.15,
        27.9,
        7.0
      ],
      "to": [
        5.85,
        30.9,
        9.0
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          5.5,
          29.4,
          8
        ],
        "axis": "z",
        "angle": -45
      }
    },
    {
      "from": [
        3.875,
        19.0,
        7.0
      ],
      "to": [
        4.725,
        23.0,
        9.0
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          4.3,
          21,
          8
        ],
        "axis": "z",
        "angle": 45
      }
    },
    {
      "from": [
        10.100000000000001,
        20.3,
        7.0
      ],
      "to": [
        11.5,
        25.3,
        9.0
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          10.8,
          22.8,
          8
        ],
        "axis": "z",
        "angle": -45
      }
    },
    {
      "from": [
        11.8,
        23.5,
        7.0
      ],
      "to": [
        13.2,
        28.5,
        9.0
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          12.5,
          26,
          8
        ],
        "axis": "z",
        "angle": -22.5
      }
    },
    {
      "from": [
        12.15,
        27.5,
        7.0
      ],
      "to": [
        13.049999999999999,
        31.5,
        9.0
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          12.6,
          29.5,
          8
        ],
        "axis": "z",
        "angle": 22.5
      }
    },
    {
      "from": [
        10.15,
        27.9,
        7.0
      ],
      "to": [
        10.85,
        30.9,
        9.0
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          10.5,
          29.4,
          8
        ],
        "axis": "z",
        "angle": 45
      }
    },
    {
      "from": [
        11.274999999999999,
        19.0,
        7.0
      ],
      "to": [
        12.125,
        23.0,
        9.0
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          11.7,
          21,
          8
        ],
        "axis": "z",
        "angle": -45
      }
    },
    {
      "from": [
        7.05,
        29.35,
        7.05
      ],
      "to": [
        8.95,
        31.25,
        8.95
      ],
      "faces": {
        "up": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "down": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "north": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "south": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "west": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        },
        "east": {
          "uv": [
            8,
            0,
            10,
            5
          ],
          "texture": "#staff"
        }
      },
      "rotation": {
        "origin": [
          8,
          30.3,
          8
        ],
        "axis": "z",
        "angle": 45
      }
    }
  ],
  "display": {
    "thirdperson_lefthand": {
      "rotation": [
        0,
        90,
        0
      ],
      "translation": [
        0,
        2,
        1
      ],
      "scale": [
        0.91,
        0.91,
        0.91
      ]
    },
    "firstperson_lefthand": {
      "rotation": [
        0,
        -12,
        -19
      ],
      "translation": [
        1,
        -2,
        -4
      ],
      "scale": [
        0.55,
        0.55,
        0.55
      ]
    },
    "thirdperson_righthand": {
      "rotation": [
        0,
        90,
        0
      ],
      "translation": [
        0,
        2,
        1
      ],
      "scale": [
        0.91,
        0.91,
        0.91
      ]
    },
    "firstperson_righthand": {
      "rotation": [
        0,
        -12,
        -19
      ],
      "translation": [
        1,
        -2,
        -4
      ],
      "scale": [
        0.55,
        0.55,
        0.55
      ]
    }
  }
}


```

## src/main/resources/data/thegaze/capabilities/weapons/gaze_staff.json

```json

{
  "type": "epicfight:spear",
  "attributes": {
    "one_hand": {
      "impact": 2.3,
      "max_strikes": 1,
      "armor_negation": 12.0
    },
    "two_hand": {
      "impact": 1.6,
      "max_strikes": 3,
      "armor_negation": 0.0
    }
  }
}


```

## src/main/resources/META-INF/mods.toml

```toml

modLoader="javafml"
loaderVersion="[47,48)"
license="All Rights Reserved"
[[mods]]
modId="thegaze"
version="1.0.0"
displayName="凝视 | The Gaze"
description='''An abyssal eclipse for sword and sorcery PvP.'''
[[dependencies.thegaze]]
modId="forge"
mandatory=true
versionRange="[47.4.10,48)"
ordering="NONE"
side="BOTH"
[[dependencies.thegaze]]
modId="minecraft"
mandatory=true
versionRange="[1.20.1]"
ordering="NONE"
side="BOTH"

```

## src/main/resources/pack.mcmeta

```mcmeta

{"pack":{"pack_format":15,"description":"The Gaze"}}

```

## verify.py

```py

"""Validate the reobfuscated distribution without starting Minecraft."""
import json,zipfile,io
from pathlib import Path
from PIL import Image
base=Path(__file__).resolve().parent
jar=base/'build/libs/thegaze-1.0.0.jar'
with zipfile.ZipFile(jar) as z:
    assert z.testzip() is None
    for f in (base/'src/main/resources').rglob('*'):
        if f.is_file():
            key=f.relative_to(base/'src/main/resources').as_posix()
            assert z.read(key)==f.read_bytes(),key
            if f.suffix in ('.json','.mcmeta'):json.loads(z.read(key))
    for name in ['Gaze','Gaze$Staff','Gaze$Strike','S2CGazeEclipsePacket','Client','Sky']:
        code=z.read('abyss/'+name+'.class')
        assert int.from_bytes(code[6:8],'big')==61
        if name not in ['Client','Sky']:
            for forbidden in (b'minecraft/client/',b'minecraftforge/client/',b'abyss/Client',b'abyss/Sky',b'com/mojang/blaze3d'):
                assert forbidden not in code,(name,forbidden)
    prefix='assets/thegaze/'
    for key,n in {'item/gaze_staff_icon':32,'item/gaze_staff_3d':64,'fx/gaze_eye_iris':256,
                  'fx/gaze_eyelid':256,'fx/gaze_halo':256,'fx/gaze_pupil':256,'fx/trail':64}.items():
        im=Image.open(io.BytesIO(z.read(prefix+'textures/'+key+'.png')))
        assert im.size==(n,n)
        im.verify()
    read=lambda p:json.loads(z.read(prefix+p+'.json'))
    item=read('models/item/gaze_staff')
    assert item['loader']=='forge:separate_transforms'
    assert set(item['perspectives'])=={'gui','ground','fixed'}
    held=read('models/'+item['base']['parent'].split(':')[1])
    for part in held['elements']:
        assert all(-16<=a<b<=32 for a,b in zip(part['from'],part['to']))
        assert part.get('rotation',{}).get('angle',0) in [-45,-22.5,0,22.5,45]
    for key in [held['textures']['staff'],item['textures']['particle']]:
        assert prefix+'textures/'+key.split(':')[1]+'.png' in z.namelist()
    assert prefix+read('item_skins/gaze_staff')['trail']['texture_path'].split(':')[1] in z.namelist()
    assert json.loads(z.read('data/thegaze/capabilities/weapons/gaze_staff.json'))['type']=='epicfight:spear'
    assert set(read('lang/zh_cn'))==set(read('lang/en_us'))
    print('PASS: Java 17, common class references, packaged resources, textures, models, languages and Epic Fight data.')


```