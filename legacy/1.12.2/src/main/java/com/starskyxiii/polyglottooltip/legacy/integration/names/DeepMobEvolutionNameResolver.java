package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.integration.generic.ReverseIndex;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolver;

import net.minecraft.entity.EntityList;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.translation.I18n;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

final class DeepMobEvolutionNameResolver implements SpecialItemNameResolver {
    private static final String ROOT = "mustapelto.deepmoblearning.common.";
    private static final String MODEL = ROOT + "items.ItemDataModel";
    private static final String LIVING = ROOT + "items.ItemLivingMatter";
    private static final String PRISTINE = ROOT + "items.ItemPristineMatter";
    private final IntegrationGuard guard;

    DeepMobEvolutionNameResolver(IntegrationGuard guard) {
        this.guard = guard;
    }

    @Override
    public boolean accepts(ItemStack stack) {
        String type = stack.func_77973_b().getClass().getName();
        return guard.active() && (MODEL.equals(type) || LIVING.equals(type) || PRISTINE.equals(type));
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
            Class<?> type = item.getClass();
            boolean model = MODEL.equals(type.getName());
            boolean living = LIVING.equals(type.getName());
            try {
                Object metadata = ReflectionHelper.findField(type, "metadata", null).get(item);
                String getter = living ? "getDisplayNameFormatted" : "getDisplayName";
                String display = NameParts.normalize((String) metadata.getClass().getMethod(getter).invoke(metadata));
                String kind = model ? "data_model" : living ? "living_matter" : "pristine_matter";
                String template = "deepmoblearning." + kind + ".display_name";
                return name(result.primary(), result.key(), template, NameParts.PRIMARY.apply(template), display,
                        model ? tier(stack) : null, dict,
                        () -> living ? null : entityName(metadata, display, dict),
                        text -> ReverseIndex.current().keyOf(text));
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot read Deep Mob Evolution metadata", error);
            }
        }, null);
    }

    private static String tier(ItemStack stack) throws ReflectiveOperationException {
        Class<?> config = Class.forName(ROOT + "DMLConfig");
        Object misc = config.getField("MISC_SETTINGS").get(null);
        if (!misc.getClass().getField("SHOW_TIER_IN_NAME").getBoolean(misc)) {
            return null;
        }
        Class<?> helper = Class.forName(ROOT + "util.DataModelHelper");
        Optional<?> tier = (Optional<?>) helper.getMethod("getTierData", ItemStack.class).invoke(null, stack);
        if (!tier.isPresent()) {
            return null;
        }
        Object data = tier.get();
        return NameParts.normalize((String) data.getClass().getMethod("getDisplayName").invoke(data));
    }

    @SuppressWarnings("deprecation")
    private static String entityName(Object metadata, String display, SecondaryDictionary dict) {
        try {
            Iterable<?> mobs = (Iterable<?>) ReflectionHelper.findField(metadata.getClass(), "associatedMobs", null)
                    .get(metadata);
            for (Object mob : mobs) {
                String entity = EntityList.func_191302_a((ResourceLocation) mob);
                String translation = entityTranslation(entity, display, dict, I18n::func_150826_b, NameParts.PRIMARY);
                if (translation != null) {
                    return translation;
                }
            }
            return null;
        } catch (IllegalAccessException error) {
            throw new IllegalStateException("Cannot read associated mobs", error);
        }
    }

    static String entityTranslation(String entity, String display, SecondaryDictionary dict,
                                    Function<String, String> english, Function<String, String> primary) {
        String key = "entity." + entity + ".name";
        // Associated mobs may include variants whose names differ from the model's label.
        if (entity != null && dict.hasOwnKey(key) && (display.equals(english.apply(key))
                || display.equals(primary.apply(key)) || display.equals(dict.get(key)))) {
            return dict.get(key);
        }
        return null;
    }

    static ResolvedName name(String actual, String itemKey, String template, String primaryFormat, String display,
                             String tier, SecondaryDictionary dict, Supplier<String> entity,
                             Function<String, String> reverseKey) {
        String primary = NameParts.format(primaryFormat, display);
        if (primary == null || !NameParts.normalize(primary + (tier == null ? "" : " (" + tier + ")")).equals(actual)) {
            return null;
        }
        List<String> missing = new ArrayList<>();
        String value;
        if (dict.hasOwnKey(itemKey)) {
            value = dict.get(itemKey);
        } else {
            String format = dict.get(template);
            if (format == null) {
                return null;
            }
            String translated = entity.get();
            if (translated == null) {
                translated = translate(display, dict, reverseKey, missing);
            }
            value = NameParts.format(format, translated);
            if (value == null) {
                return null;
            }
            if (!dict.hasOwnKey(template)) {
                for (String literal : format.split("%(?:1\\$)?s")) {
                    String fragment = NameParts.normalize(literal);
                    if (!fragment.isEmpty()) {
                        missing.add(fragment);
                    }
                }
            }
        }
        if (tier != null) {
            value += " (" + translate(tier, dict, reverseKey, missing) + ")";
        }
        return ResolvedName.of(NameParts.normalize(value), missing);
    }

    private static String translate(String text, SecondaryDictionary dict, Function<String, String> reverseKey,
                                    List<String> missing) {
        String key = reverseKey.apply(text);
        if (dict.hasOwnKey(key)) {
            return dict.get(key);
        }
        missing.add(text);
        return text;
    }
}
