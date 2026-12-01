package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.item.ItemStack;

final class ExtraUtils2NameResolver extends NamesIntegration.CheckedResolver {
    private final Method getMachineType;
    private final Field machineName;
    private final Method getDisplayName;

    ExtraUtils2NameResolver(IntegrationGuard guard) throws ReflectiveOperationException {
        this(guard, Class.forName("com.rwtema.extrautils2.machine.ItemBlockMachine", false,
                NamesIntegration.class.getClassLoader()), Class.forName("com.rwtema.extrautils2.machine.BlockMachine",
                false, NamesIntegration.class.getClassLoader()));
    }

    ExtraUtils2NameResolver(IntegrationGuard guard, Class<?> itemType, Class<?> blockType)
            throws ReflectiveOperationException {
        super(guard, itemType::isInstance);
        getMachineType = itemType.getMethod("getMachineType", ItemStack.class);
        Class<?> machine = getMachineType.getReturnType();
        machineName = machine.getField("name");
        getDisplayName = blockType.getMethod("getDisplayName", machine);
    }

    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict)
            throws ReflectiveOperationException {
        Object machine = getMachineType.invoke(null, stack);
        String key = machine == null ? "machine.blank" : "machine." + machineName.get(machine);
        String expected = (String) getDisplayName.invoke(null, machine);
        return checkedKey(shown, expected, key, dict);
    }
}
