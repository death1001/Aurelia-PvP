package pvp.banquet67.entity;

import net.minecraft.nbt.CompoundTag;
import pvp.banquet67.domain.DomainManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 67 小丑本体实体（宴会厅独立骨骼模型，领域开启时在中心生成，领域关闭自动移除）。
 */
public class Clown67MasterEntity extends Performer {
    @Nullable
    private UUID domainId;

    public Clown67MasterEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D);
    }

    @Override
    public void tick() {
        if (!level().isClientSide && !DomainManager.isDomainActive(domainId)) {
            discard();
            return;
        }
        super.tick();
    }

    public void bindDomain(UUID domainId) {
        this.domainId = domainId;
    }

    @Nullable
    public UUID getDomainId() {
        return domainId;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (domainId != null) tag.putUUID("BanquetDomainId", domainId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("BanquetDomainId")) domainId = tag.getUUID("BanquetDomainId");
    }

}
