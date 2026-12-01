package com.starskyxiii.polyglottooltip.integration.arsnouveau;
//~ minecraft_116_packages minecraft_legacy_components minecraft_118_factories

import com.starskyxiii.polyglottooltip.integration.ReflectionHelper;
import com.starskyxiii.polyglottooltip.minecraft.ComponentFactory;
import com.starskyxiii.polyglottooltip.SecondaryTooltipUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import com.starskyxiii.polyglottooltip.search.SearchTextCollector;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ArsNouveauGlyphSearchHelper {

    private ArsNouveauGlyphSearchHelper() {
    }

    public static String buildSearchText(Object spellPart) {
        if (spellPart == null) {
            return "";
        }

        return createGlyphNameComponent(spellPart)
                .map(component -> new SearchTextCollector().addComponent(component).build())
                .filter(text -> !text.codePoints().allMatch(Character::isWhitespace))
                .orElseGet(() -> ReflectionHelper.invokeMethod(spellPart, "getLocaleName", String.class).orElse(""));
    }

    public static void insertSecondaryNameLine(List<Component> tooltip, Object spellPart) {
        if (tooltip == null || tooltip.isEmpty() || spellPart == null || !SecondaryTooltipUtil.shouldShowSecondaryLanguage()) {
            return;
        }

        List<String> secondaryNames = createGlyphNameComponent(spellPart)
                .map(SecondaryTooltipUtil::getSecondaryNames)
                .orElse(java.util.Collections.emptyList());
        if (secondaryNames.isEmpty()) {
            return;
        }

        tooltip.add(1, ComponentFactory.literal(String.join(", ", secondaryNames)).withStyle(ChatFormatting.YELLOW));
    }

    public static Object resolveLegacySpellPart(Object button) {
        if (button == null) {
            return null;
        }
        Optional<Object> parent = ReflectionHelper.readField(button, "parent");
        Optional<Object> spellId = ReflectionHelper.readField(button, "spell_id");
        if (!parent.isPresent() || !spellId.isPresent()) {
            return null;
        }
        Optional<Object> api = ReflectionHelper.readField(parent.get(), "api");
        if (!api.isPresent()) {
            return null;
        }
        Optional<Object> spellMap = ReflectionHelper.invokeMethod(api.get(), "getSpell_map");
        if (!spellMap.isPresent() || !(spellMap.get() instanceof Map)) {
            return null;
        }
        return ((Map<?, ?>) spellMap.get()).get(spellId.get());
    }

    private static Optional<Component> createGlyphNameComponent(Object spellPart) {
        return ReflectionHelper.invokeMethod(spellPart, "getLocalizationKey", String.class)
                .map(ComponentFactory::translatable);
    }
}
