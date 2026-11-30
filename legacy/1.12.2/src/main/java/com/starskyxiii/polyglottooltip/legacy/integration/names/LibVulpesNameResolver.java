package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolver;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

final class LibVulpesNameResolver implements SpecialItemNameResolver {
    private static final String PRODUCT = "zmaster587.libVulpes.items.ItemOreProduct";
    private static final String ORE = "zmaster587.libVulpes.items.ItemOre";
    private final IntegrationGuard guard;

    LibVulpesNameResolver(IntegrationGuard guard) {
        this.guard = guard;
    }

    @Override
    public boolean accepts(ItemStack stack) {
        String type = stack.func_77973_b().getClass().getName();
        return guard.active() && (PRODUCT.equals(type) || ORE.equals(type));
    }

    @Override
    public String resolve(ItemStack stack, ConsistencyCheck.Result result, String language, SecondaryDictionary dict) {
        ResolvedName resolved = resolveName(stack, result, language, dict);
        return resolved == null ? null : resolved.name();
    }

    @Override
    public ResolvedName resolveName(ItemStack stack, ConsistencyCheck.Result result, String language,
                                    SecondaryDictionary dict) {
        return guard.call(() -> {
            Item item = stack.func_77973_b();
            try {
                if (item instanceof ItemBlock) {
                    Block block = ((ItemBlock) item).func_179223_d();
                    Object product = block.getClass().getMethod("getProduct").invoke(block);
                    return oreName(item.func_77657_g(stack), product, result.primary(), NameParts.PRIMARY, dict);
                }
                Map<?, ?> materials = (Map<?, ?>) ReflectionHelper.findField(item.getClass(), "field_185051_m", null).get(item);
                Object material = materials.get(stack.func_77952_i());
                if (material == null) {
                    return null;
                }
                String id = (String) material.getClass().getMethod("getUnlocalizedName").invoke(material);
                String type = (String) ReflectionHelper.findField(item.getClass(), "outputType", null).get(item);
                return name("item", id, type, result.primary(), NameParts.PRIMARY, dict);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot read LibVulpes material", error);
            }
        }, null);
    }

    static ResolvedName oreName(String material, Object product, String actual, Function<String, String> primary,
                                SecondaryDictionary dict) throws ReflectiveOperationException {
        if (!material.startsWith("material.")) {
            return null;
        }
        String type = (String) product.getClass().getMethod("name").invoke(product);
        return name("tile", material.substring("material.".length()), type.toLowerCase(Locale.ENGLISH),
                actual, primary, dict);
    }

    static ResolvedName name(String prefix, String material, String product, String actual,
                             Function<String, String> primary, SecondaryDictionary dict) {
        String override = prefix + "." + material + "." + product + ".name";
        String materialKey = "material." + material + ".name";
        String typeKey = "type." + product + ".name";
        String primaryMaterial = primary.apply(materialKey);
        String primaryType = primary.apply(typeKey);
        primaryMaterial = primaryMaterial == null ? materialKey : primaryMaterial;
        primaryType = primaryType == null ? typeKey : primaryType;
        String expected = primary.apply(override);
        if (expected == null) {
            expected = primaryMaterial + " " + primaryType;
        }
        if (!NameParts.normalize(expected).equals(actual)) {
            return null;
        }
        if (dict.hasOwnKey(override)) {
            return ResolvedName.of(NameParts.normalize(dict.get(override)));
        }
        if (dict.get(override) != null && !dict.hasOwnKey(materialKey) && !dict.hasOwnKey(typeKey)) {
            String fallback = NameParts.normalize(dict.get(override));
            return ResolvedName.of(fallback, Collections.singletonList(fallback));
        }
        List<String> missing = new ArrayList<>();
        String mat = part(materialKey, primaryMaterial, dict, missing);
        String type = part(typeKey, primaryType, dict, missing);
        return ResolvedName.of(mat + " " + type, missing);
    }

    private static String part(String key, String primary, SecondaryDictionary dict, List<String> missing) {
        String value = NameParts.normalize(dict.get(key) == null ? primary : dict.get(key));
        if (!dict.hasOwnKey(key)) {
            missing.add(value);
        }
        return value;
    }
}
