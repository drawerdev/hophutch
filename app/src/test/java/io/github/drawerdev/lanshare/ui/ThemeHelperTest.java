// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Unit tests for ThemeHelper theme preference resolution and palette constants.
 */
public class ThemeHelperTest {

    @Test
    public void testIsDarkExplicitPreferences() {
        assertTrue(ThemeHelper.isDark(null, ThemeHelper.THEME_DARK));
        assertFalse(ThemeHelper.isDark(null, ThemeHelper.THEME_LIGHT));
        assertFalse(ThemeHelper.isDark(null, ThemeHelper.THEME_SYSTEM));
    }

    @Test
    public void testPaletteColorTokens() {
        // Light vs dark contrasts
        assertNotEquals(ThemeHelper.COLOR_BG_CANVAS_LIGHT, ThemeHelper.COLOR_BG_CANVAS_DARK);
        assertNotEquals(ThemeHelper.COLOR_BG_SURFACE_LIGHT, ThemeHelper.COLOR_BG_SURFACE_DARK);
        assertNotEquals(ThemeHelper.COLOR_TEXT_PRIMARY_LIGHT, ThemeHelper.COLOR_TEXT_PRIMARY_DARK);
        assertNotEquals(ThemeHelper.COLOR_BORDER_SUBTLE_LIGHT, ThemeHelper.COLOR_BORDER_SUBTLE_DARK);

        // Alpha channel must be 0xFF for all solid colors
        assertEquals(0xFF000000, ThemeHelper.COLOR_BG_CANVAS_DARK & 0xFF000000);
        assertEquals(0xFF000000, ThemeHelper.COLOR_BG_SURFACE_DARK & 0xFF000000);
        assertEquals(0xFF000000, ThemeHelper.COLOR_TEXT_PRIMARY_DARK & 0xFF000000);
        assertEquals(0xFF000000, ThemeHelper.COLOR_BORDER_SUBTLE_DARK & 0xFF000000);
        assertEquals(0xFF000000, ThemeHelper.COLOR_WHITE & 0xFF000000);
    }

    private static Map<String, Integer> colorsXml() throws Exception {
        NodeList nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new File("src/main/res/values/colors.xml")).getElementsByTagName("color");
        Map<String, Integer> colors = new HashMap<String, Integer>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Element e = (Element) nodes.item(i);
            String hex = e.getTextContent().trim().substring(1);
            long value = Long.parseLong(hex, 16);
            if (hex.length() == 6) {
                value |= 0xFF000000L;
            }
            colors.put(e.getAttribute("name"), (int) value);
        }
        return colors;
    }

    @Test
    public void testConstantsMatchColorsXml() throws Exception {
        Object[][] pairs = {
                {"bg_canvas", ThemeHelper.COLOR_BG_CANVAS_LIGHT},
                {"bg_canvas_dark", ThemeHelper.COLOR_BG_CANVAS_DARK},
                {"bg_surface", ThemeHelper.COLOR_BG_SURFACE_LIGHT},
                {"bg_surface_dark", ThemeHelper.COLOR_BG_SURFACE_DARK},
                {"bg_subtle", ThemeHelper.COLOR_BG_SUBTLE_LIGHT},
                {"bg_subtle_dark", ThemeHelper.COLOR_BG_SUBTLE_DARK},
                {"border_subtle", ThemeHelper.COLOR_BORDER_SUBTLE_LIGHT},
                {"border_subtle_dark", ThemeHelper.COLOR_BORDER_SUBTLE_DARK},
                {"border_pressed", ThemeHelper.COLOR_BORDER_PRESSED_LIGHT},
                {"border_pressed_dark", ThemeHelper.COLOR_BORDER_PRESSED_DARK},
                {"text_primary", ThemeHelper.COLOR_TEXT_PRIMARY_LIGHT},
                {"text_primary_dark", ThemeHelper.COLOR_TEXT_PRIMARY_DARK},
                {"text_secondary", ThemeHelper.COLOR_TEXT_SECONDARY_LIGHT},
                {"text_secondary_dark", ThemeHelper.COLOR_TEXT_SECONDARY_DARK},
                {"text_muted", ThemeHelper.COLOR_TEXT_MUTED_LIGHT},
                {"text_muted_dark", ThemeHelper.COLOR_TEXT_MUTED_DARK},
                {"accent_primary", ThemeHelper.COLOR_ACCENT},
                {"accent_pressed", ThemeHelper.COLOR_ACCENT_PRESSED},
                {"on_accent", ThemeHelper.COLOR_ON_ACCENT},
                {"on_accent_dark", ThemeHelper.COLOR_ON_ACCENT},
                {"accent_text", ThemeHelper.COLOR_ACCENT_TEXT_LIGHT},
                {"accent_text_dark", ThemeHelper.COLOR_ACCENT_TEXT_DARK},
                {"info_text", ThemeHelper.COLOR_INFO_TEXT_LIGHT},
                {"info_text_dark", ThemeHelper.COLOR_INFO_TEXT_DARK},
                {"info_soft", ThemeHelper.COLOR_INFO_SOFT_LIGHT},
                {"info_soft_dark", ThemeHelper.COLOR_INFO_SOFT_DARK},
                {"status_success", ThemeHelper.COLOR_SUCCESS_LIGHT},
                {"status_success_dark", ThemeHelper.COLOR_SUCCESS_DARK},
                {"status_danger_text", ThemeHelper.COLOR_DANGER_LIGHT},
                {"status_danger_text_dark", ThemeHelper.COLOR_DANGER_DARK},
                {"items_box", ThemeHelper.COLOR_ITEMS_BOX_LIGHT},
                {"items_box_dark", ThemeHelper.COLOR_ITEMS_BOX_DARK},
                {"rabbit_edge", ThemeHelper.COLOR_RABBIT_EDGE_LIGHT}};
        Map<String, Integer> colors = colorsXml();
        for (int i = 0; i < pairs.length; i++) {
            assertEquals((String) pairs[i][0], pairs[i][1], colors.get(pairs[i][0]));
        }
    }

    private static double luminance(int color) {
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = ((color >> (16 - 8 * i)) & 0xFF) / 255.0;
            c[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    private static void assertReadable(String what, int text, int background) {
        double a = luminance(text);
        double b = luminance(background);
        double ratio = (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
        assertTrue(what + " contrast " + ratio, ratio >= 4.5);
    }

    @Test
    public void testTextColorsAreReadable() throws Exception {
        Map<String, Integer> colors = colorsXml();
        String[] texts = {"text_primary", "text_secondary", "text_muted", "accent_text", "info_text",
                "status_success", "status_danger_text"};
        String[] backgrounds = {"bg_canvas", "bg_surface", "bg_subtle"};
        String[] themes = {"", "_dark"};
        for (int t = 0; t < themes.length; t++) {
            for (int i = 0; i < texts.length; i++) {
                for (int j = 0; j < backgrounds.length; j++) {
                    assertReadable(texts[i] + themes[t] + " on " + backgrounds[j] + themes[t],
                            colors.get(texts[i] + themes[t]), colors.get(backgrounds[j] + themes[t]));
                }
            }
            assertReadable("PocketHop badge" + themes[t],
                    colors.get("info_text" + themes[t]), colors.get("info_soft" + themes[t]));
            assertReadable("LocalSend badge" + themes[t],
                    colors.get("text_secondary" + themes[t]), colors.get("bg_subtle" + themes[t]));
        }
        assertReadable("on accent", colors.get("on_accent"), colors.get("accent_primary"));
        assertReadable("on pressed accent", colors.get("on_accent"), colors.get("accent_pressed"));
        assertReadable("on danger", ThemeHelper.COLOR_WHITE, colors.get("status_danger"));
        assertReadable("on pressed danger", ThemeHelper.COLOR_WHITE, colors.get("status_danger_pressed"));
    }

    @Test
    public void testDpToPxNullContextFallback() {
        assertEquals(10, ThemeHelper.dpToPx(null, 10));
        assertEquals(0, ThemeHelper.dpToPx(null, 0));
    }
}
