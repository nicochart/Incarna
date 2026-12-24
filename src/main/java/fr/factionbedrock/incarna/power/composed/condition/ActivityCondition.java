package fr.factionbedrock.incarna.power.composed.condition;

import fr.factionbedrock.incarna.power.composed.ConditionType;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Input;

public class ActivityCondition extends ConditionType
{
    public static final ChoiceSetting ACTIVITIES = new ChoiceSetting("activities", "still", "walking", "running", "crouching", "swimming", "gliding", "climbing", "riding").several();

    public ActivityCondition() {super((player, part) -> part.get(ACTIVITIES).stream().anyMatch(activity -> isDoing(player, activity)), ACTIVITIES);}

    private static boolean isDoing(ServerPlayer player, String activity)
    {
        Input input = player.getLastClientInput();
        boolean isMoving = input.forward() != input.backward() || input.left() != input.right();
        boolean isOnFoot = !player.isPassenger() && !player.isFallFlying() && !player.isSwimming() && !player.getAbilities().flying;
        return switch (activity)
        {
            case "still" -> !isMoving && !input.jump() && player.getKnownMovement().horizontalDistanceSqr() < 0.0001 && (player.onGround() || player.isPassenger());
            case "walking" -> isOnFoot && isMoving && !player.isSprinting() && !player.isCrouching();
            case "running" -> isOnFoot && isMoving && player.isSprinting();
            case "crouching" -> isOnFoot && player.isCrouching();
            case "swimming" -> player.isSwimming() || player.isInWater() && !player.onGround() && !player.isPassenger();
            case "gliding" -> player.isFallFlying();
            case "climbing" -> player.onClimbable() && !player.onGround();
            case "riding" -> player.isPassenger();
            default -> false;
        };
    }
}
