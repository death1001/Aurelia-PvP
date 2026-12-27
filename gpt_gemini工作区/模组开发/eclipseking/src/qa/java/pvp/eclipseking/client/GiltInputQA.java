package pvp.eclipseking.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

public final class GiltInputQA {
 public static void verify(){
  String[] names={"alexweapon.skill_1","alexweapon.skill_2","alexweapon.skill_3",
                  "classskills.slot_2","classskills.slot_1","classskills.slot_3"};
  for(var key:Minecraft.getInstance().options.keyMappings)
   if(key.getName().startsWith("key.eclipseking."))throw new AssertionError("duplicate binding");
  for(int i=0;i<6;i++){
   var key=HalberdKeys.slot(i);
   if(key==null||!key.getName().equals("key."+names[i]))throw new AssertionError("slot "+i);
   var original=key.getKey();
   var changed=InputConstants.Type.KEYSYM.getOrCreate(75);
   try{
    key.setKey(changed);
    if(!HalberdKeys.same(key,changed)||!HalberdKeys.label(i).equals(key.getTranslatedKeyMessage().getString()))
     throw new AssertionError("rebind "+i);
   }finally{key.setKey(original);}
  }
  System.out.println("GILT INPUT PASS six shared mappings, no extra mappings");
 }
}
