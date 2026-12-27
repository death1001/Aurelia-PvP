package pvp.eclipseking;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import net.minecraftforge.event.entity.player.PlayerEvent;

@GameTestHolder("eclipseking")
@PrefixGameTestTemplate(false)
public final class TrialChecks {
    static FakePlayer actor(GameTestHelper h) {
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"TrialKing"));
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(h.absolutePos(new net.minecraft.core.BlockPos(0,6,0)).getCenter());
        var inv=p.getInventory();
        inv.selected=4;
        for (int i=0;i<36;i++) inv.setItem(i,new ItemStack(Items.DIAMOND,i+1));
        inv.setItem(36,new ItemStack(Items.IRON_BOOTS));
        inv.setItem(37,new ItemStack(Items.GOLDEN_LEGGINGS));
        inv.setItem(38,new ItemStack(Items.ELYTRA));
        inv.setItem(39,new ItemStack(Items.CARVED_PUMPKIN));
        inv.setItem(40,new ItemStack(Items.SHIELD));
        inv.getItem(40).getOrCreateTag().putString("token","试验");
        p.addTag("pvp_class_archer");
        p.addTag("pvp_keystone_archer_sniper");
        p.addTag("al_t1");
        return p;
    }
    static void check(boolean ok,String message) {
        if (!ok) throw new AssertionError(message);
    }

    @GameTest(template="eclipsekit")
    public static void clearance(GameTestHelper h) {
        var p=actor(h);
        var before=p.getInventory().save(new ListTag());
        var roof=p.blockPosition().above(2);
        h.getLevel().setBlockAndUpdate(roof,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        try {
            check(Transformation.begin(p,null,false)!=null,"low ceiling");
            check(!Transformation.pending(p) && p.getBbHeight()==1.8f &&
                before.equals(p.getInventory().save(new ListTag())),"unchanged when blocked");
        } finally {
            h.getLevel().removeBlock(roof,false);
        }
        h.succeed();
    }

    @GameTest(template="eclipsekit")
    public static void repeated(GameTestHelper h) {
        var p=actor(h);
        var inv=p.getInventory();
        var reward=new AttributeModifier(UUID.randomUUID(),"",5,AttributeModifier.Operation.ADDITION);
        var attack=p.getAttribute(Attributes.ATTACK_DAMAGE);
        attack.addTransientModifier(reward);
        Rewards.updated(p,Attributes.ATTACK_DAMAGE,java.util.List.of(reward.getId()));
        var before=inv.save(new ListTag());
        for(int n=0;n<20;n++) {
            String error=Transformation.begin(p,null,false);
            check(error==null,"begin "+error);
            check(!attack.hasModifier(reward),"skill modifier");
            check(p.getBbHeight()==3 && p.getEyeHeight()==2.65f,"dimensions");
            check(Transformation.active(p)&&Transformation.intact(p),"kit");
            check(p.getTags().contains("al_t1")&&!p.getTags().contains("pvp_class_archer"),"tag");
            check(Transformation.begin(p,null,false)!=null,"double");
            check(!p.getMainHandItem().getItem().onDroppedByPlayer(p.getMainHandItem(),p),"drop");
            check(Transformation.end(p)==null,"end");
            check(Transformation.end(p)!=null,"double restore");
            check(p.getBbHeight()==1.8f,"size restored");
            check(attack.hasModifier(reward),"attribute restore");
            check(inv.selected==4 && before.equals(inv.save(new ListTag())),"inventory");
            check(p.getTags().contains("pvp_keystone_archer_sniper") && !Transformation.pending(p),"cleanup");
        }
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void authority(GameTestHelper h) {
        for (var hand:InteractionHand.values()) {
            var p=actor(h);
            p.setItemInHand(hand,new ItemStack(EclipseKing.AUTHORITY.get()));
            p.inventoryMenu.setCarried(new ItemStack(Items.EMERALD));
            check(Transformation.begin(p,hand,true)!=null && !p.getItemInHand(hand).isEmpty(),"cursor");
            p.inventoryMenu.setCarried(ItemStack.EMPTY);
            check(Transformation.begin(p,hand,true)==null,"activation");
            new Guards().logout(new PlayerEvent.PlayerLoggedOutEvent(p));
            check(p.getItemInHand(hand).isEmpty() && !Transformation.pending(p),"consume once");
        }
        h.succeed();
    }
    @GameTest(template="eclipsekit")
    public static void invalidSnapshot(GameTestHelper h) {
        var p=actor(h);
        var before=p.getInventory().save(new ListTag());
        check(Transformation.begin(p,null,false)==null,"begin");
        var tx=p.getPersistentData().getCompound(Transformation.KEY);
        var entries=tx.getList("inventory",Tag.TAG_COMPOUND);
        entries.add(entries.get(0).copy());
        check(Transformation.end(p)!=null && Transformation.intact(p),"duplicate slot must quarantine");
        entries.remove(entries.size()-1);
        tx.putString("phase","RESTORING");
        new Guards().login(new PlayerEvent.PlayerLoggedInEvent(p));
        check(!Transformation.pending(p) && before.equals(p.getInventory().save(new ListTag())),"interrupted replay");
        h.succeed();
    }

    @GameTest(template="eclipsekit")
    public static void journal(GameTestHelper h) {
        var p=actor(h);
        var before=p.getInventory().save(new ListTag());
        check(Transformation.begin(p,null,false)==null,"start");
        var saved=p.getPersistentData().copy();
        var tx=saved.getCompound(Transformation.KEY);
        tx.putUUID("owner",UUID.randomUUID());
        p.getPersistentData().put(Transformation.KEY,tx);
        check(Transformation.end(p)!=null && Transformation.pending(p),"foreign");
        tx.putUUID("owner",p.getUUID());
        new Guards().login(new PlayerEvent.PlayerLoggedInEvent(p));
        check(before.equals(p.getInventory().save(new ListTag())) && !Transformation.pending(p),"restore");
        check(Transformation.begin(p,null,false)==null,"restart");
        new Guards().death(new net.minecraftforge.event.entity.living.LivingDeathEvent(p,p.damageSources().generic()));
        check(before.equals(p.getInventory().save(new ListTag())) && !Transformation.pending(p),"death policy");
        h.succeed();
    }
}
