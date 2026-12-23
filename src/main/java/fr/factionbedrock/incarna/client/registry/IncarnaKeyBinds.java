package fr.factionbedrock.incarna.client.registry;

import com.mojang.blaze3d.platform.InputConstants;
import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.gui.InfoScreen;
import fr.factionbedrock.incarna.client.gui.tree.MutationTreeScreen;
import fr.factionbedrock.incarna.packet.IncarnaData;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;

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

    public static void registerPressedInteractions()
    {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (ABILITY_KEY.consumeClick())
            {
                if (client.player != null && PlayerHelper.canUseAbility(client.player))
                {
                    ClientPlayNetworking.send(new IncarnaData("ability_use"));
                }
            }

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
                    client.gui.setScreen(new MutationTreeScreen(client.player));
                }
            }
        });
    }
}
