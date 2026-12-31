package pvp.damagepop;

import java.lang.reflect.Method;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.ForgeRegistries;

/** The damage feed labels evidence, not the shooter's inventory at impact. */
record FeedSource(String name, String key) {
    private static final java.util.regex.Pattern CONTROLS = java.util.regex.Pattern.compile("\\p{Cntrl}");
    private static final java.util.regex.Pattern KEYS = java.util.regex.Pattern.compile("[a-zA-Z0-9_.:/-]+");
    static final FeedSource UNKNOWN = new FeedSource("", "");
    private static final String SHOT_KEY="damagepop:launch_key", SHOT_NAME="damagepop:launch_name";
    private static final StackWalker WALK = StackWalker.getInstance();

    FeedSource {
        name = text(name, 48);
        key = key != null && key.length() <= 160 && KEYS.matcher(key).matches() ? key : "";
    }
    private static String text(String s, int max) {
        if (s == null) return "";
        String value = CONTROLS.matcher(Objects.toString(ChatFormatting.stripFormatting(s),"")).replaceAll(" ").strip();
        if(value.length()<=max)return value;
        int end=Character.isHighSurrogate(value.charAt(max-1))?max-1:max;
        return value.substring(0,end);
    }
    private static FeedSource named(String value){return new FeedSource(value, "");}
    private static FeedSource key(String key,String fallback){return new FeedSource(fallback,key);}
    private static FeedSource item(ItemStack stack) {
        if(stack.hasCustomHoverName())return named(stack.getHoverName().getString());
        return key(stack.getItem().getDescriptionId(stack),stack.getHoverName().getString());
    }
    private static FeedSource id(String weapon) {
        if(weapon==null)return UNKNOWN;
        if(weapon.startsWith("tacz:weapon/")){
            String[] ids=weapon.substring(12).split("/",2);
            if(ids.length==2)return key(ids[0]+".gun."+ids[1]+".name", ids[1].replace('_',' '));
            return UNKNOWN;
        }
        ResourceLocation id=ResourceLocation.tryParse(weapon);
        Item it=id==null?null:ForgeRegistries.ITEMS.getValue(id);
        return it==null||it==Items.AIR?UNKNOWN:item(it.getDefaultInstance());
    }
    // Inspect synchronous caller only, not arbitrary parent attack frames (e.g. retaliation).
    private static boolean realVanillaSwing() {
        return WALK.walk(s->{
            var it=s.limit(48).iterator();boolean seenHurt=false;
            while(it.hasNext()){
                var f=it.next();String c=f.getClassName(),m=f.getMethodName();
                if(c.startsWith("net.minecraft.")&&(m.equals("hurt")||m.equals("m_6469_"))){seenHurt=true;continue;}
                if(seenHurt)return c.equals("net.minecraft.world.entity.player.Player")&&(m.equals("attack")||m.equals("m_5706_"));
            }
            return false;
        });
    }
    // Native bow/crossbow arrow carries this small immutable label through weapon swaps and world saves.
    // Only classify a fresh vanilla arrow while its own native launcher is on the creation stack.
    static void recordLaunch(AbstractArrow arrow,ServerPlayer owner){
        if(arrow.getType()!=EntityType.ARROW && arrow.getType()!=EntityType.SPECTRAL_ARROW)return;
        var data=arrow.getPersistentData();
        if(data.contains(SHOT_NAME)||data.contains(SHOT_KEY))return;
        Item family=WALK.walk(s->s.limit(40).filter(f->{
            String c=f.getClassName(),m=f.getMethodName();
            return c.equals("net.minecraft.world.item.BowItem")&&(m.equals("releaseUsing")||m.equals("m_5551_"))
                ||c.equals("net.minecraft.world.item.CrossbowItem")&&(m.equals("performShooting")||m.equals("m_40887_"));
        }).findFirst().map(f->f.getClassName().endsWith(".BowItem")?Items.BOW:Items.CROSSBOW).orElse(null));
        if(family==null)return;
        ItemStack used=owner.getUseItem();
        // Bow release occurs before vanilla clears the active stack. Crossbow shooting need not have one.
        FeedSource label=family==Items.BOW&&!used.isEmpty()&&used.getItem() instanceof BowItem?item(used):item(family.getDefaultInstance());
        data.putString(SHOT_NAME,label.name());data.putString(SHOT_KEY,label.key());
    }
    private static final ClassValue<java.util.Optional<Method>> EPIC_USED=new ClassValue<>(){
        protected java.util.Optional<Method> computeValue(Class<?> cls){
            try{return java.util.Optional.of(cls.getMethod("getUsedItem"));}
            catch(ReflectiveOperationException|LinkageError e){return java.util.Optional.empty();}
        }
    };
    static FeedSource resolve(String skill, DamageSource src, LivingEntity target, ServerPlayer owner, boolean integrated) {
        if(skill!=null&&!skill.isBlank())return named(skill);
        if(src==null||owner==null||target==null||owner==target)return UNKNOWN;
        Entity direct=src.getDirectEntity();
        if(src.getEntity()==owner&&direct==owner){
            if(src.getClass().getName().equals("yesman.epicfight.world.damagesource.EpicFightDamageSource")){
                var m=EPIC_USED.get(src.getClass());
                try{if(m.isPresent()&&m.get().invoke(src) instanceof ItemStack used&&!used.isEmpty())return item(used);}
                catch(ReflectiveOperationException|LinkageError ignored){}
            }
            if(src.getClass()==DamageSource.class && src.is(DamageTypes.PLAYER_ATTACK)&&realVanillaSwing()){
                var held=owner.getMainHandItem();
                return held.isEmpty()?key("damagepop.source.unarmed","Unarmed"):item(held);
            }
        }
        // Maps registered damage types, projectiles, actual call-sites and per-bullet TaCZ gun IDs.
        if(integrated){
            FeedSource weapon=id(PvpBattleBridge.weapon(src,target,owner));
            if(!weapon.equals(UNKNOWN))return weapon;
        }
        if(direct!=null&&direct!=owner){
            var data=direct.getPersistentData();
            for(String tag:new String[]{"pvp_skill_name","pvp_weapon_name"}){
                if(!data.getString(tag).isBlank())return named(data.getString(tag));
            }
            if(direct instanceof AbstractArrow && data.contains(SHOT_NAME))
                return new FeedSource(data.getString(SHOT_NAME),data.getString(SHOT_KEY));
            // Shots without exact weapon metadata identify the projectile itself, never a held bow.
            if(direct instanceof Projectile || direct instanceof OwnableEntity){
                var type=direct.getType();return key(type.getDescriptionId(),type.getDescription().getString());
            }
        }
        return UNKNOWN;
    }
    static String present(String literal,String translation,String fallback){
        if(translation!=null&&!translation.isBlank())
            return Component.translatableWithFallback(translation,literal==null||literal.isBlank()?translation:literal).getString();
        return literal!=null&&!literal.isBlank()?literal:Component.translatable(fallback).getString();
    }
}
