package fr.factionbedrock.incarna.util;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.choice.IncarnaChoice;
import fr.factionbedrock.incarna.power.AttributeModifierPower;
import fr.factionbedrock.incarna.power.IncarnaPower;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.functions.CommandFunction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class IncarnaHelper
{
    public static void runFunction(ServerPlayer user, String functionName)
    {
        MinecraftServer server = user.level().getServer();
        ServerLevel world = user.level();
        Identifier functionId = Incarna.id(functionName);

        Optional<CommandFunction<CommandSourceStack>> mcFunction = server.getFunctions().get(functionId);

        mcFunction.ifPresent(function -> {
            CommandSourceStack source = server.createCommandSourceStack().withEntity(user).withLevel(world).withPosition(user.position()).withSuppressedOutput();
            server.getFunctions().execute(function, source);
        });
    }

    //for the composed powers : any function
    public static void runFunction(ServerPlayer user, @Nullable Identifier functionId)
    {
        MinecraftServer server = user.level().getServer();
        if (functionId != null) {server.getFunctions().get(functionId).ifPresent(function -> server.getFunctions().execute(function, createSource(user)));}
    }

    public static void runCommand(ServerPlayer user, String command) {user.level().getServer().getCommands().performPrefixedCommand(createSource(user), command);}

    //same permissions as a command block, whoever the player is
    private static CommandSourceStack createSource(ServerPlayer user)
    {
        return user.level().getServer().createCommandSourceStack().withEntity(user).withLevel(user.level()).withPosition(user.position()).withRotation(user.getRotationVector())
                .withPermission(LevelBasedPermissionSet.GAMEMASTER).withSuppressedOutput();
    }
}
