package fr.factionbedrock.incarna;

import fr.factionbedrock.incarna.client.IncarnaClient;
import fr.factionbedrock.incarna.client.gui.AbilityHud;
import fr.factionbedrock.incarna.client.packet.IncarnaClientNetworking;
import fr.factionbedrock.incarna.client.registry.IncarnaKeyBinds;
import fr.factionbedrock.incarna.config.IncarnaConfig;
import fr.factionbedrock.incarna.config.IncarnaConfigLoader;
import fr.factionbedrock.incarna.config.ServerLoadedConfig;
import fr.factionbedrock.incarna.event.ComposedPowerEvents;
import fr.factionbedrock.incarna.event.PlayerEvents;
import fr.factionbedrock.incarna.events.IncarnaPlayerEvents;
import fr.factionbedrock.incarna.packet.IncarnaNetworking;
import fr.factionbedrock.incarna.registry.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Incarna implements ModInitializer, ClientModInitializer
{
	public static final String MOD_ID = "incarna";

	public static IncarnaConfig CONFIG;
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override public void onInitialize()
	{
		CONFIG = IncarnaConfigLoader.loadConfig();
		ServerLoadedConfig.storeServerParams(CONFIG.xpGainMultiplier, CONFIG.xpLossMultiplier, CONFIG.displayDebugInfoInInfoScreen);
		IncarnaBlocks.load();
		IncarnaItems.load();
		IncarnaBlockEntities.load();
		IncarnaTrackedData.load();
		IncarnaAttachments.load();
		PlayerEvents.registerUseItemCallback();
		ComposedPowerEvents.registerComposedPowerEvents();
		IncarnaNetworking.registerData();
		IncarnaNetworking.registerServerReceiver();
		IncarnaPlayerEvents.registerPlayerEvents();
	}

	@Override public void onInitializeClient()
	{
		IncarnaClient.registerBlockEntityRenderers();
		IncarnaKeyBinds.registerKeybindsAndPressedInteractions();
		AbilityHud.register();
		IncarnaClientNetworking.registerClientReceiver();
	}

	public static Identifier id(String path) {return Identifier.fromNamespaceAndPath(MOD_ID, path);}
}