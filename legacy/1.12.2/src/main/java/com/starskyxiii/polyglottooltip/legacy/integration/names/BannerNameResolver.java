package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemStack;

final class BannerNameResolver extends NamesIntegration.CheckedResolver {
    BannerNameResolver(IntegrationGuard guard) {
        super(guard, item -> item instanceof ItemBanner);
    }

    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict) {
        String key = "item.banner." + ItemBanner.func_179225_h(stack).func_176762_d() + ".name";
        return checkedKey(shown, primary.apply(key), key, dict);
    }
}
