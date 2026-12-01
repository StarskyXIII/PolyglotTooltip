package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IllegalFormatException;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ItemNameKeys;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IStringSerializable;

final class AbyssalCraftNameResolver extends NamesIntegration.CheckedResolver {
    private static final String ROOT = "com.shinoow.abyssalcraft.";
    private static final String BLOCK = ROOT + "common.blocks.";
    private static final String ITEM_BLOCK = BLOCK + "itemblock.Item";
    private final Class<?> crystal;
    private final Class<?> cluster;
    private final Class<?> statue;
    private final Field postfix;
    private final String[] names;
    private final Method clusterType;
    private final Method clusterType2;

    AbyssalCraftNameResolver(IntegrationGuard guard) throws ReflectiveOperationException {
        this(guard, Class.forName(ROOT + "common.items.ItemCrystal"), Class.forName(ITEM_BLOCK + "CrystalClusterBlock"),
                Class.forName(ITEM_BLOCK + "CrystalClusterBlock2"), Class.forName(ITEM_BLOCK + "DecorativeStatueBlock"),
                (String[]) Class.forName(ROOT + "lib.ACLib").getField("crystalNames").get(null),
                Class.forName(BLOCK + "BlockCrystalCluster$EnumCrystalType"),
                Class.forName(BLOCK + "BlockCrystalCluster2$EnumCrystalType2"));
    }

    AbyssalCraftNameResolver(IntegrationGuard guard, Class<?> crystal, Class<?> cluster, Class<?> cluster2,
            Class<?> statue, String[] names, Class<?> types, Class<?> types2) throws ReflectiveOperationException {
        super(guard, item -> crystal.isInstance(item) || cluster.isInstance(item)
                || cluster2.isInstance(item) || statue.isInstance(item));
        this.crystal = crystal;
        this.cluster = cluster;
        this.statue = statue;
        this.names = names;
        postfix = crystal.getDeclaredField("postfix");
        postfix.setAccessible(true);
        clusterType = types.getMethod("byMetadata", int.class);
        clusterType2 = types2.getMethod("byMetadata", int.class);
    }

    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict)
            throws ReflectiveOperationException {
        Item item = stack.func_77973_b();
        int meta = stack.func_77952_i();
        String key;
        String template;
        if (crystal.isInstance(item)) {
            if (meta < 0 || meta >= names.length) {
                return null;
            }
            String base = item.func_77658_a();
            if (!postfix.getBoolean(item)) {
                key = base + "." + names[meta] + ".name";
                return checkedKey(shown, primary.apply(key), key, dict);
            }
            key = "item.crystal." + names[meta] + ".name";
            template = base.substring(5) + ".postfix";
        } else if (statue.isInstance(item)) {
            // ItemMetadataBlock indexes its 16 suffixes directly.
            if (meta < 0 || meta >= 16) {
                return null;
            }
            key = ItemNameKeys.of(stack);
            template = "decorativestatue.prefix";
        } else {
            Method lookup = cluster.isInstance(item) ? clusterType : clusterType2;
            String type = ((IStringSerializable) lookup.invoke(null, meta)).func_176610_l();
            key = "item.crystal." + type.substring(0, 1).toUpperCase() + type.substring(1) + ".name";
            template = "crystalcluster.postfix";
        }
        String expected = format(primary.apply(template), primary.apply(key));
        String translated = NameParts.checked(shown, expected, () -> format(dict.get(template), dict.get(key)));
        if (translated == null || dict.hasOwnKey(template) && dict.hasOwnKey(key)) {
            return ResolvedName.of(translated);
        }
        String missing = dict.hasOwnKey(template) ? dict.get(key) : translated;
        return ResolvedName.of(translated, Collections.singletonList(missing));
    }

    private static String format(String template, String inner) {
        if (template == null || inner == null) {
            return null;
        }
        try {
            return String.format(template, inner);
        } catch (IllegalFormatException invalidTemplate) {
            return null;
        }
    }
}
