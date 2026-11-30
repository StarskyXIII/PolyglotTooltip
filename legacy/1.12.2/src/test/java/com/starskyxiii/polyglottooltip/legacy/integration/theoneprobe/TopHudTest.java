package com.starskyxiii.polyglottooltip.legacy.integration.theoneprobe;

import static org.junit.Assert.*;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.junit.BeforeClass;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.integration.hud.HudLines;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryNames;
import com.starskyxiii.polyglottooltip.legacy.mixin.theoneprobe.AbstractElementPanelAccessor;

import mcjty.theoneprobe.api.ElementAlignment;
import mcjty.theoneprobe.api.IElement;
import mcjty.theoneprobe.apiimpl.ProbeInfo;
import mcjty.theoneprobe.apiimpl.elements.AbstractElementPanel;
import mcjty.theoneprobe.apiimpl.elements.ElementHorizontal;
import mcjty.theoneprobe.apiimpl.elements.ElementItemLabel;
import mcjty.theoneprobe.apiimpl.elements.ElementItemStack;
import mcjty.theoneprobe.apiimpl.elements.ElementText;
import mcjty.theoneprobe.apiimpl.elements.ElementVertical;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

public class TopHudTest {
    private static final TopHud.Origin STONE = stack -> SecondaryNames.of("Primary", Collections.singletonList("en_us"),
            Collections.singletonMap("en_us", "Stone"), true, "zh_tw");

    @BeforeClass
    public static void bootstrap() {
        Bootstrap.func_151354_b();
    }

    @Test
    public void titleColumnInsertsBeforeModNameAndRestoresTheSameElements() throws Exception {
        ProbeInfo info = new ProbeInfo();
        Row row = new Row();
        Column column = new Column();
        IElement title = new ElementText("Primary");
        IElement mod = new ElementText("Minecraft");
        column.element(title).element(mod);
        row.element(new ElementText("icon")).element(column);
        info.element(row);
        TopElements edits = new TopElements(">");
        edits.header(info.getElements(), STONE);
        assertEquals(">Stone", text(column.children().get(1)));
        assertSame(mod, column.children().get(2));
        edits.undo();
        assertEquals(Arrays.asList(title, mod), column.children());
        assertSame(row, info.getElements().get(0));
    }

    @Test
    public void inlineTitleIsWrappedOnlyDuringRender() throws Exception {
        ProbeInfo info = new ProbeInfo();
        Row row = new Row();
        IElement icon = new ElementText("icon");
        IElement title = new ElementText("Primary");
        row.element(icon).element(title);
        info.element(row);
        TopElements edits = new TopElements("");
        edits.header(info.getElements(), STONE);
        ElementVertical wrapper = (ElementVertical) row.children().get(1);
        Field field = AbstractElementPanel.class.getDeclaredField("children");
        field.setAccessible(true);
        List<?> lines = (List<?>) field.get(wrapper);
        assertSame(title, lines.get(0));
        assertEquals("Stone", text((IElement) lines.get(1)));
        edits.undo();
        assertEquals(Arrays.asList(icon, title), row.children());
    }

    @Test
    public void directVerticalHeaderAndFlatHeaderRestoreExactly() throws Exception {
        for (boolean nested : Arrays.asList(false, true)) {
            ProbeInfo info = new ProbeInfo();
            Column column = new Column();
            if (nested) {
                info.element(column);
            }
            List<IElement> list = nested ? column.children() : info.getElements();
            IElement title = new ElementText("Primary");
            list.add(title);
            TopElements edits = new TopElements("");
            edits.header(info.getElements(), STONE);
            assertEquals("Stone", text(list.get(1)));
            edits.undo();
            assertEquals(Collections.singletonList(title), list);
        }
    }

    @Test
    public void delayedAndFadingInfoKeepTheirOwnRegisteredOrigin() {
        ProbeInfo lastPair = new ProbeInfo();
        ProbeInfo current = new ProbeInfo();
        BlockPos pos = new BlockPos(11, 22, 33);
        TopHud.registerBlock(-1, pos, lastPair);
        UUID id = UUID.randomUUID();
        TopHud.registerEntity(id, current);
        TopHud.BlockOrigin previous = (TopHud.BlockOrigin) TopHud.origin(lastPair);
        assertEquals(-1, previous.dimension);
        assertEquals(pos, previous.pos);
        assertEquals(id, ((TopHud.EntityOrigin) TopHud.origin(current)).id);
        assertNull(TopHud.origin(new ProbeInfo()));
    }

    @Test
    public void nestedRenderAndExceptionalExitRestoreBothCachedTrees() {
        ProbeInfo original = new ProbeInfo();
        IElement title = new ElementText("Primary");
        original.element(title);
        ProbeInfo nested = new ProbeInfo();
        nested.element(title);
        TopHud.register(original, STONE);
        TopHud.register(nested, STONE);
        IntegrationGuard previousGuard = TopIntegration.active;
        TopIntegration.active = new IntegrationGuard("top");
        TopHud.RenderFrame previous = TopHud.currentFrame();
        try {
            TopHud.beginRender(original);
            assertEquals(2, original.getElements().size());
            TopHud.beginRender(original);
            assertEquals(2, original.getElements().size());
            TopHud.endRender();
            assertEquals(2, original.getElements().size());
            TopHud.beginRender(nested);
            assertEquals(2, nested.getElements().size());
            // Both native calls exit before their RETURN injections.
        } finally {
            TopHud.restore(previous);
            TopIntegration.active = previousGuard;
        }
        assertEquals(Collections.singletonList(title), original.getElements());
        assertEquals(Collections.singletonList(title), nested.getElements());
        assertSame(previous, TopHud.currentFrame());
    }

    @Test
    public void usesTitleStackBeforeIconAndFallsBackToIconForTextTitles() {
        ItemStack icon = new ItemStack(Items.field_151045_i);
        ItemStack label = new ItemStack(Items.field_151046_w);
        ProbeInfo info = new ProbeInfo();
        Row row = new Row();
        row.element(new ElementItemStack(icon, null)).element(new ElementItemLabel(label));
        info.element(row);
        TopElements edits = new TopElements("");
        edits.header(info.getElements(), stack -> {
            assertSame(label, stack);
            return STONE.names(stack);
        });
        edits.undo();
        row.children().set(1, new ElementText("Primary"));
        edits.header(info.getElements(), stack -> {
            assertSame(icon, stack);
            return STONE.names(stack);
        });
        edits.undo();
        assertEquals(2, row.children().size());
    }

    @Test
    public void deduplicatesTopStyleAndFormattingInBothTextFormats() {
        String title = "{=NAME=}\u00a7eStone";
        assertTrue(HudLines.compose(Collections.singletonList("Stone"), "",
                Collections.singleton(TopElements.plainText(title))).isEmpty());
        ProbeInfo info = new ProbeInfo();
        info.element(new ElementText(new TextComponentString(title)));
        new TopElements("").header(info.getElements(), STONE);
        assertEquals(1, info.getElements().size());
    }

    @Test
    public void customTitlesAndRenamedStacksSkipResolution() throws Exception {
        ProbeInfo info = new ProbeInfo();
        Row row = new Row();
        row.element(new ElementText("icon"));
        row.element(fixture("com.nomiceu.nomilabs.integration.top.CustomNameElement"));
        info.element(row);
        TopHud.Origin unexpected = stack -> { throw new AssertionError("resolved a custom title"); };
        TopElements edits = new TopElements("");
        edits.header(info.getElements(), unexpected);
        ItemStack renamed = new ItemStack(Items.field_151045_i).func_151001_c("Personal name");
        row.children().set(1, new ElementItemLabel(renamed));
        edits.header(info.getElements(), unexpected);
        assertEquals(2, row.children().size());
    }

    @Test
    public void fluidRowsResolveRegisteredAndCachedFluidsOnlyWhenVisible() throws Exception {
        for (String type : Arrays.asList("mcjty.theoneprobe.apiimpl.elements.ElementFluidLabel",
                "com.nomiceu.nomilabs.integration.top.LabsFluidNameElement",
                "com.nomiceu.nomilabs.integration.top.LabsTankGaugeElement")) {
            IElement element = fixture(type);
            boolean gauge = type.endsWith("GaugeElement");
            if (gauge) {
                element.getClass().getField("fluid").set(element, FluidRegistry.LAVA);
            }
            ProbeInfo info = new ProbeInfo();
            Row row = new Row();
            row.element(element).element(new ElementText("{=NAME=}Already shown"));
            info.element(row);
            TopElements edits = new TopElements(">");
            edits.fluids(info.getElements(), stack -> {
                assertSame(gauge ? FluidRegistry.LAVA : FluidRegistry.WATER, stack.getFluid());
                assertEquals(750, stack.amount);
                return Arrays.asList("Already shown", "Secondary", "Secondary");
            });
            assertEquals(2, info.getElements().size());
            assertEquals(">Secondary", text(info.getElements().get(1)));
            edits.undo();
            assertEquals(Collections.singletonList(row), info.getElements());
            assertSame(element, row.children().get(0));
            if (gauge) {
                element.getClass().getField("expandedView").setBoolean(element, false);
                edits.fluids(info.getElements(), stack -> { throw new AssertionError("collapsed gauge"); });
                assertEquals(Collections.singletonList(row), info.getElements());
            }
        }
    }

    private static String text(IElement element) throws Exception {
        Field field = ElementText.class.getDeclaredField("text");
        field.setAccessible(true);
        return ((ITextComponent) field.get(element)).func_150260_c();
    }

    private static final class Column extends ElementVertical implements AbstractElementPanelAccessor {
        Column() { super(null, 2, ElementAlignment.ALIGN_TOPLEFT); }
        List<IElement> children() { return children; }
        public List<IElement> polyglot$getChildren() { return children; }
    }

    private static final class Row extends ElementHorizontal implements AbstractElementPanelAccessor {
        Row() { super(null, 2, ElementAlignment.ALIGN_TOPLEFT); }
        List<IElement> children() { return children; }
        public List<IElement> polyglot$getChildren() { return children; }
    }

    // Load each optional class name and field contract without installing the addon.
    public static class OptionalElement extends ElementText {
        public String fluidName = "water";
        public int amount = 750;
        public Fluid fluid;
        public boolean expandedView = true;
        public OptionalElement() { super("fluid"); }
    }

    private static IElement fixture(String name) throws Exception {
        ClassReader reader = new ClassReader(OptionalElement.class.getName());
        ClassWriter writer = new ClassWriter(0);
        reader.accept(new ClassRemapper(writer, new SimpleRemapper(reader.getClassName(), name.replace('.', '/'))), 0);
        byte[] bytes = writer.toByteArray();
        class FixtureLoader extends ClassLoader {
            FixtureLoader() { super(TopHudTest.class.getClassLoader()); }
            Class<?> loadFixture() { return defineClass(name, bytes, 0, bytes.length); }
        }
        return (IElement) new FixtureLoader().loadFixture().getConstructor().newInstance();
    }
}
