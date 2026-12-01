package com.starskyxiii.polyglottooltip.legacy.integration.names;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import net.minecraft.item.ItemStack;

public class Ae2VariantNameResolverTest {
    public enum Color {
        MAGENTA("Magenta"), BLUE("Blue");
        public final String unlocalizedName;
        Color(String key) { unlocalizedName = "gui.appliedenergistics2." + key; }
    }

    public enum GuiText {
        LightTunnel;
        public String getUnlocalized() { return "gui.appliedenergistics2." + name(); }
    }

    public enum Type {
        CABLE, P2P, OTHER;
        public boolean isCable() { return this == CABLE; }
        GuiText getExtraName() { return this == P2P ? GuiText.LightTunnel : null; }
    }

    // rv6 and UEL expose the same methods, including the package-private extra name.
    public static class ItemPart {
        private final Type type;
        ItemPart(Type type) { this.type = type; }
        public Type getTypeByStack(ItemStack stack) { return type; }
        public int variantOf(int meta) { return meta - 40; }
    }

    public static class PaintBall {
        public Color getColor(ItemStack stack) { return Color.MAGENTA; }
    }

    private final Map<String, String> zh = new HashMap<>();
    private final Map<String, String> en = new HashMap<>();

    private void entry(String key, String chinese, String english) {
        zh.put(key, chinese);
        en.put(key, english);
    }

    private ResolvedName resolve(Object item, int meta, String base, String actual) throws ReflectiveOperationException {
        Ae2VariantNameResolver resolver = new Ae2VariantNameResolver(new IntegrationGuard("names-ae2"),
                ItemPart.class, PaintBall.class);
        return resolver.name(item, null, meta, base, actual, zh::get, en::get, text -> null);
    }

    @Test
    public void cableAndTunnelUseRegisteredVariantAndGuiText() throws ReflectiveOperationException {
        entry("cable", "ME玻璃線纜", "ME Glass Cable");
        entry("tunnel", "P2P通道", "P2P Tunnel");
        entry(Color.BLUE.unlocalizedName, "藍色", "Blue");
        entry(GuiText.LightTunnel.getUnlocalized(), "光", "Light");
        assertEquals("ME Glass Cable - Blue", resolve(new ItemPart(Type.CABLE), 41, "cable", "ME玻璃線纜 - 藍色").name());
        assertEquals("P2P Tunnel - Light", resolve(new ItemPart(Type.P2P), 1, "tunnel", "P2P通道 - 光").name());
        assertNull(resolve(new ItemPart(Type.CABLE), 41, "cable", "自訂名稱"));
        assertNull(resolve(new ItemPart(Type.OTHER), 0, "tunnel", "P2P通道"));
    }

    @Test
    public void paintAddsLumenOnlyForLuminousMetadata() throws ReflectiveOperationException {
        entry("paint", "染色球", "Paint Ball");
        entry(Color.MAGENTA.unlocalizedName, "洋紅色", "Magenta");
        entry("gui.appliedenergistics2.Lumen", "夜光", "Lumen");
        assertEquals("Paint Ball - Magenta", resolve(new PaintBall(), 2, "paint", "染色球 - 洋紅色").name());
        assertEquals("Paint Ball - Lumen Magenta", resolve(new PaintBall(), 22, "paint", "染色球 - 夜光 洋紅色").name());
        assertNull(resolve(new PaintBall(), 22, "paint", "染色球 - 洋紅色"));
    }
}
