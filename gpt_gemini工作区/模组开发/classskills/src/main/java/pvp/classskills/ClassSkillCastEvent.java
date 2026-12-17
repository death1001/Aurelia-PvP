package pvp.classskills;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Cancelable;
import net.minecraftforge.eventbus.api.Event;

/**
 * 玩家触发职业主动技能栏时派发的服务端事件。
 * 可由 Java 模组或 KubeJS（ForgeEvents.onEvent('pvp.classskills.ClassSkillCastEvent', ...)）监听实现真实技能效果。
 */
@Cancelable
public final class ClassSkillCastEvent extends Event {
    private final ServerPlayer player;
    private final int slotIndex;
    private final String classId;
    private final String skillNodeId;
    private int cooldownTicks;
    private boolean handled;

    public ClassSkillCastEvent(ServerPlayer player, int slotIndex, String classId, String skillNodeId, int defaultCooldownTicks) {
        this.player = player;
        this.slotIndex = slotIndex;
        this.classId = classId;
        this.skillNodeId = skillNodeId;
        this.cooldownTicks = defaultCooldownTicks;
        this.handled = false;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public String getClassId() {
        return classId;
    }

    public String getSkillNodeId() {
        return skillNodeId;
    }

    public int getCooldownTicks() {
        return cooldownTicks;
    }

    public void setCooldownTicks(int cooldownTicks) {
        this.cooldownTicks = Math.max(0, cooldownTicks);
    }

    public boolean isHandled() {
        return handled;
    }

    public void setHandled(boolean handled) {
        this.handled = handled;
    }
}
