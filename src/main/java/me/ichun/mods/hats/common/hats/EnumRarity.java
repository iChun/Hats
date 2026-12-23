package me.ichun.mods.hats.common.hats;

import net.minecraft.ChatFormatting;

public enum EnumRarity
{
    //Keep in order of increasing rarity
    COMMON(ChatFormatting.WHITE),
    UNCOMMON(ChatFormatting.GREEN),
    RARE(ChatFormatting.BLUE),
    EPIC(ChatFormatting.LIGHT_PURPLE),
    LEGENDARY(ChatFormatting.GOLD);

    private final ChatFormatting colour;

    EnumRarity(ChatFormatting colour) {this.colour = colour;}

    public ChatFormatting getColour()
    {
        return colour;
    }
}
