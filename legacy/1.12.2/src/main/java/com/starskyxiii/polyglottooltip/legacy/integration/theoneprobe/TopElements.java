package com.starskyxiii.polyglottooltip.legacy.integration.theoneprobe;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;

import com.starskyxiii.polyglottooltip.legacy.integration.hud.HudLines;
import com.starskyxiii.polyglottooltip.legacy.mixin.theoneprobe.AbstractElementPanelAccessor;

import mcjty.theoneprobe.api.ElementAlignment;
import mcjty.theoneprobe.api.IElement;
import mcjty.theoneprobe.apiimpl.elements.AbstractElementPanel;
import mcjty.theoneprobe.apiimpl.elements.ElementHorizontal;
import mcjty.theoneprobe.apiimpl.elements.ElementItemLabel;
import mcjty.theoneprobe.apiimpl.elements.ElementItemStack;
import mcjty.theoneprobe.apiimpl.elements.ElementText;
import mcjty.theoneprobe.apiimpl.elements.ElementVertical;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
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

    private final String prefix;
    private final Deque<Runnable> changes = new ArrayDeque<>();
    private IElement translatedTitle;

    TopElements(String prefix) {
        this.prefix = prefix;
    }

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
        boolean wrap = false;
        if (first instanceof ElementHorizontal) {
            titles = children(first);
            if (titles.size() < 2) {
                return;
            }
            icon = titles.get(0);
            index = 1;
            wrap = true;
        }
        if (titles.get(index) instanceof ElementVertical) {
            titles = children(titles.get(index));
            index = 0;
            wrap = false;
        }
        if (titles.isEmpty()) {
            return;
        }
        IElement title = titles.get(index);
        if ((LABS + "CustomNameElement").equals(title.getClass().getName())) {
            return;
        }
        ItemStack label = item(title);
        ItemStack picked = item(icon);
        if (renamed(label) || renamed(picked)) {
            return;
        }
        ItemStack stack = label == null || label.func_190926_b() ? picked : label;
        String shown = label == null ? titleText(title) : label.func_82833_r();
        List<String> lines = HudLines.compose(origin.names(stack).names(), prefix, Collections.singleton(shown));
        if (lines.isEmpty()) {
            return;
        }
        translatedTitle = title;
        if (wrap) {
            ElementVertical column = new ElementVertical(null, 0, ElementAlignment.ALIGN_TOPLEFT);
            column.element(title);
            for (String line : lines) {
                column.element(new ElementText(line));
            }
            replace(titles, index, column);
        } else {
            insert(titles, index + 1, lines);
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
        return element instanceof ElementText ? plainText(field(ElementText.class, element, "text")) : null;
    }

    static String plainText(Object value) {
        if (value instanceof ITextComponent) {
            value = ((ITextComponent) value).func_150260_c();
        }
        return value instanceof String ? STYLE.matcher((String) value).replaceAll("") : null;
    }

    void fluids(List<IElement> column, Function<FluidStack, List<String>> resolve) {
        for (int i = column.size() - 1; i >= 0; i--) {
            List<String> names = rowNames(column.get(i), resolve);
            insert(column, i + 1, HudLines.compose(names, prefix, Collections.emptyList()));
        }
    }

    private List<String> rowNames(IElement element, Function<FluidStack, List<String>> resolve) {
        if (element == translatedTitle) {
            return Collections.emptyList();
        }
        if (element instanceof ElementVertical) {
            fluids(children(element), resolve);
            return Collections.emptyList();
        }
        if (element instanceof AbstractElementPanel) {
            List<IElement> row = children(element);
            List<String> names = new ArrayList<>();
            for (IElement child : row) {
                names.addAll(rowNames(child, resolve));
            }
            if (names.isEmpty()) {
                return names;
            }
            List<String> shown = new ArrayList<>();
            for (IElement child : row) {
                shown.add(titleText(child));
            }
            return HudLines.compose(names, "", shown);
        }
        FluidStack fluid = fluid(element);
        if (fluid == null) {
            return Collections.emptyList();
        }
        List<String> shown = new ArrayList<>();
        shown.add(fluid.getLocalizedName());
        shown.add(plainText(field(element.getClass(), element, "translatedName")));
        return HudLines.compose(resolve.apply(fluid), "", shown);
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
        Optional<Field> found = FIELDS.get(type).computeIfAbsent(name, key -> {
            try {
                Field field = type.getDeclaredField(key);
                field.setAccessible(true);
                return Optional.of(field);
            } catch (ReflectiveOperationException | SecurityException | LinkageError ignored) {
                return Optional.empty();
            }
        });
        try {
            return found.isPresent() ? found.get().get(target) : null;
        } catch (IllegalAccessException ignored) {
            return null;
        }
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

    private void insert(List<IElement> list, int index, List<String> lines) {
        for (String line : lines) {
            ElementText added = new ElementText(line);
            list.add(index++, added);
            changes.push(() -> list.remove(added));
        }
    }
}
