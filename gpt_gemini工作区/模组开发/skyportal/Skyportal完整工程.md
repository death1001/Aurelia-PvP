# Skyportal · 星轨之门完整工程

## 1. 完整项目目录树

```text

skyportal/

  build-skyportal.bat

  build.gradle

  Check.java

  generate_assets.py

  gradle/

    wrapper/

      gradle-wrapper.jar

      gradle-wrapper.properties

  gradle.properties

  gradlew

  gradlew.bat

  README.md

  settings.gradle

  src/

    main/

      java/

        sky/

          Effects.java

          Glow.java

          Index.java

          Linker.java

          Net.java

          Node.java

          Pad.java

          Rules.java

          Sky.java

          Transit.java

          Wayfinder.java

      resources/

        assets/

          skyportal/

            blockstates/

              portal_array.json

            lang/

              en_us.json

              zh_cn.json

            models/

              block/

                portal_array.json

              item/

                portal_array.json

                portal_linker.json

            textures/

              fx/

                array_inner.png

                array_outer.png

                beam_gradient.png

                star.png

              item/

                portal_array.png

                portal_linker.png

        META-INF/

          mods.toml

        pack.mcmeta

```

## 2. Gradle 与模组配置

### build.gradle

```groovy

plugins { id 'net.minecraftforge.gradle' version '6.0.54' }
version = '1.0.0'
group = 'pvp.skyportal'
java.toolchain.languageVersion = JavaLanguageVersion.of(17)
minecraft { mappings channel: 'official', version: '1.20.1' }
dependencies {
    minecraft 'net.minecraftforge:forge:1.20.1-47.4.10'
}
tasks.withType(JavaCompile).configureEach { options.encoding = 'UTF-8' }
jar.finalizedBy('reobfJar')

```

### gradle/wrapper/gradle-wrapper.properties

```text

distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.8-bin.zip
networkTimeout=120000
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists

```

### gradle.properties

```text

org.gradle.jvmargs=-Xmx2G -Dfile.encoding=UTF-8
org.gradle.daemon=false

```

### settings.gradle

```groovy

pluginManagement {
    repositories {
        gradlePluginPortal()
        maven { url = 'https://maven.minecraftforge.net/' }
    }
}
rootProject.name = 'skyportal'

```

### src/main/resources/META-INF/mods.toml

```toml

modLoader="javafml"
loaderVersion="[47,)"
license="All Rights Reserved"
[[mods]]
modId="skyportal"
version="1.0.0"
displayName="Skyportal · 星轨之门"
description="Paired arcane waypoints"
[[dependencies.skyportal]]
modId="forge"
mandatory=true
versionRange="[47.4.10,48)"
ordering="NONE"
side="BOTH"
[[dependencies.skyportal]]
modId="minecraft"
mandatory=true
versionRange="[1.20.1]"
ordering="NONE"
side="BOTH"

```

### src/main/resources/pack.mcmeta

```text

{"pack":{"pack_format":15,"description":"Skyportal"}}

```

## 3. 一键素材生成、模型和语言资源

### generate_assets.py

```python

from PIL import Image,ImageDraw,ImageFilter,ImageChops
from math import *
from pathlib import Path
import json
root=Path(__file__).resolve().parent/'src/main/resources/assets/skyportal'
def file(n):
 p=root/n;p.parent.mkdir(exist_ok=True,parents=True);return p
def emit(n,a):file(n+'.json').write_text(json.dumps(a,ensure_ascii=False,indent=2),encoding='utf8')
def save(n,img):img.save(file('textures/'+n+'.png'))
def glow(n,mask):
 mask=mask.resize((256,256),Image.Resampling.LANCZOS)
 mask=ImageChops.add(mask,mask.filter(ImageFilter.GaussianBlur(2.4)))
 im=Image.new('RGBA',mask.size,'white');im.putalpha(mask);save('fx/'+n,im)
for outer in (True,False):
 mask=Image.new('L',(1024,1024));d=ImageDraw.Draw(mask)
 def p(r,t):return 512+4*r*cos(t),512+4*r*sin(t)
 def circle(r,w=1):d.ellipse((512-4*r,)*2+(512+4*r,)*2,outline=255,width=round(4*w))
 def line(a,w=1):d.line(a,255,round(4*w),joint='curve')
 for r in ([81,85,99,102,118,123] if outer else [14,25,66,73,109,115]):circle(r,1.7 if r in (118,109,25) else .85)
 for i in range(12):
  a=i*pi/6
  if outer:
   line([p(85,a-.25),p(98,a),p(85,a+.25)])
   line([p(101,a-.07),p(123,a),p(101,a+.07),p(78,a),p(101,a-.07)],1.4)
   for j in range(10):
    t=a+j*pi/60;line([p(122,t),p(127 if j%5==0 else 124,t)],.8)
   for j in (1,2,3):
    t=a+j*pi/24
    line([p(105,t),p(115,t),p(110,t+.034),p(107,t-.033)])
    line([p(108+(i+j)%5,t),p(114 if j%2 else 106,t-.034)])
  else:
   line([p(26,a-.24),p(106 if i%2==0 else 82,a),p(26,a+.24),p(52,a),p(26,a-.24)],1.6)
   line([p(73+29*sin(j*pi/48),a+j*pi/288)for j in range(49)])
   for r in (88,96,104):
    x,y=p(r,a+.26);d.ellipse((x-6,y-6,x+6,y+6),fill=255)
 for i in range(3):
  t=i*pi/6;line([p(81 if outer else 66,t+j*pi/2)for j in range(5)])
 glow('array_outer' if outer else 'array_inner',mask)
for n,w,h in [('beam_gradient',64,256),('star',64,64)]:
 im=Image.new('RGBA',(w,h),'white')
 def alpha(i,j):
  x=abs(2*i/(w-1)-1);y=j/(h-1)
  if h==256:return (1-x*x)**3*y**1.8*(.64+.36*exp(-90*x*x))
  y=abs(2*y-1);return min(1,exp(-12*(x*x+y*y))+exp(-80*x*y)*(1-max(x,y))**1.6)
 im.putalpha(Image.frombytes('L',im.size,bytes(round(255*alpha(i,j)) for j in range(h) for i in range(w))))
 save('fx/'+n,im)
gold='#ffd86b';blue='#38e8ff';ink='#102349';white='#eeffff'
for n in ('portal_array','portal_linker'):
 im=Image.new('RGBA',(32,32));d=ImageDraw.Draw(im)
 if n=='portal_array':
  for y,c in [(15,ink),(13,gold),(11,ink),(9,blue)]:
   d.ellipse((1,y,30,y+15),fill=ink,outline=c,width=2)
  d.ellipse((6,12,25,21),outline=gold)
  for i in range(8):
   a=i*pi/4;d.line((16,16,16+11*cos(a),16+5*sin(a)),white)
  d.polygon([(16,1),(20,9),(16,16),(12,9)],fill=blue,outline=white)
 else:
  d.line((3,29,22,10),ink,6);d.line((3,29,22,10),gold,3);d.line((3,29,22,10),'#9c50dc')
  d.ellipse((12,1,30,19),fill=ink,outline=gold,width=2)
  d.polygon([(21,2),(27,10),(21,18),(15,10)],fill=blue,outline=white)
  d.line((21,6,21,13),white,2)
 save('item/'+n,im)
 emit('models/item/'+n,dict(parent='minecraft:item/'+('handheld' if n.endswith('linker') else 'generated'),textures={'layer0':'skyportal:item/'+n}))
emit('blockstates/portal_array',{'variants':{'':{'model':'skyportal:block/portal_array'}}})
emit('models/block/portal_array',{'textures':{'particle':'skyportal:item/portal_array'},'elements':[]})
for lang,a,b in [('zh_cn','星轨传送阵','法阵链接杖'),('en_us','Astral Portal Array','Portal Linker')]:
 emit('lang/'+lang,{'block.skyportal.portal_array':a,'item.skyportal.portal_linker':b})

```

### src/main/resources/assets/skyportal/blockstates/portal_array.json

```json

{
  "variants": {
    "": {
      "model": "skyportal:block/portal_array"
    }
  }
}

```

### src/main/resources/assets/skyportal/lang/en_us.json

```json

{
  "block.skyportal.portal_array": "Astral Portal Array",
  "item.skyportal.portal_linker": "Portal Linker"
}

```

### src/main/resources/assets/skyportal/lang/zh_cn.json

```json

{
  "block.skyportal.portal_array": "星轨传送阵",
  "item.skyportal.portal_linker": "法阵链接杖"
}

```

### src/main/resources/assets/skyportal/models/block/portal_array.json

```json

{
  "textures": {
    "particle": "skyportal:item/portal_array"
  },
  "elements": []
}

```

### src/main/resources/assets/skyportal/models/item/portal_array.json

```json

{
  "parent": "minecraft:item/generated",
  "textures": {
    "layer0": "skyportal:item/portal_array"
  }
}

```

### src/main/resources/assets/skyportal/models/item/portal_linker.json

```json

{
  "parent": "minecraft:item/handheld",
  "textures": {
    "layer0": "skyportal:item/portal_linker"
  }
}

```

## 4. Java 完整源码

### Check.java

```java

import sky.Rules;
class Check {
 public static void main(String[] args){
  var a=new Rules.Clock();var b=new Rules.Clock();
  assert Rules.within(0,-.2,1.8)&&Rules.within(1.8,2,0);
  assert !Rules.within(1.81,1,0)&&!Rules.within(0,2.001,0)&&!Rules.within(1.3,0,1.3);
  for(int i=1;i<20;i++){assert a.step(true)==i;if(i>=11)b.step(true);}
  assert a.step(false)==0 && b.step(true)==10;
  for(int i=0;i<10;i++)b.step(true);
  assert b.step(false)==0;
  for(int i=1;i<20;i++)assert a.step(true)<Rules.CHARGE;
  assert a.step(true)==Rules.CHARGE;
  assert Rules.COOLDOWN==60&&Rules.PROTECTION==30;
  System.out.println("Portal timing and geometry OK");
 }
}

```

### src/main/java/sky/Effects.java

```java

package sky;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid="skyportal",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public class Effects implements BlockEntityRenderer<Node> {
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerBlockEntityRenderer(Sky.NODE.get(),c->new Effects());}
 static final Map<BlockPos,Long> pulses=new HashMap<>();
 static void flash(Net.Flash m){
  long time=System.nanoTime();pulses.values().removeIf(t->time-Math.abs(t)>3000000000L);pulses.put(m.pos(),-time);
 }
 static class Motion {double last,angle;float charge;}
 final Map<Node,Motion> motions=new WeakHashMap<>();
 static void point(VertexConsumer v,PoseStack.Pose p,float x,float y,float z,float u,float w,int c,float a){
  v.vertex(p.pose(),x,y,z).color(c>>16&255,c>>8&255,c&255,(int)(Math.min(1,a)*255)).uv(u,w)
   .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(p.normal(),0,1,0).endVertex();
 }
 static void ring(PoseStack stack,MultiBufferSource buf,RenderType type,float y,float r,float angle,int c,float alpha){
  stack.pushPose();stack.mulPose(Axis.YP.rotation(angle));var v=buf.getBuffer(type);var p=stack.last();
  point(v,p,-r,y,-r,0,0,c,alpha);point(v,p,-r,y,r,0,1,c,alpha);
  point(v,p,r,y,r,1,1,c,alpha);point(v,p,r,y,-r,1,0,c,alpha);stack.popPose();
 }
 static void spark(PoseStack s,VertexConsumer v,float x,float y,float z,float r,int c,float a){
  s.pushPose();s.translate(x,y,z);s.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
  var p=s.last();point(v,p,-r,-r,0,0,1,c,a);point(v,p,r,-r,0,1,1,c,a);point(v,p,r,r,0,1,0,c,a);point(v,p,-r,r,0,0,0,c,a);s.popPose();
 }
 static void label(Font font,PoseStack p,MultiBufferSource b,String text,int y,int color){
  font.drawInBatch(text,-font.width(text)/2f,y,color,true,p.last().pose(),b,Font.DisplayMode.NORMAL,0x96071222,LightTexture.FULL_BRIGHT);
 }
 public int getViewDistance(){return 96;}
 public void render(Node n,float partial,PoseStack s,MultiBufferSource b,int packed,int overlay){
  var mc=Minecraft.getInstance();var cam=mc.gameRenderer.getMainCamera();
  double d=n.getBlockPos().distToCenterSqr(cam.getPosition());
  var m=motions.computeIfAbsent(n,k->new Motion());double t=n.getLevel().getGameTime()+partial;
  double delta=Math.max(0,Math.min(2,t-m.last));m.last=t;
  m.charge+=(float)(((n.charging?1:0)-m.charge)*(1-Math.exp(-delta*.45)));
  m.angle=(m.angle+delta*(.009+.118*m.charge))%(Math.PI*200);
  float a=(float)m.angle,q=m.charge;
  boolean on=n.target!=null;
  int c= !on?0xb4bbc4:n.violet?0xb96bff:0x38e8ff,k=!on?0xe6e6e6:n.violet?0x7ce8ff:0xffd86b;
  float l=on?.76f+.24f*q:.32f;
  s.pushPose();s.translate(.5,0,.5);
  ring(s,b,Glow.OUT,.03f,2,-a,c,l);ring(s,b,Glow.IN,.08f,1.53f,a*1.6f,k,l);
  if(q>.025){
   ring(s,b,Glow.OUT,.045f,2,-a,c,q*.65f);
   var v=b.getBuffer(Glow.BEAM);
   for(int i=0;i<16;i++){
    double angle=i*Math.PI/8+a;float x=(float)Math.cos(angle),z=(float)Math.sin(angle);
    s.pushPose();s.translate(1.35*x,.05,1.35*z);s.mulPose(Axis.YP.rotation((float)-angle));
    var p=s.last();float h=3.5f*q;
    point(v,p,0,0,-.42f,0,1,c,.65f*q);point(v,p,0,0,.42f,1,1,c,.65f*q);
    point(v,p,-.98f,h,.2f,1,0,k,q);point(v,p,-.98f,h,-.2f,0,0,k,q);s.popPose();
   }
  }
  if(d<2304){
   var v=b.getBuffer(Glow.STAR);
   for(int i=0;i<(q>.05?52:16);i++){
    boolean spiral=i>=16;float f=(float)((t*(spiral?.04:.012)+i*.618)%1);
    double theta=spiral?a*2+f*7+i%2*Math.PI:i*2.4-a;
    float r=spiral?1.6f-f:1.74f;
    spark(s,v,r*(float)Math.cos(theta),.08f+f*(spiral?3:.95f),r*(float)Math.sin(theta),.055f+.055f*f,i%2==0?c:k,(float)Math.sin(f*Math.PI)*(spiral?q:l));
   }
  }
  Long start=pulses.get(n.getBlockPos());
  if(start!=null){
   if(start<0){if(System.nanoTime()+start>3000000000L){pulses.remove(n.getBlockPos());start=1L;}else{start=System.nanoTime();pulses.put(n.getBlockPos(),start);}}
   float f=(System.nanoTime()-start)/900000000f;
   if(f<1){ring(s,b,Glow.OUT,.12f+f*.4f,1+2*f,a,k,1-f);ring(s,b,Glow.IN,.2f+f,2.7f*f,-a,c,1-f);}
   else pulses.remove(n.getBlockPos());
  }
  if(d<=484){
   s.translate(0,2.36,0);s.mulPose(cam.rotation());s.scale(-.021f,-.021f,.021f);
   label(mc.font,s,b,"✦ "+n.name+" ✦",-11,0xff000000|c);
   label(mc.font,s,b,on?"⇄ 通往："+n.dest:"⚠ 尚未链接目标",1,0xffedf4ff);
  }
  s.popPose();
 }
}

```

### src/main/java/sky/Glow.java

```java

package sky;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;

class Glow extends RenderType {
 private Glow(String n,VertexFormat f,VertexFormat.Mode m,int size,boolean a,boolean b,Runnable r,Runnable s){super(n,f,m,size,a,b,r,s);}
 // Alpha-weighted additive avoids white rectangles on transparent PNG pixels.
 static final TransparencyStateShard ADD=new TransparencyStateShard("skyportal_additive",()->{
  RenderSystem.enableBlend();
  RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
 },()->{RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();});
 static RenderType texture(String key){
  return texture(key,false);}
 static RenderType texture(String key,boolean through){
  return create("skyportal_"+key+through,DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,4096,false,false,
   CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
   .setTextureState(new TextureStateShard(new ResourceLocation("skyportal","textures/fx/"+key+".png"),true,false))
   .setDepthTestState(through?NO_DEPTH_TEST:LEQUAL_DEPTH_TEST).setTransparencyState(ADD).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).setOverlayState(OVERLAY).createCompositeState(false));
 }
 static final RenderType TRACE=texture("array_outer",true),OUT=texture("array_outer"),IN=texture("array_inner"),BEAM=texture("beam_gradient"),STAR=texture("star");
}

```

### src/main/java/sky/Index.java

```java

package sky;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

class Index extends SavedData {
 final Map<BlockPos,String> entries=new LinkedHashMap<>();
 static Index of(ServerLevel w){return w.getDataStorage().computeIfAbsent(Index::read,Index::new,"skyportal_index");}
 static Index read(CompoundTag t){
  Index i=new Index();
  for(Tag tag:t.getList("nodes",10)){CompoundTag n=(CompoundTag)tag;i.entries.put(BlockPos.of(n.getLong("pos")),n.getString("text"));}
  return i;
 }
 public CompoundTag save(CompoundTag t){
  ListTag list=new ListTag();
  entries.forEach((p,text)->{CompoundTag n=new CompoundTag();n.putLong("pos",p.asLong());n.putString("text",text);list.add(n);});
  t.put("nodes",list);return t;
 }
 void remove(BlockPos p){entries.remove(p);setDirty();}
 void put(Node n){
  String text=n.name+" @ "+n.getBlockPos().toShortString()+(n.target==null?" · 未链接":" ⇄ "+n.dest+" @ "+n.target.toShortString());
  if(!text.equals(entries.put(n.getBlockPos(),text)))setDirty();
 }
}

```

### src/main/java/sky/Linker.java

```java

package sky;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;

class Linker extends Item {
 Linker(){super(new Properties().stacksTo(1));}
 public InteractionResult useOn(UseOnContext c){
  var p=c.getPlayer();
  if(p==null||!p.isCreative()||!(c.getLevel().getBlockEntity(c.getClickedPos()) instanceof Node b))return InteractionResult.PASS;
  if(!(c.getLevel() instanceof ServerLevel w))return InteractionResult.SUCCESS;
  var stack=c.getItemInHand();var t=stack.getOrCreateTag();
  String dim=w.dimension().location().toString(),msg;
  if(p.isShiftKeyDown()){
   b.change(b.name,!b.violet);msg=b.violet?"星辉紫":"青金色";
  }else if(!t.hasUUID("First")||!dim.equals(t.getString("World"))){
   t.putUUID("First",b.id);t.putLong("Pos",b.getBlockPos().asLong());t.putString("World",dim);
   msg="已选中 "+b.name+" · 再右键另一座法阵";
  }else{
   Node a=Node.get(w,BlockPos.of(t.getLong("Pos")));
   if(a==null||!a.id.equals(t.getUUID("First")))msg="起点已失效，请重新选择";
   else if(a==b)msg="已取消选择";
   else{a.link(b);msg="已双向链接 "+a.name+" ⇄ "+b.name;}
   t.remove("First");t.remove("World");t.remove("Pos");
  }
  p.sendSystemMessage(Component.literal(msg));return InteractionResult.CONSUME;
 }
}

```

### src/main/java/sky/Net.java

```java

package sky;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.Optional;
class Net {
 static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation("skyportal","effects"),()->"1","1"::equals,"1"::equals);
 record Flash(BlockPos pos,boolean violet){}
 static void init(){
  CHANNEL.registerMessage(0,Flash.class,(m,b)->{b.writeBlockPos(m.pos);b.writeBoolean(m.violet);},
   b->new Flash(b.readBlockPos(),b.readBoolean()),(m,c)->{
    c.get().enqueueWork(()->Effects.flash(m));c.get().setPacketHandled(true);
   },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
 }
 static void burst(ServerLevel w,Node n,ServerPlayer p,boolean arrive){
  BlockPos q=n.getBlockPos();
  for(ServerPlayer a:w.players())if((arrive&&a==p)||q.distToCenterSqr(a.position())<96*96)
   CHANNEL.send(PacketDistributor.PLAYER.with(()->a),new Flash(q,n.violet));
  w.playSound(null,q,SoundEvents.ENDERMAN_TELEPORT,SoundSource.PLAYERS,.65f,1.35f);
  w.playSound(null,q,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1.8f,1.15f);
 }
}

```

### src/main/java/sky/Node.java

```java

package sky;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import java.util.*;

public class Node extends BlockEntity {
 String name="星轨之门",dest="";
 BlockPos target;
 boolean violet,charging;
 UUID id=UUID.randomUUID(),pair;
 public Node(BlockPos p,BlockState s){super(Sky.NODE.get(),p,s);}
 public AABB getRenderBoundingBox(){return new AABB(worldPosition).inflate(3,4,3);}
 static final Set<Node> nearby=Collections.newSetFromMap(new WeakHashMap<>());
 public void onLoad(){if(level.isClientSide)nearby.add(this);super.onLoad();if(level instanceof ServerLevel w)Index.of(w).put(this);}
 protected void saveAdditional(CompoundTag t){
  super.saveAdditional(t);t.putString("Name",name);t.putString("Destination",dest);
  t.putBoolean("Violet",violet);t.putUUID("Identity",id);
  if(target!=null&&pair!=null){t.putLong("Target",target.asLong());t.putUUID("Pair",pair);}
 }
 public void load(CompoundTag t){
  super.load(t);name=t.getString("Name");dest=t.getString("Destination");violet=t.getBoolean("Violet");
  if(t.hasUUID("Identity"))id=t.getUUID("Identity");
  pair=t.hasUUID("Pair")?t.getUUID("Pair"):null;
  target=pair==null?null:BlockPos.of(t.getLong("Target"));charging=t.getBoolean("Charging");
 }
 public CompoundTag getUpdateTag(){var t=saveWithoutMetadata();t.putBoolean("Charging",charging);return t;}
 public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
 void sync(){if(level instanceof ServerLevel w){setChanged();Index.of(w).put(this);w.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}}
 void charge(boolean b){if(b!=charging){charging=b;sync();}}
 static Node get(ServerLevel w,BlockPos p){
  if(p==null||!w.isInWorldBounds(p))return null;
  w.getChunk(p.getX()>>4,p.getZ()>>4);
  return w.getBlockEntity(p) instanceof Node n?n:null;
 }
 Node peer(){
  if(target==null)return null;
  Node n=get((ServerLevel)level,target);
  return n!=null&&worldPosition.equals(n.target)&&pair.equals(n.pair)?n:null;
 }
 void clear(){target=null;dest="";pair=null;charging=false;sync();}
 void unlink(){Node n=peer();clear();if(n!=null)n.clear();}
 void link(Node n){
  if(n==this||n.level!=level)return;
  unlink();n.unlink();target=n.worldPosition;n.target=worldPosition;
  pair=n.pair=UUID.randomUUID();dest=n.name;n.dest=name;n.violet=violet;sync();n.sync();
 }
 void change(String label,boolean style){
  name=label;violet=style;Node n=peer();
  if(n!=null){n.violet=style;n.dest=name;n.sync();}sync();
 }
}

```

### src/main/java/sky/Pad.java

```java

package sky;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.server.level.ServerLevel;

public class Pad extends Block implements EntityBlock {
 public Pad(){super(Properties.of().strength(-1,3600000).noCollission().noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(s->6).sound(SoundType.AMETHYST));}
 public RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
 public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return box(0,0,0,16,2,16);}
 public boolean canSurvive(BlockState s,LevelReader l,BlockPos p){return l.getBlockState(p.below()).isFaceSturdy(l,p.below(),Direction.UP);}
 public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Node(p,s);}
 public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
  if(!next.is(this)&&l instanceof ServerLevel w){
   if(l.getBlockEntity(p) instanceof Node n)n.unlink();
   Index.of(w).remove(p);
  }
  super.onRemove(s,l,p,next,moving);
 }
}

```

### src/main/java/sky/Rules.java

```java

package sky;
/** Deterministic server timing. The charge belongs to a single entrant and pair. */
public final class Rules {
 public static final int CHARGE=20,COOLDOWN=60,PROTECTION=30;
 public static boolean within(double dx,double dy,double dz){
  return dx*dx+dz*dz<=3.24+1e-9&&dy>=-.200000001&&dy<=2;
 }
 public static final class Clock {
  int ticks;
  public int step(boolean inside){return ticks=inside?ticks+1:0;}
 }
}

```

### src/main/java/sky/Sky.java

```java

package sky;

import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;

@Mod("skyportal")
public class Sky {
 static final DeferredRegister<Block> B=DeferredRegister.create(ForgeRegistries.BLOCKS,"skyportal");
 static final DeferredRegister<Item> I=DeferredRegister.create(ForgeRegistries.ITEMS,"skyportal");
 static final DeferredRegister<BlockEntityType<?>> E=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,"skyportal");
 public static final RegistryObject<Pad> PAD=B.register("portal_array",Pad::new);
 public static final RegistryObject<BlockEntityType<Node>> NODE=E.register("portal_array",()->BlockEntityType.Builder.of(Node::new,PAD.get()).build(null));
 static final RegistryObject<Item> ITEM=I.register("portal_array",()->new BlockItem(PAD.get(),new Item.Properties()));
 static final RegistryObject<Item> WAND=I.register("portal_linker",Linker::new);
 public Sky(){
  var bus=FMLJavaModLoadingContext.get().getModEventBus();
  B.register(bus); I.register(bus); E.register(bus);
  bus.addListener(this::tab);
  MinecraftForge.EVENT_BUS.register(Transit.class);
  Net.init();
 }
 void tab(BuildCreativeModeTabContentsEvent e){
  if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES){e.accept(ITEM.get());e.accept(WAND.get());}
 }
}

```

### src/main/java/sky/Transit.java

```java

package sky;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import static net.minecraft.commands.Commands.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import java.util.*;

public class Transit {
 static final Map<UUID,State> active=new HashMap<>();

 static class State {Node node;UUID key;final Rules.Clock clock=new Rules.Clock();}
 static void msg(ServerPlayer p,String s){p.displayClientMessage(Component.literal(s),true);}
 static boolean in(ServerPlayer p,Node n){
  var b=n.getBlockPos();double x=p.getX()-b.getX()-.5,z=p.getZ()-b.getZ()-.5,y=p.getY()-b.getY();
  return n.getLevel()==p.level()&&!n.isRemoved()&&Rules.within(x,y,z);
 }
 static Node near(ServerPlayer p,boolean linked){
  ServerLevel w=p.serverLevel();Node best=null;double min=Double.MAX_VALUE;
  for(BlockPos b:Index.of(w).entries.keySet()){
   double d=b.distToCenterSqr(p.position());
   if(d<6&&d<min&&w.hasChunkAt(b)&&w.getBlockEntity(b) instanceof Node n&&(!linked||n.target!=null)&&in(p,n)){best=n;min=d;}
  }return best;
 }
 static void reset(ServerPlayer p,boolean notify){
  State s=active.remove(p.getUUID());
  if(s!=null){
   s.clock.step(false);
   if(active.values().stream().noneMatch(v->v.node==s.node)&&!s.node.isRemoved())s.node.charge(false);
   if(notify)msg(p,"§7已取消传送");
  }
 }
 @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)reset(p,false);}
 @SubscribeEvent public static void stop(ServerStoppedEvent e){active.clear();}
 static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
 static void revoke(ServerPlayer p){p.getPersistentData().remove("SkyShield");}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(AttackEntityEvent e){
  if(e.getEntity() instanceof ServerPlayer p)revoke(p);
 }
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void damage(LivingAttackEvent e){
  if(e.getSource().getEntity() instanceof ServerPlayer a&&a!=e.getEntity())revoke(a);
  if(e.getEntity() instanceof ServerPlayer p&&p.getPersistentData().getLong("SkyShield")>now(p))e.setCanceled(true);
 }
 @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
  if(!p.isAlive()||p.isSpectator()){reset(p,false);return;}
  var tag=p.getPersistentData();long time=now(p);
  Node n=near(p,true); State s=active.get(p.getUUID());
  if(s!=null&&(s.node!=n||!s.key.equals(n.pair))){reset(p,true);s=null;}
  if(n==null){tag.remove("SkyExit");return;}
  long left=tag.getLong("SkyReady")-time;
  if(left>0){
   if(left<=30&&time%2==0)msg(p,"§c传送阵冷却中："+seconds(left));
   return;
  }
  if(tag.hasUUID("SkyExit")&&tag.getUUID("SkyExit").equals(n.id)){
   if(time%30==0)msg(p,"§7离开阵心后可再次传送");return;
  }
  if(s==null){s=new State();s.node=n;s.key=n.pair;active.put(p.getUUID(),s);n.charge(true);}
  int ticks=s.clock.step(true);
  if(ticks<Rules.CHARGE){
   int k=ticks/2;
   msg(p,"§b✦ 正在传送至 §f["+n.dest+"] §e"+seconds(20-ticks)+" §b"+"█".repeat(k)+"§7"+"░".repeat(10-k));return;
  }
  reset(p,false);
  Node b=n.peer();
  if(b==null){n.clear();msg(p,"§c目标已失效");return;}
  var w=p.serverLevel();BlockPos q=b.getBlockPos();
  double x=q.getX()+.5,y=q.getY()+.25,z=q.getZ()+.5;
  if(!w.getWorldBorder().isWithinBounds(q)||!b.getBlockState().canSurvive(w,q)||
     !w.noCollision(p,new AABB(x-.3,y,z-.3,x+.3,y+1.8,z+.3))||!w.getFluidState(q.above()).isEmpty()){
   msg(p,"§c目标落点受阻");tag.putUUID("SkyExit",n.id);return;
  }
  tag.putLong("SkyReady",time+Rules.COOLDOWN);tag.putLong("SkyShield",time+Rules.PROTECTION);tag.putUUID("SkyExit",b.id);
  Net.burst(w,n,p,false);
  p.stopRiding();if(p.isFallFlying())p.stopFallFlying();
  p.teleportTo(w,x,y,z,p.getYRot(),p.getXRot());
  p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;
  Net.burst(w,b,p,true);
  msg(p,"§a✦ 已抵达 §f["+b.name+"] §7(1.5秒护盾保护)");
 }
 static String seconds(long t){return String.format(Locale.ROOT,"%.1fs",t/20.0);}
 @SubscribeEvent public static void commands(RegisterCommandsEvent e){
  var root=literal("skyportal").requires(s->s.hasPermission(2));
  root.then(literal("list").executes(c->{
   var values=Index.of(c.getSource().getLevel()).entries.values();
   c.getSource().sendSystemMessage(Component.literal("本维度法阵："+values.size()));
   for(String text:values)c.getSource().sendSystemMessage(Component.literal(text));return values.size();
  }));
  root.then(literal("name").then(argument("label",StringArgumentType.greedyString()).executes(c->manage(c.getSource(),"name",StringArgumentType.getString(c,"label")))));
  var style=literal("style");
  for(String mode:new String[]{"sky_gold","star_violet"})style.then(literal(mode).executes(c->manage(c.getSource(),"style",mode)));
  root.then(style);root.then(literal("unlink").executes(c->manage(c.getSource(),"unlink","")));e.getDispatcher().register(root);
 }
 static int manage(CommandSourceStack s,String op,String arg)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  var p=s.getPlayerOrException();var w=s.getLevel();var eye=p.getEyePosition();
  var hit=w.clip(new ClipContext(eye,eye.add(p.getLookAngle().scale(8)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  Node n=hit.getType()==HitResult.Type.BLOCK&&w.getBlockEntity(hit.getBlockPos()) instanceof Node a?a:near(p,false);
  if(n==null){s.sendFailure(Component.literal("请指向或站在法阵上"));return 0;}
  if(op.equals("unlink"))n.unlink();
  else if(op.equals("style"))n.change(n.name,arg.equals("star_violet"));
  else if(arg.isBlank()||arg.length()>48){s.sendFailure(Component.literal("名称限 1 到 48 个字符"));return 0;}
  else n.change(arg.trim(),n.violet);
  s.sendSystemMessage(Component.literal("已更新 "+n.name+" · "+(n.violet?"星辉紫":"青金色")));return 1;
 }
}

```

### src/main/java/sky/Wayfinder.java

```java

package sky;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="skyportal", value=Dist.CLIENT)
public class Wayfinder {
 @SubscribeEvent public static void draw(RenderLevelStageEvent e){
  if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
  Minecraft mc=Minecraft.getInstance();
  if(mc.level==null||mc.player==null||mc.options.hideGui)return;
  var s=e.getPoseStack();var cam=e.getCamera();var eye=cam.getPosition();
  var buffers=mc.renderBuffers().bufferSource();boolean drawn=false;
  for(Node n:Node.nearby){
   if(n.isRemoved()||n.getLevel()!=mc.level)continue;
   Vec3 center=Vec3.atBottomCenterOf(n.getBlockPos());
   double dist=center.distanceTo(eye);
   if(dist>32||dist<2)continue;
   boolean hidden=mc.level.clip(new ClipContext(eye,center.add(0,.22,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player)).getType()==HitResult.Type.BLOCK;
   int tint=n.target==null?0xcad2de:n.violet?0xc389ff:0x38e8ff;
   float fade=(float)Math.min(1,(32-dist)/5);
   if(fade<.09)continue;
   Vec3 v=center.subtract(eye);s.pushPose();s.translate(v.x,v.y,v.z);
   if(hidden)Effects.ring(s,buffers,Glow.TRACE,.06f,2f,-(mc.level.getGameTime()%3600+e.getPartialTick())*.01f,tint,.68f*fade);
   s.translate(0,3.12,0);s.mulPose(cam.rotation());
   float scale=(float)Math.max(.024,dist*.0018);s.scale(-scale,-scale,scale);
   String text=(hidden||dist>21)?"◆ "+n.name+" → "+(n.target==null?"未链接":n.dest):"◆";
   mc.font.drawInBatch(text,-mc.font.width(text)/2f,-5,(int)(235*fade)<<24|tint,false,s.last().pose(),buffers,Font.DisplayMode.SEE_THROUGH,hidden?0x80071423:0,LightTexture.FULL_BRIGHT);
   s.popPose();drawn=true;
  }
  if(drawn)buffers.endBatch();
 }
}

```

## 5. 打包和搭建

### build-skyportal.bat

```text

@echo off
cd /d "%~dp0"
python generate_assets.py || exit /b 1
call gradlew.bat build || exit /b 1
java -ea -cp build/libs/skyportal-1.0.0.jar Check.java

```

# 星轨之门 · Skyportal 1.0.0

Minecraft Java 1.20.1 · Forge 47.4.10 · Java 17 · Official Mojang Mappings

## 运行与构建

客户端与服务器均需安装同一版本的 `skyportal-1.0.0.jar`。单人游戏只需在对应版本的 mods 目录安装一份。完整重启客户端或服务器，不支持热加载。安装包不自动改写其他存档。

1. 设置 JAVA_HOME 指向 JDK 17，确保 java 在 PATH 内。使用 Python 3.10 或更高版本，首次可运行 `python -m pip install Pillow`。
2. Windows 双击 `build-skyportal.bat`。也可在项目根目录依次运行下列指令。PNG 已随源码提供，只编译时可以跳过素材生成。首次联网构建需下载 Gradle 和 Forge 依赖。

```sh
python generate_assets.py
./gradlew build
java -ea -cp build/libs/skyportal-1.0.0.jar Check.java
```

Windows PowerShell 可改用 `.\gradlew.bat build`。Linux 解压后如有必要先执行 `chmod +x gradlew`。产物在 build/libs。Check.java 测试几何与计时，不会启动游戏。

## 地图搭建

创造模式在工具栏找星轨传送阵和法阵链接杖，或由管理员执行下列命令。为一个核心留出 5×5 平整地面和至少四格净空。右键地面放置。准星对准中央一格底部，或站在阵里改名。

```mcfunction
/give @s skyportal:portal_array 2
/give @s skyportal:portal_linker
/skyportal name 东境空岛 · 登天阵
/skyportal style sky_gold
/skyportal style star_violet
/skyportal list
/skyportal unlink
```

- 每端独立命名。用杖右键 A，再右键 B，第一端的主题应用到两端。再次选中 A 可以取消选择。换绑会解除原有双方的链接。
- Shift + 右键切换主题，配对后两端同步。未配对时只显示灰白微光。链接杖仅创造可用，管理命令要求权限等级 2。
- 同维度使用。踏入 1.8 格内停留 20 个服务器 tick，脚部高度差限 -0.2 到 +2 格。离开取消。落点为中心上方 0.25 格，目标不安全时离阵重试。
- 抵达后前 30 tick 显示护盾提示，随后显示冷却倒计时。个人冷却共 60 tick，离开落点阵并在冷却结束后进入才能再传。主动近战或造成归属于自己的伤害会撤销保护。直接修改生命值或绕过 Forge 伤害事件的技能不在拦截范围内。
- 创造拆除会解绑。坐标、名称、主题、链接身份由方块实体保存，按维度索引在 skyportal_index.dat。未完成蓄力在离线时取消。冷却及保护使用玩家持久数据与世界时间。远端加载为服务端同步加载，首次跨远距离可能受磁盘速度影响。
- 客户端采用实体自发光着色器、按透明度加法混合、关闭剔除和深度写入，保留深度检测。光环、光束、星芒均为渲染器几何。命令与状态同步依靠服务端，SimpleChannel 仅负责向客户端发爆发效果。

## 本机 Aurelia 专用点位

下表为核心方块坐标。源码和 JAR 不携带存档。地面阵中心约在出生点西侧 14 格和东侧 15 格。

|配色|起点 X Y Z|终点 X Y Z|
|---|---|---|
|青金|圣都西庭 14293 68 -2008|浮空圣所 13826 545 -2834|
|青金|圣都东庭 14319 67 -2012|云上树城 14881 673 -2796|
|星紫|圣所星桥 13815 545 -2827|树城星桥 14854 641 -2768|

建议先到 `/tp @s 14293.5 68 -2004.5 180 12` 附近观察。走入阵心后不要立即移动。重启后用 list 检查六端，双人测试取消、同阵先后传送、远端加载、反击撤盾和护盾结束。分别开关光影观察透明层。测试拆除请用副本。

## 回滚

退出世界。若尚无后续建设，可从版本目录 Rampart/SkyPortalInstall/backup 恢复对应四个 region 文件，并移出新增的 saves/Aurelia/data/skyportal_index.dat。level.dat 仅作留底。若已有后续建设，优先在游戏中创造拆除六个核心，避免覆盖后续改动。卸载模组前应先清理方块并备份存档。
## 直达阵和透视更新

另有两组青金直达阵，共十个端点。圣所山麓 (13827,120,-2855) ↔ 圣所天阶 (13827,545,-2855)，树城林谷 (14859,88,-2796) ↔ 树城云台 (14859,673,-2796)。每处均设双面发光路标。路标是本存档的实体装饰，手动改名、换绑或拆阵后请同步调整路牌。客户端 32 格内可看到穿墙标记，遮挡时增加透视阵纹，F1 可隐藏引导。旧版说明中的六端现为十端。本次更新前备份位于 Rampart/Sky2/backup。
