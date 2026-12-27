package fr.factionbedrock.incarna.client.registry;

import com.mojang.blaze3d.platform.InputConstants;
import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.gui.AbilityWheelScreen;
import fr.factionbedrock.incarna.client.gui.InfoScreen;
import fr.factionbedrock.incarna.client.gui.tree.TreeScreen;
import fr.factionbedrock.incarna.packet.IncarnaData;
import fr.factionbedrock.incarna.power.PlayerAbility;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.List;

public class IncarnaKeyBinds
{
    public static final KeyMapping.Category INCARNA_CATEGORY = KeyMapping.Category.register(Incarna.id(Incarna.MOD_ID));

    public static final KeyMapping ABILITY_KEY = new KeyMapping(
            "key."+ Incarna.MOD_ID+".ability",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_G,
            INCARNA_CATEGORY
    );

    public static final KeyMapping MENU_KEY = new KeyMapping(
            "key."+ Incarna.MOD_ID+".menu",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_I,
            INCARNA_CATEGORY
    );

    public static final KeyMapping TREE_KEY = new KeyMapping(
            "key."+ Incarna.MOD_ID+".tree",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_U,
            INCARNA_CATEGORY
    );

    public static void registerKeybindsAndPressedInteractions()
    {
        KeyMappingHelper.registerKeyMapping(ABILITY_KEY);
        KeyMappingHelper.registerKeyMapping(MENU_KEY);
        KeyMappingHelper.registerKeyMapping(TREE_KEY);
        registerPressedInteractions();
    }

    private static final int HOLD_DELAY = 5; //in ticks
    private static final int DONE = -1;
    private static int abilityKeyTicks = 0; //how long the ability key has been held, or DONE until it is released

    //A short press uses the chosen ability. If the player has several ones, a long press opens the wheel to choose another one
    private static void updateAbilityKey(Minecraft client)
    {
        boolean isPressed = false;
        while (ABILITY_KEY.consumeClick()) {isPressed = true;} //the game clicks again and again while a key is held
        if (client.player == null || client.player.isSpectator() || client.gui.screen() != null) {abilityKeyTicks = Math.min(abilityKeyTicks, 0); return;}
        if (abilityKeyTicks == 0 && !isPressed) {return;}

        boolean isHeld = ABILITY_KEY.isDown();
        if (abilityKeyTicks != DONE)
        {
            List<PlayerAbility> abilities = PlayerHelper.getAbilities(client.player);
            boolean canChoose = isHeld && abilities.size() > 1;
            if (canChoose && ++abilityKeyTicks <= HOLD_DELAY) {return;}
            if (canChoose) {client.gui.setScreen(new AbilityWheelScreen(abilities));}
            else if (PlayerHelper.canUseAbility(client.player)) {ClientPlayNetworking.send(new IncarnaData("ability_use"));}
        }
        abilityKeyTicks = isHeld ? DONE : 0;
    }

    public static void registerPressedInteractions()
    {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            updateAbilityKey(client);

            while (MENU_KEY.consumeClick())
            {
                if (client.player != null)
                {
                    client.gui.setScreen(new InfoScreen(client.player));
                }
            }

            while (TREE_KEY.consumeClick())
            {
                if (client.player != null)
                {
                    client.gui.setScreen(TreeScreen.create(client.player));
                }
            }
        });
    }
}
