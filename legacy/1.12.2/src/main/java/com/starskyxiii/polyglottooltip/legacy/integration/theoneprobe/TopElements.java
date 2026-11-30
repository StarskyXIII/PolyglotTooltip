package com.starskyxiii.polyglottooltip.legacy.integration.theoneprobe;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;

import com.starskyxiii.polyglottooltip.legacy.mixin.theoneprobe.AbstractElementPanelAccessor;

import mcjty.theoneprobe.api.IElement;
import mcjty.theoneprobe.api.TextStyleClass;
import mcjty.theoneprobe.apiimpl.elements.AbstractElementPanel;
import mcjty.theoneprobe.apiimpl.elements.ElementHorizontal;
import mcjty.theoneprobe.apiimpl.elements.ElementItemLabel;
import mcjty.theoneprobe.apiimpl.elements.ElementItemStack;
import mcjty.theoneprobe.apiimpl.elements.ElementText;
import mcjty.theoneprobe.apiimpl.elements.ElementVertical;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

final class TopElements {
    private static final String LABS = "com.nomiceu.nomilabs.integration.top.";
    private static final Pattern STYLE = Pattern.compile("\\{=[^{}]*?=}");
    private static final ClassValue<Map<String, Optional<Field>>> FIELDS = new ClassValue<Map<String, Optional<Field>>>() {
        @Override
        protected Map<String, Optional<Field>> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    // These native getters supply the same localized string to width and render.
    private static final ClassValue<Method> LABS_TEXT = new ClassValue<Method>() {
        @Override
        protected Method computeValue(Class<?> type) {
            String name = type.getName().equals(LABS + "LabsTankGaugeElement") ? "formattedTitle" : "getTranslated";
            try {
                Method method = type.getDeclaredMethod(name);
                method.setAccessible(true);
                return method;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    };

    private final Deque<Runnable> changes = new ArrayDeque<>();

    void undo() {
        while (!changes.isEmpty()) {
            changes.pop().run();
        }
    }

    void header(List<IElement> root, TopHud.Origin origin) {
        if (root.isEmpty()) {
            return;
        }
        IElement first = root.get(0);
        List<IElement> titles = root;
        IElement icon = null;
        int index = 0;
        if (first instanceof ElementHorizontal) {
            titles = children(first);
            if (titles.size() < 2) {
                return;
            }
            icon = titles.get(0);
            index = 1;
        }
        if (titles.get(index) instanceof ElementVertical) {
            titles = children(titles.get(index));
            index = 0;
        }
        if (titles.isEmpty()) {
            return;
        }
        IElement title = titles.get(index);
        if ((LABS + "CustomNameElement").equals(title.getClass().getName())) {
            return;
        }
        if (!(title instanceof ElementItemLabel) && !(title instanceof ElementText)) {
            return;
        }
        ItemStack label = item(title);
        if (label != null && label.func_190926_b()) {
            return;
        }
        ItemStack picked = item(icon);
        if (renamed(label) || renamed(picked)) {
            return;
        }
        ItemStack stack = label == null ? picked : label;
        String titleText = label == null ? titleText(title) : label.func_82833_r();
        if (titleText == null || titleText.isEmpty()) {
            return;
        }
        String suffix = suffix(origin.names(stack).names(), Collections.singletonList(titleText));
        if (!suffix.isEmpty()) {
            // Both forks measure and draw ElementText with the same native renderer as the item label.
            replace(titles, index, new ElementText(append(titleText, suffix)));
        }
    }

    private static boolean renamed(ItemStack stack) {
        return stack != null && stack.func_82837_s();
    }

    private static ItemStack item(IElement element) {
        Class<?> owner;
        if (element instanceof ElementItemLabel) {
            owner = ElementItemLabel.class;
        } else if (element instanceof ElementItemStack) {
            owner = ElementItemStack.class;
        } else {
            return null;
        }
        Object value = field(owner, element, "itemStack");
        return value instanceof ItemStack ? (ItemStack) value : null;
    }

    private static String titleText(IElement element) {
        return element instanceof ElementText ? formattedText(field(ElementText.class, element, "text")) : null;
    }

    static String formattedText(Object value) {
        if (value instanceof ITextComponent) {
            // Minecraft terminates each formatted component with a reset. Put the suffix before the final reset.
            String formatted = ((ITextComponent) value).func_150254_d();
            return formatted.endsWith("\u00a7r") ? formatted.substring(0, formatted.length() - 2) : formatted;
        }
        return value instanceof String ? (String) value : null;
    }

    static String append(String text, String suffix) {
        // A reset after the last visible glyph belongs after the appended text as well.
        int end = text.length();
        while (end >= 2 && text.regionMatches(true, end - 2, "\u00a7r", 0, 2)) {
            end -= 2;
        }
        return text.substring(0, end) + suffix + text.substring(end);
    }

    private static String plain(String value) {
        return TextFormatting.func_110646_a(STYLE.matcher(value).replaceAll("")).trim();
    }

    private static String suffix(List<String> names, List<String> shown) {
        if (names.isEmpty()) {
            return "";
        }
        List<String> visible = new ArrayList<>();
        for (String text : shown) {
            if (text != null) {
                visible.add(plain(text));
            }
        }
        Set<String> missing = new LinkedHashSet<>();
        for (String name : names) {
            String text = plain(name);
            if (!text.isEmpty() && visible.stream().noneMatch(line -> line.contains(text))) {
                missing.add(text);
            }
        }
        return missing.isEmpty() ? "" : " (" + String.join(" / ", missing) + ")";
    }

    void fluids(List<IElement> elements, Function<FluidStack, List<String>> resolve) {
        visitFluids(elements, Collections.emptyList(), resolve);
    }

    private void visitFluids(List<IElement> elements, List<IElement> siblings, Function<FluidStack, List<String>> resolve) {
        for (int index = 0; index < elements.size(); index++) {
            IElement element = elements.get(index);
            if (element instanceof AbstractElementPanel) {
                List<IElement> row = children(element);
                visitFluids(row, element instanceof ElementHorizontal ? row : Collections.emptyList(), resolve);
            } else {
                FluidStack stack = fluid(element);
                if (stack != null) {
                    List<String> names = resolve.apply(stack);
                    if (!names.isEmpty()) {
                        appendFluid(elements, index, stack, names, siblings);
                    }
                }
            }
        }
    }

    private void appendFluid(List<IElement> elements, int index, FluidStack stack, List<String> names, List<IElement> row) {
        IElement element = elements.get(index);
        Class<?> type = element.getClass();
        boolean gauge = type.getName().equals(LABS + "LabsTankGaugeElement");
        boolean labsName = type.getName().equals(LABS + "LabsFluidNameElement");
        Field cache = gauge ? findField(type, "formattedTitle").orElse(null) : null;
        if (gauge && cache == null) {
            return;
        }
        try {
            if (gauge) {
                // formattedTitle() lazily fills this cache. Restore even an initially null cache.
                Object previous = cache.get(element);
                changes.push(() -> set(cache, element, previous));
            }
            String nativeText = gauge || labsName ? (String) LABS_TEXT.get(type).invoke(element)
                    : (String) field(type, element, "translatedName");
            if (nativeText == null || nativeText.isEmpty()) {
                return;
            }
            List<String> shown = new ArrayList<>();
            shown.add(nativeText);
            shown.add(stack.getLocalizedName());
            for (IElement sibling : row) {
                shown.add(titleText(sibling));
            }
            String suffix = suffix(names, shown);
            if (!suffix.isEmpty()) {
                if (gauge) {
                    set(cache, element, append(nativeText, suffix));
                } else {
                    String style = labsName ? TextStyleClass.NAME.toString() : "";
                    replace(elements, index, new ElementText(style + append(nativeText, suffix)));
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Field field, Object element, Object value) {
        try {
            field.set(element, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static FluidStack fluid(IElement element) {
        Class<?> type = element.getClass();
        String name = type.getName();
        boolean gauge = (LABS + "LabsTankGaugeElement").equals(name);
        if (!gauge && !(LABS + "LabsFluidNameElement").equals(name)
                && !"mcjty.theoneprobe.apiimpl.elements.ElementFluidLabel".equals(name)) {
            return null;
        }
        if (gauge && !Boolean.TRUE.equals(field(type, element, "expandedView"))) {
            return null;
        }
        Object amount = field(type, element, "amount");
        Object cached = gauge ? field(type, element, "fluid") : null;
        Object id = field(type, element, "fluidName");
        Fluid fluid = cached instanceof Fluid ? (Fluid) cached
                : id instanceof String ? FluidRegistry.getFluid((String) id) : null;
        return fluid != null && amount instanceof Integer ? new FluidStack(fluid, (Integer) amount) : null;
    }

    private static Object field(Class<?> type, Object target, String name) {
        Optional<Field> found = findField(type, name);
        try {
            return found.isPresent() ? found.get().get(target) : null;
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private static Optional<Field> findField(Class<?> type, String name) {
        return FIELDS.get(type).computeIfAbsent(name, key -> {
            try {
                Field field = type.getDeclaredField(key);
                field.setAccessible(true);
                return Optional.of(field);
            } catch (ReflectiveOperationException | SecurityException | LinkageError ignored) {
                return Optional.empty();
            }
        });
    }

    private static List<IElement> children(IElement panel) {
        return ((AbstractElementPanelAccessor) panel).polyglot$getChildren();
    }

    private void replace(List<IElement> list, int index, IElement wrapper) {
        IElement original = list.set(index, wrapper);
        changes.push(() -> {
            int current = list.indexOf(wrapper);
            if (current >= 0) {
                list.set(current, original);
            }
        });
    }
}
