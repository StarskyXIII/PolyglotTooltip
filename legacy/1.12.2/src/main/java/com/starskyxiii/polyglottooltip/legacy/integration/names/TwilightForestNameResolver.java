package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Item;
import net.minecraft.util.IStringSerializable;
import net.minecraftforge.fml.common.Loader;

final class TwilightForestNameResolver extends NamesIntegration.CheckedResolver {
    private final Class<?> trophy;
    private final Class<?> miniature;
    private final Class<?> bag;
    private final Method getShaderName;
    private final IStringSerializable[] bosses;
    private final IStringSerializable[] structures;

    TwilightForestNameResolver(IntegrationGuard guard) throws ReflectiveOperationException {
        this(guard, modClass("twilightforest.item.ItemTFTrophy"), modClass("twilightforest.item.ItemTFMiniatureStructure"),
                shaderClass("ItemTFShader"), shaderClass("ItemTFShaderGrabbag"),
                variants("BossVariant"), variants("StructureVariant"));
    }

    private static Class<?> shaderClass(String simpleName) throws ClassNotFoundException {
        return Loader.isModLoaded("immersiveengineering") ? modClass("twilightforest.compat.ie." + simpleName) : null;
    }

    private static IStringSerializable[] variants(String simpleName) throws ClassNotFoundException {
        return (IStringSerializable[]) modClass("twilightforest.enums." + simpleName).getEnumConstants();
    }

    TwilightForestNameResolver(IntegrationGuard guard, Class<?> trophy, Class<?> miniature, Class<?> shader,
                               Class<?> bag, IStringSerializable[] bosses, IStringSerializable[] structures)
            throws NoSuchMethodException {
        super(guard, item -> trophy.isInstance(item) || miniature.isInstance(item)
                || (shader != null && shader.isInstance(item)) || (bag != null && bag.isInstance(item)));
        this.trophy = trophy;
        this.miniature = miniature;
        this.bag = bag;
        this.bosses = bosses;
        this.structures = structures;
        getShaderName = shader == null ? null : shader.getMethod("getShaderName", ItemStack.class);
    }

    @SuppressWarnings("deprecation")
    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict)
            throws ReflectiveOperationException {
        Item item = stack.func_77973_b();
        String template = item.func_77667_c(stack);
        boolean boss = trophy.isInstance(item);
        if (boss || miniature.isInstance(item)) {
            IStringSerializable[] variants = boss ? bosses : structures;
            int index = stack.func_77960_j() % variants.length;
            if (index < 0) {
                return null;
            }
            String variant = variants[index].func_176610_l().toLowerCase(Locale.ROOT);
            String key = (boss ? "entity.twilightforest." : "structure.") + variant + ".name";
            return formattedKey(shown, template, key, null, primary, dict);
        }
        if (bag != null && bag.isInstance(item)) {
            // The bag writes an empty tag when reading the rarity of an untagged stack.
            ItemStack rarityStack = stack.func_77942_o() ? stack : stack.func_77946_l();
            String rarity = item.func_77613_e(rarityStack).field_77934_f;
            return formatted(shown, template, rarity, rarity, primary, dict);
        }
        String shader = (String) getShaderName.invoke(item, stack);
        String key = "twilightforest.shader." + shader.replace(' ', '_').toLowerCase(Locale.ROOT);
        return formattedKey(shown, template, key, shader, primary, dict);
    }
}
