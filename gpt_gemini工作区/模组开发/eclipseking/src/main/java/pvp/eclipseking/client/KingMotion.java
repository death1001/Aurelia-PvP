package pvp.eclipseking.client;
import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import java.util.*;

/** Editable Bedrock clips, shared by owner/observer. Times come exclusively from server snapshots. */
final class KingMotion {
    static final String[] N={"","cleave","riser","breaker","guard","counter","stomp","charge","sentence","submit","summon","totality","ascend2","ascend3"};
    static final ResourceLocation FILE=new ResourceLocation("eclipseking","animations/eclipse_king_combat.animation.json");
    record Key(float t,float x,float y,float z){}
    record Joint(Key[] rot,Key[] pos){}
    static final Map<String,Map<String,Joint>> clips=new HashMap<>();
    static Object resource;
    static void prepare(){
        var rm=Minecraft.getInstance().getResourceManager();
        if(resource==rm && !clips.isEmpty())return;
        synchronized(clips){
            if(resource==rm && !clips.isEmpty())return;
            try(var reader=rm.openAsReader(FILE)){
                var parsed=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
                var next=new HashMap<String,Map<String,Joint>>();
                for(int i=1;i<N.length;i++){
                    var bones=parsed.getAsJsonObject("animation.eclipseking."+N[i]).getAsJsonObject("bones");
                    var joints=new HashMap<String,Joint>();
                    for(var kv:bones.entrySet()){
                        var v=kv.getValue().getAsJsonObject();joints.put(kv.getKey(),new Joint(keys(v,"rotation"),keys(v,"position")));
                    }
                    next.put(N[i],joints);
                }
                clips.clear();clips.putAll(next);resource=rm;
            }catch(Exception ex){throw new IllegalStateException("Invalid eclipseking combat skeleton clips",ex);}
        }
    }
    static Key[] keys(JsonObject bone,String tag){
        if(!bone.has(tag))return new Key[0];var list=new ArrayList<Key>();
        for(var e:bone.getAsJsonObject(tag).entrySet()){var a=e.getValue().getAsJsonObject().getAsJsonArray("post");list.add(new Key(Float.parseFloat(e.getKey())*20,a.get(0).getAsFloat(),a.get(1).getAsFloat(),a.get(2).getAsFloat()));}
        list.sort(Comparator.comparingDouble(Key::t));return list.toArray(Key[]::new);
    }
    static void read(Key[] keys,float tick,Vector3f out){
        out.zero();if(keys.length==0)return;Key a=keys[0];
        for(int i=1;i<keys.length;i++){
            Key b=keys[i];if(tick<=b.t){
                float k=Mth.clamp((tick-a.t)/(b.t-a.t),0,1);k=k*k*(3-2*k);
                out.set(Mth.lerp(k,a.x,b.x),Mth.lerp(k,a.y,b.y),Mth.lerp(k,a.z,b.z));return;
            }a=b;
        }out.set(a.x,a.y,a.z);
    }
    static void sample(Key[] keys,KingPose p,int k,Vector3f v){
        float t=time(p,k);
        read(keys,t,v);
        if(k==7&&p.stop()>=0&&t<24.25f){
            var from=new Vector3f();read(keys,Math.min(23,p.stop()),from);
            read(keys,24.25f,v);v.set(from.lerp(v,KingRig.ease(23,24.25f,t)));
        }
    }
    static int kind(KingPose p){return p.shiftFrame()>=0 && p.shiftFrame()<30?(p.shiftGoal()>=3?13:12):p.royal()>=6?p.royal():p.melee();}
    static float time(KingPose p,int k){return k>=12?p.shiftFrame():k>=6?p.royalFrame():p.frame();}
    static Joint joint(int k,String n){return k>0 && k<N.length?clips.get(N[k]).get(n):null;}
    static void bone(PoseStack s,KingPose p,String n){
        int k=kind(p);if(k==0)return;Joint j=joint(k,n);if(j==null)return;
        float t=time(p,k);var v=new Vector3f();sample(j.pos,p,k,v);s.translate(-v.x/16,v.y/16,v.z/16);
        sample(j.rot,p,k,v);
        if(k==4){float impact=p.impact();if(n.equals("body"))v.x+=7*impact;else if(n.equals("elbow_l"))v.x-=17*impact;else if(n.equals("head"))v.x-=6*impact;}
        KingPose.z(s,v.z*Mth.DEG_TO_RAD);KingPose.y(s,-v.y*Mth.DEG_TO_RAD);KingPose.x(s,-v.x*Mth.DEG_TO_RAD);
    }
    static void viewBone(PoseStack s,KingPose p,software.bernie.geckolib.cache.object.GeoBone b){
        int k=kind(p);if(k==0)return;
        Joint j=joint(k,b.getName());if(j==null)return;
        float weight=b.getName().equals("elbow_r")?.18f:.29f;
        var v=new Vector3f();sample(j.rot,p,k,v);var pivot=KingRig.pivot(b);
        s.translate(pivot.x,pivot.y,pivot.z);
        KingPose.z(s,v.z*Mth.DEG_TO_RAD*weight);KingPose.y(s,-v.y*Mth.DEG_TO_RAD*weight);KingPose.x(s,-v.x*Mth.DEG_TO_RAD*weight);
        s.translate(-pivot.x,-pivot.y,-pivot.z);
    }
    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid="eclipseking",value=net.minecraftforge.api.distmarker.Dist.CLIENT,bus=net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.MOD)
    public static class Reload{
        @net.minecraftforge.eventbus.api.SubscribeEvent public static void register(net.minecraftforge.client.event.RegisterClientReloadListenersEvent e){
            e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)m->{resource=null;});
        }
    }
    static void first(PoseStack s,KingPose p){
        int k=kind(p);if(k==0)return;float t=time(p,k);var shoulder=new Vector3f();var wrist=new Vector3f();var elbow=new Vector3f();
        sample(joint(k,"arm_r").rot,p,k,shoulder);sample(joint(k,"red_grip").rot,p,k,wrist);sample(joint(k,"elbow_r").rot,p,k,elbow);
        s.translate(shoulder.z*.00155,-shoulder.x*.0012+elbow.x*.0005,-Math.min(.10,Math.abs(shoulder.x)*.0007));
        // A hand-camera rig is deliberately shorter than third-person arms. Preserve strike direction:
        // an overhead slam must finish forward/down, not leave the blade idling vertically by the HUD.
        if(k==3){float fall=KingRig.ease(10.5f,13,t)*(1-KingRig.ease(17,23,t));
            s.translate(-.06*fall,-.055*fall,-.05*fall);KingPose.x(s,-1.52f*fall);}
        if(k==1)KingPose.z(s,-.67f*KingRig.ease(3.5f,5,t)*(1-KingRig.ease(7,12,t)));
        if(k==6){float hit=KingRig.ease(7.3f,9,t)*(1-KingRig.ease(10,12,t));s.translate(0,-.075*hit,0);}
        KingPose.y(s,-wrist.y*.005f);KingPose.z(s,shoulder.z*.007f);KingPose.x(s,shoulder.x*.0035f);
    }
}