package pvp.captainamerica.ability;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.captainamerica.CaptainAmericaMod;
import pvp.captainamerica.entity.CaptainShieldProjectile;
import pvp.captainamerica.item.CaptainAmericaArmor;

/**
 * 振金盾牌专属技（Z/X/C，仅变身且手持振金盾牌时释放，服务端 NBT 冷却）：
 *  - Z 回旋飞盾（30s）：飞出 8 格穿透最多 2 敌，撞墙/到上限折返回手；
 *  - X 壁垒护盾（14s）：2 秒 6 格半球屏障，挡弹幕、友军爆炸/坠落减半，不反击不击退；
 *  - C 振金弹跳（18s）：在最多 4 个敌人间链式跳弹后回手。
 */
@Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID)
public final class ShieldSkills {
    public static final int WALL_TICKS = 50;

    private ShieldSkills() {}

    public static void execute(ServerPlayer p, int slot) {
        if (Resonance.blocked(p) || !CaptainAmericaAbilities.isTransformed(p)) {
            p.displayClientMessage(Component.literal("§c未变身，无法使用振金盾牌技！"), true);
            return;
        }
        if (!CaptainAmericaArmor.valid(p, CaptainAmericaAbilities.getSessionToken(p))) {
            CaptainAmericaArmor.stop(p);
            return;
        }
        ItemStack held = p.getItemInHand(InteractionHand.MAIN_HAND);
        if (!held.is(CaptainAmericaMod.SHIELD.get()) || !CaptainAmericaArmor.movableBound(held) || !held.getOrCreateTag().hasUUID(CaptainAmericaArmor.TOKEN) || !CaptainAmericaAbilities.getSessionToken(p).equals(held.getTag().getUUID(CaptainAmericaArmor.TOKEN))) {
            p.displayClientMessage(Component.literal("§c请手持振金盾牌再按 Z / X / C！"), true);
            return;
        }
        long now = p.level().getGameTime();
        String action = switch (slot) {
            case 1 -> "throw";
            case 2 -> "wall";
            case 3 -> "bounce";
            default -> "";
        };
        if (action.isEmpty()) return;
        if (SkillCooldowns.remaining(p, action, now) > 0) return;

        if (slot == 1 || slot == 3) {
            // 脱手投掷：临时移除主手盾牌，回旋结束由投射物归还或掉落

            Vec3 look = p.getViewVector(1.0F);
            Vec3 from = p.getEyePosition();
            int mode = slot == 1 ? CaptainShieldProjectile.MODE_THROW : CaptainShieldProjectile.MODE_BOUNCE;
            double speed = slot == 1 ? 1.15D : 1.0D;
            CaptainShieldProjectile proj = new CaptainShieldProjectile(
                    p.level(), from, look.scale(speed), p, mode);
            proj.setCarriedStack(held); // 保留原绑定盾 NBT，回手/掉落时原样归还
            if (!p.level().addFreshEntity(proj)) return;
            proj.setCharged(Resonance.spend(p));
            p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            p.swing(InteractionHand.MAIN_HAND,true);
            CaptainAmericaFx.playShieldThrow(p.serverLevel(), from);
            p.displayClientMessage(Component.literal(slot == 1
                    ? "§b【回旋飞盾】投掷振金盾牌！盾牌将回旋归来！"
                    : "§6【振金弹跳】振金盾牌在敌群间弹跳！"), true);
        } else {
            Resonance.newWall(p);
            CaptainAmericaAbilities.setWall(p, WALL_TICKS);
            p.displayClientMessage(Component.literal("§b【壁垒护盾】举起振金盾牌，屏障持续 2.5 秒，首次挡弹储振！"), true);
        }
        SkillCooldowns.use(p, action, now);
        pvp.captainamerica.network.ShieldCooldownPacket.send(p);
        p.inventoryMenu.broadcastChanges();
    }

    /** 壁垒护盾：挡弹幕、友方爆炸/坠落减伤；不反击、不击退敌人。 */
    @SubscribeEvent
    public static void onWallHurt(LivingHurtEvent evt) {
        LivingEntity target = evt.getEntity();
        if (!CaptainAmericaAbilities.wallProtects(target)) return;
        Vec3 wallCenter = CaptainAmericaAbilities.findWallCenter(target);
        if (wallCenter == null) wallCenter = target.position();
        DamageSource src = evt.getSource();
        boolean projectile = src.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile;
        boolean explosion = src.getMsgId().startsWith("explosion");
        boolean fall = "fall".equals(src.getMsgId());
        if (evt.getAmount()<=0 || src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (projectile) {
            evt.setCanceled(true);
            var caster=CaptainAmericaAbilities.findWallOwner(target); if(caster!=null && src.getEntity() instanceof LivingEntity foe && !pvp.captainamerica.AllyCheck.isFriendly(caster,foe)) Resonance.intercept(caster);
            if (target.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                CaptainAmericaFx.playWallBlock(sl, target.position(), wallCenter);
            }
        } else if (explosion || fall) {
            evt.setAmount(evt.getAmount() * 0.5F);
            if (target.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                CaptainAmericaFx.playWallBlock(sl, target.position(), wallCenter);
            }
        }
    }
}
