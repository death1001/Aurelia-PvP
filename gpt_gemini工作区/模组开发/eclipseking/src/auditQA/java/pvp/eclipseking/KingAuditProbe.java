package pvp.eclipseking;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.util.FakePlayer;
import java.util.UUID;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class KingAuditProbe {
    private static int checks;
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError("KingAudit: "+label);checks++;}
    private static FakePlayer actor(ServerPlayer local){
        var p=new FakePlayer(local.serverLevel(),new GameProfile(UUID.randomUUID(),"KingAuditActor"));
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(local.getX()+3.0,local.level().getMaxBuildHeight()-4.0,local.getZ()+3.0);
        String err=Transformation.equip(p,null,false,null,4);check(err==null,"transformation: "+err);return p;
    }
    public static void run(MinecraftServer server,ServerPlayer local){
        check(server==local.server && server.isSameThread(),"main logical server");checks=0;
        judgmentDuringTransition(local);incidentalCargoAndEquipment(local);
        com.mojang.logging.LogUtils.getLogger().info("[AUDIT_PASS] KING_DUEL_EDGE checks={}",checks);
    }
    private static void judgmentDuringTransition(ServerPlayer local) {
        for (int elapsed : new int[]{0,9,10,29}) {
            var p=actor(local); var r=Regalia.of(p);
            p.setHealth(r.max()*.60f);
            r.shift(false);
            for(int i=0;i<elapsed;i++){r.tick();r.shift(false);}
            int before=r.phase(); check(r.shifting() && r.target()==2,"outside shift");
            var a=p.getAttribute(Attributes.MAX_HEALTH);
            a.addTransientModifier(new AttributeModifier(CrownVitality.DUEL_ID,"judgment fixture",0,AttributeModifier.Operation.ADDITION));
            check(!r.shifting() && r.shiftAge()<0,"entry-frame input and snapshot unlocked");
            r.tick();r.shift(false);
            check(!r.d.contains("shiftStart") && r.phase()==before && r.target()==2,"no accelerated promotion or lost goal");
            check(r.begin(Regalia.Skill.Q),"legal skill accepted inside duel"); r.interrupt();
            for(int i=0;i<40;i++){r.tick();r.shift(false);}
            check(r.phase()==before && !r.shifting(),"no duel phase change");
            a.removeModifier(CrownVitality.DUEL_ID);
            int roars=0;
            for(int i=0;i<40;i++){r.tick();if(r.shift(false)>0)roars++;}
            check(r.phase()==2 && !r.shifting() && roars==(before==1?1:0),"resume exactly once");
            Transformation.end(p);
        }

    }

    private static void incidentalCargoAndEquipment(ServerPlayer local) {
        var p=actor(local); var inv=p.getInventory(); var j=p.getPersistentData().getCompound(Transformation.KEY);
        var arrow=new Arrow(local.serverLevel(),p); arrow.pickup=AbstractArrow.Pickup.ALLOWED; arrow.setNoPhysics(true);
        arrow.playerTouch(p);
        check(arrow.isRemoved() && inv.countItem(Items.ARROW)==1,"real vanilla arrow pickup");
        check(!Transformation.intact(p),"ordinary trial retains its restoration rule");
        j.putUUID("raid",UUID.randomUUID());
        check(Transformation.raidIntact(p),"full-health raid king kept");
        inv.add(new ItemStack(Items.GOLD_INGOT,3));
        check(Transformation.intact(p) && inv.countItem(Items.GOLD_INGOT)==3,"ordinary server grant preserved once");
        inv.selected=1;check(!Transformation.intact(p),"not selectable");inv.selected=0;
        inv.setItem(40,new ItemStack(Items.SHIELD));check(!Transformation.intact(p),"wrong offhand never usable when validating inputs");
        check(Transformation.raidIntact(p) && inv.getItem(40).isEmpty() && inv.countItem(Items.SHIELD)==1,"server grant moved once; no defeat");
        check(Transformation.raidIntact(p) && inv.countItem(Items.SHIELD)==1,"no duplication on repeat");
        inv.setItem(40,inv.getItem(0).copy());check(!Transformation.raidIntact(p),"do not repair forged bound offhand");inv.setItem(40,ItemStack.EMPTY);
        var weapon=inv.getItem(0);inv.setItem(8,weapon.copy());check(!Transformation.intact(p),"no extra bound gear");inv.setItem(8,ItemStack.EMPTY);
        inv.setItem(0,ItemStack.EMPTY);check(!Transformation.intact(p),"missing halberd rejected");inv.setItem(0,weapon);
        var helm=inv.getItem(39);inv.setItem(39,new ItemStack(Items.IRON_HELMET));check(!Transformation.intact(p),"replacement armor rejected");inv.setItem(39,helm);
        var foreign=weapon.copy();foreign.getOrCreateTag().putUUID("eclipseking:bound",UUID.randomUUID());inv.setItem(0,foreign);
        check(!Transformation.intact(p),"foreign transaction rejected");inv.setItem(0,weapon);
        check(Transformation.end(p)!=null && Transformation.active(p),"raid cannot be manually restored");
        RaidLink.discard(p);
        check(!Transformation.pending(p) && !Transformation.bound(inv.getItem(0)) && !Transformation.bound(inv.getItem(39)),"forced release still clears crown kit");

    }
}
