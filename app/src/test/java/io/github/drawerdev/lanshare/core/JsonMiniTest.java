// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

public class JsonMiniTest {

    @Test
    public void testSerializeAndParseRoundTrip() throws Exception {
        JsonMini.JsonObject obj = JsonMini.object()
                .putVal("alias", "Android Device")
                .putVal("port", 8080)
                .putVal("size", 104857600L)
                .putVal("pinRequired", true)
                .putVal("tags", JsonMini.array().addVal("mobile").addVal("lan").addVal(123))
                .putVal("meta", JsonMini.object().putVal("version", "2.0").putVal("comment", "Hello \"world\"\nNew line"));

        String json = obj.toJson();
        Assert.assertNotNull(json);

        JsonMini.JsonObject parsed = JsonMini.parseObject(json);
        Assert.assertEquals("Android Device", parsed.getString("alias"));
        Assert.assertEquals(8080, parsed.getInt("port", 0));
        Assert.assertEquals(104857600L, parsed.getLong("size", 0L));
        Assert.assertTrue(parsed.getBoolean("pinRequired", false));

        JsonMini.JsonArray tags = parsed.getArray("tags");
        Assert.assertNotNull(tags);
        Assert.assertEquals(3, tags.size());
        Assert.assertEquals("mobile", tags.getString(0));
        Assert.assertEquals("lan", tags.getString(1));

        JsonMini.JsonObject meta = parsed.getObject("meta");
        Assert.assertNotNull(meta);
        Assert.assertEquals("2.0", meta.getString("version"));
        Assert.assertEquals("Hello \"world\"\nNew line", meta.getString("comment"));
    }

    @Test
    public void testParseJsonArray() throws Exception {
        String json = "[\"apple\", \"banana\", 42, false, null]";
        JsonMini.JsonArray arr = JsonMini.parseArray(json);
        Assert.assertEquals(5, arr.size());
        Assert.assertEquals("apple", arr.get(0));
        Assert.assertEquals("banana", arr.get(1));
        Assert.assertEquals(42, ((Number) arr.get(2)).intValue());
        Assert.assertEquals(Boolean.FALSE, arr.get(3));
        Assert.assertNull(arr.get(4));
    }

    @Test
    public void testParseUnicodeEscape() throws Exception {
        String json = "{\"greeting\":\"\\u3053\\u3093\\u306b\\u3061\\u306f\"}"; // こんにちは
        JsonMini.JsonObject parsed = JsonMini.parseObject(json);
        Assert.assertEquals("こんにちは", parsed.getString("greeting"));
    }

    @Test(expected = JsonMini.JsonSyntaxException.class)
    public void testMalformedJsonThrows() throws Exception {
        JsonMini.parseObject("{ unquotedKey: 123 }");
    }
}
