package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.reflect.Field;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.item.ItemStack;

final class ActuallyAdditionsNameResolver extends NamesIntegration.CheckedResolver {
    private final Object[] rings;
    private final Field effectName;

    ActuallyAdditionsNameResolver(IntegrationGuard guard) throws ReflectiveOperationException {
        this(guard, Class.forName("de.ellpeck.actuallyadditions.mod.items.ItemPotionRing", false,
                NamesIntegration.class.getClassLoader()));
    }

    ActuallyAdditionsNameResolver(IntegrationGuard guard, Class<?> itemType) throws ReflectiveOperationException {
        super(guard, itemType::isInstance);
        Field allRings = itemType.getField("ALL_RINGS");
        rings = (Object[]) allRings.get(null);
        effectName = allRings.getType().getComponentType().getField("name");
    }

    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict)
            throws IllegalAccessException {
        String ring = stack.func_77973_b().func_77658_a() + ".name";
        int meta = stack.func_77952_i();
        if (meta < 0) {
            return null;
        }
        if (meta >= rings.length) {
            return checkedKey(shown, primary.apply(ring), ring, dict);
        }
        String effect = (String) effectName.get(rings[meta]);
        return new NameParts.Joined(text -> null).part(primary.apply(ring), translation(ring, dict))
                .text(" ").part(primary.apply(effect), translation(effect, dict)).checked(shown);
    }
}
