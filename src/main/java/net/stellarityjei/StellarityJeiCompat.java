package net.stellarityjei;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(value = StellarityJeiCompat.MOD_ID, dist = Dist.CLIENT)
public class StellarityJeiCompat {
    public static final String MOD_ID = "stellarity_jei_compat";

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    static {
        // Client-side browsing tab holding every Stellarity custom item (display copies; use
        // /loot give @s loot stellarity:items/... for the real, fully functional ones).
        TABS.register("stellarity", () -> CreativeModeTab.builder()
                .title(Component.translatableWithFallback("itemGroup." + MOD_ID, "Stellarity"))
                .icon(() -> {
                    ItemStack icon = StellarityData.get().special("dragonblade");
                    return icon.isEmpty() ? new ItemStack(Items.NETHERITE_SWORD) : icon;
                })
                .displayItems((params, output) -> StellarityData.get().allSpecialStacks().forEach(output::accept))
                .build());
    }

    public StellarityJeiCompat(IEventBus bus) {
        TABS.register(bus);
    }
}
