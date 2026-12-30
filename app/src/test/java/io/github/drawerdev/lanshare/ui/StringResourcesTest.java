// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/** The two languages must have the same names and the same format arguments. */
public class StringResourcesTest {

    private static final Pattern ARGUMENT = Pattern.compile("%%|%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[a-zA-Z]");

    private static String arguments(String text) {
        List<String> found = new ArrayList<String>();
        Matcher m = ARGUMENT.matcher(text);
        while (m.find()) {
            found.add(m.group());
        }
        Collections.sort(found);
        return found.toString();
    }

    /** Name of each string and plural to the arguments it takes. */
    private static Map<String, String> load(String path) throws Exception {
        NodeList nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new File(path)).getDocumentElement().getChildNodes();
        Map<String, String> result = new TreeMap<String, String>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (!(node instanceof Element)) {
                continue;
            }
            Element e = (Element) node;
            if ("false".equals(e.getAttribute("translatable"))) {
                continue;
            }
            String name = e.getTagName() + " " + e.getAttribute("name");
            if ("plurals".equals(e.getTagName())) {
                NodeList items = e.getElementsByTagName("item");
                String first = arguments(items.item(0).getTextContent());
                for (int j = 1; j < items.getLength(); j++) {
                    assertEquals(name, first, arguments(items.item(j).getTextContent()));
                }
                result.put(name, first);
            } else {
                result.put(name, arguments(e.getTextContent()));
            }
        }
        return result;
    }

    @Test
    public void testEncryptionStringsAreInBothLanguages() throws Exception {
        String[] names = {"link_pinned", "link_encrypted", "link_plain", "fail_peer_unverified",
                "fail_peer_unverified_advice", "fail_no_encryption", "fail_no_encryption_advice",
                "btn_send_plain", "about_app_unencrypted"};
        for (String path : new String[] {"src/main/res/values/strings.xml", "src/main/res/values-ja/strings.xml"}) {
            Map<String, String> strings = load(path);
            for (String name : names) {
                assertTrue(path + " " + name, strings.containsKey("string " + name));
            }
        }
    }

    @Test
    public void testNoOldNameInStrings() throws Exception {
        for (String path : new String[] {"src/main/res/values/strings.xml", "src/main/res/values-ja/strings.xml"}) {
            String text = new String(Files.readAllBytes(new File(path).toPath()), "UTF-8");
            assertFalse(path, text.toLowerCase(Locale.ROOT).contains("pockethop"));
        }
    }

    @Test
    public void testLanguagesMatch() throws Exception {
        assertEquals(load("src/main/res/values/strings.xml"), load("src/main/res/values-ja/strings.xml"));
    }
}
