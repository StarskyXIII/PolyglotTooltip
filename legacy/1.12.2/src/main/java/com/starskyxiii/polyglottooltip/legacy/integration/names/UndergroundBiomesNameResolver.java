package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ItemNameKeys;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

final class UndergroundBiomesNameResolver extends NamesIntegration.CheckedResolver {
    private final Method baseStone;
    private final Method getItemBlock;
    private final Field baseOre;
    private final Field baseOreMeta;

    UndergroundBiomesNameResolver(IntegrationGuard guard) throws ReflectiveOperationException {
        this(guard, Class.forName("exterminatorjeff.undergroundbiomes.common.block.UBOre$UBItemOre", false,
                NamesIntegration.class.getClassLoader()));
    }

    UndergroundBiomesNameResolver(IntegrationGuard guard, Class<?> itemType) throws ReflectiveOperationException {
        super(guard, itemType::isInstance);
        Class<?> oreType = itemType.getDeclaringClass();
        baseStone = oreType.getMethod("baseStone");
        getItemBlock = baseStone.getReturnType().getMethod("getItemBlock");
        baseOre = oreType.getField("baseOre");
        baseOreMeta = oreType.getField("baseOreMeta");
    }

    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict)
            throws ReflectiveOperationException {
        Block block = ((ItemBlock) stack.func_77973_b()).func_179223_d();
        ItemBlock stone = (ItemBlock) getItemBlock.invoke(baseStone.invoke(block));
        String stoneKey = stone.func_77657_g(stack) + ".name";
        NameParts.Joined parts = new NameParts.Joined(text -> null)
                .part(primary.apply(stoneKey), translation(stoneKey, dict)).text(" ");
        Block ore = (Block) baseOre.get(block);
        int meta = baseOreMeta.getInt(block);
        if (meta == -1) {
            String key = ore.func_149739_a() + ".name";
            return parts.part(primary.apply(key), translation(key, dict)).checked(shown);
        }
        ItemStack target = new ItemStack(ore, 1, meta);
        String display = target.func_82833_r();
        String key = ItemNameKeys.of(target);
        ResolvedName nested = key != null && display.equals(primary.apply(key))
                ? translation(key, dict) : NameParts.itemName(target, dict.languageCode(), dict);
        return parts.part(display, nested).checked(shown);
    }
}
