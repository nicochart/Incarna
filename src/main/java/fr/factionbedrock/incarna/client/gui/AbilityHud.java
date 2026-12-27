package fr.factionbedrock.incarna.client.gui;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.client.gui.power.PowerTexts;
import fr.factionbedrock.incarna.client.gui.tree.TreeCanvas;
import fr.factionbedrock.incarna.client.registry.IncarnaKeyBinds;
import fr.factionbedrock.incarna.power.PlayerAbility;
import fr.factionbedrock.incarna.power.PowerCooldown;
import fr.factionbedrock.incarna.util.PlayerHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

//The chosen ability, next to the hotbar : its icon, and its cooldown or the key to press
public class AbilityHud
{
    //the ones of the game for the other hand
    private static final Identifier LEFT_SLOT_SPRITE = Identifier.withDefaultNamespace("hud/hotbar_offhand_left"), RIGHT_SLOT_SPRITE = Identifier.withDefaultNamespace("hud/hotbar_offhand_right");
    private static final int HOTBAR_WIDTH = 182, SLOT_WIDTH = 29, SLOT_HEIGHT = 24, ATTACK_INDICATOR_WIDTH = 20;
    private static final int COOLDOWN_COLOR = 0x98101216;

    @Nullable private static PlayerAbility ability;

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(client -> ability = client.player == null ? null : PlayerHelper.getChosenAbility(client.player));
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Incarna.id("ability"), AbilityHud::extractRenderState);
        //the wheel has texts at the same place
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, crosshair -> (graphics, deltaTracker) ->
        {
            if (!(Minecraft.getInstance().gui.screen() instanceof AbilityWheelScreen)) {crosshair.extractRenderState(graphics, deltaTracker);}
        });
    }

    //the item of the other hand is on the other side
    private static void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker)
    {
        if (ability == null) {return;}
        Minecraft minecraft = Minecraft.getInstance();
        boolean isOnRight = minecraft.player.getMainArm() == HumanoidArm.RIGHT;
        int distance = HOTBAR_WIDTH / 2 + (minecraft.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR ? ATTACK_INDICATOR_WIDTH : 0);
        int x = graphics.guiWidth() / 2 + (isOnRight ? distance : -distance - SLOT_WIDTH), y = graphics.guiHeight() - SLOT_HEIGHT + 1;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, isOnRight ? RIGHT_SLOT_SPRITE : LEFT_SLOT_SPRITE, x, y, SLOT_WIDTH, SLOT_HEIGHT);

        int iconX = x + (isOnRight ? 10 : 3), iconY = y + 4;
        drawIcon(graphics, ability, iconX, iconY);
        String key = IncarnaKeyBinds.ABILITY_KEY.getTranslatedKeyMessage().getString();
        if (ability.getCooldown(minecraft.player).isOver() && minecraft.font.width(key) <= 16) {drawCount(graphics, key, iconX, iconY);}
    }

    //like the count of an item
    private static void drawCount(GuiGraphicsExtractor graphics, String text, int iconX, int iconY)
    {
        Font font = Minecraft.getInstance().font;
        graphics.text(font, text, iconX + 17 - font.width(text), iconY + 9, 0xFFFFFFFF);
    }

    // ----- also for the wheel -----

    //with the time that is left
    public static void drawIcon(GuiGraphicsExtractor graphics, PlayerAbility ability, int x, int y)
    {
        graphics.fakeItem(getIcon(ability), x, y);
        PowerCooldown cooldown = ability.getCooldown(Minecraft.getInstance().player);
        if (cooldown.isOver()) {return;}
        graphics.fill(x, y + 16 - Mth.positiveCeilDiv(cooldown.left() * 16, cooldown.total()), x + 16, y + 16, COOLDOWN_COLOR);
        drawCount(graphics, getShortDuration(Mth.positiveCeilDiv(cooldown.left(), 20)), x, y);
    }

    //45, 2m, 3h : there isn't much room on an icon
    private static String getShortDuration(int seconds)
    {
        if (seconds < 100) {return "" + seconds;}
        return seconds < 6000 ? Mth.positiveCeilDiv(seconds, 60) + "m" : Mth.positiveCeilDiv(seconds, 3600) + "h";
    }

    public static ItemStack getIcon(PlayerAbility ability) {return ability.mutation() == null ? ability.powers().getFirst().getIcon().getDefaultInstance() : TreeCanvas.getIcon(ability.mutation().icon());}
    public static Component getName(PlayerAbility ability) {return ability.mutation() == null ? PowerTexts.getPowerName(ability.powers().getFirst().getName()) : Component.literal(ability.mutation().name());}
}
