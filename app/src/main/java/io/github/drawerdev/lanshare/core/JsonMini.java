// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight, zero-dependency JSON parser and serializer.
 * Supports JSON Objects (LinkedHashMap), Arrays (ArrayList), Strings, Numbers, Booleans, and Null.
 * Compatible with Android API 9+.
 */
public final class JsonMini {

    public static final class JsonSyntaxException extends IOException {
        public JsonSyntaxException(String message) {
            super(message);
        }
    }

    /**
     * Map representing a JSON Object with convenience typed accessors and fluent building.
     */
    public static final class JsonObject extends LinkedHashMap<String, Object> {

        public JsonObject() {
            super();
        }

        public JsonObject(Map<String, ?> m) {
            super(m);
        }

        public JsonObject putVal(String key, Object value) {
            put(key, value);
            return this;
        }

        public String getString(String key) {
            return getString(key, null);
        }

        public String getString(String key, String defaultValue) {
            Object val = get(key);
            return (val != null) ? String.valueOf(val) : defaultValue;
        }

        public int getInt(String key, int defaultValue) {
            Object val = get(key);
            if (val instanceof Number) {
                return ((Number) val).intValue();
            }
            if (val instanceof String) {
                try {
                    return Integer.parseInt((String) val);
                } catch (NumberFormatException ignored) {
                }
            }
            return defaultValue;
        }

        public long getLong(String key, long defaultValue) {
            Object val = get(key);
            if (val instanceof Number) {
                return ((Number) val).longValue();
            }
            if (val instanceof String) {
                try {
                    return Long.parseLong((String) val);
                } catch (NumberFormatException ignored) {
                }
            }
            return defaultValue;
        }

        public boolean getBoolean(String key, boolean defaultValue) {
            Object val = get(key);
            if (val instanceof Boolean) {
                return ((Boolean) val).booleanValue();
            }
            if (val instanceof String) {
                return Boolean.parseBoolean((String) val);
            }
            return defaultValue;
        }

        public JsonObject getObject(String key) {
            Object val = get(key);
            if (val instanceof JsonObject) {
                return (JsonObject) val;
            }
            if (val instanceof Map) {
                return new JsonObject((Map<String, ?>) val);
            }
            return null;
        }

        public JsonArray getArray(String key) {
            Object val = get(key);
            if (val instanceof JsonArray) {
                return (JsonArray) val;
            }
            if (val instanceof List) {
                return new JsonArray((List<?>) val);
            }
            return null;
        }

        public String toJson() {
            return JsonMini.toJson(this);
        }
    }

    /**
     * List representing a JSON Array with convenience accessors and fluent building.
     */
    public static final class JsonArray extends ArrayList<Object> {

        public JsonArray() {
            super();
        }

        public JsonArray(List<?> list) {
            super(list);
        }

        public JsonArray addVal(Object value) {
            add(value);
            return this;
        }

        public JsonObject getObject(int index) {
            Object val = get(index);
            if (val instanceof JsonObject) {
                return (JsonObject) val;
            }
            if (val instanceof Map) {
                return new JsonObject((Map<String, ?>) val);
            }
            return null;
        }

        public String getString(int index) {
            Object val = get(index);
            return (val != null) ? String.valueOf(val) : null;
        }

        public String toJson() {
            return JsonMini.toJson(this);
        }
    }

    private JsonMini() {
    }

    public static JsonObject object() {
        return new JsonObject();
    }

    public static JsonArray array() {
        return new JsonArray();
    }

    /**
     * Serializes an object (Map, List, Number, String, Boolean, null) into a JSON string.
     *
     * @param value Java object
     * @return JSON string
     */
    public static String toJson(Object value) {
        StringBuilder sb = new StringBuilder();
        serializeValue(value, sb);
        return sb.toString();
    }

    private static void serializeValue(Object value, StringBuilder sb) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof Boolean) {
            sb.append(value.toString());
        } else if (value instanceof Number) {
            sb.append(value.toString());
        } else if (value instanceof String || value instanceof Character) {
            escapeString(value.toString(), sb);
        } else if (value instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) value;
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                escapeString(String.valueOf(entry.getKey()), sb);
                sb.append(':');
                serializeValue(entry.getValue(), sb);
            }
            sb.append('}');
        } else if (value instanceof List) {
            List<?> list = (List<?>) value;
            sb.append('[');
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                serializeValue(list.get(i), sb);
            }
            sb.append(']');
        } else if (value.getClass().isArray()) {
            if (value instanceof Object[]) {
                Object[] arr = (Object[]) value;
                sb.append('[');
                for (int i = 0; i < arr.length; i++) {
                    if (i > 0) sb.append(',');
                    serializeValue(arr[i], sb);
                }
                sb.append(']');
            } else if (value instanceof byte[]) {
                byte[] arr = (byte[]) value;
                sb.append('[');
                for (int i = 0; i < arr.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(arr[i]);
                }
                sb.append(']');
            } else if (value instanceof int[]) {
                int[] arr = (int[]) value;
                sb.append('[');
                for (int i = 0; i < arr.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(arr[i]);
                }
                sb.append(']');
            } else if (value instanceof long[]) {
                long[] arr = (long[]) value;
                sb.append('[');
                for (int i = 0; i < arr.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(arr[i]);
                }
                sb.append(']');
            } else if (value instanceof boolean[]) {
                boolean[] arr = (boolean[]) value;
                sb.append('[');
                for (int i = 0; i < arr.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(arr[i]);
                }
                sb.append(']');
            }
        } else {
            escapeString(value.toString(), sb);
        }
    }

    private static void escapeString(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 32 || c >= 127) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        sb.append('"');
    }

    /**
     * Parses a JSON string into a JsonObject.
     *
     * @param json input text
     * @return parsed JsonObject
     * @throws JsonSyntaxException on syntax error
     */
    public static JsonObject parseObject(String json) throws JsonSyntaxException {
        Object res = parse(json);
        if (res instanceof JsonObject) {
            return (JsonObject) res;
        }
        throw new JsonSyntaxException("Expected JSON object but got " + (res != null ? res.getClass().getSimpleName() : "null"));
    }

    /**
     * Parses a JSON string into a JsonArray.
     *
     * @param json input text
     * @return parsed JsonArray
     * @throws JsonSyntaxException on syntax error
     */
    public static JsonArray parseArray(String json) throws JsonSyntaxException {
        Object res = parse(json);
        if (res instanceof JsonArray) {
            return (JsonArray) res;
        }
        throw new JsonSyntaxException("Expected JSON array but got " + (res != null ? res.getClass().getSimpleName() : "null"));
    }

    /**
     * Parses any JSON value (Object, Array, String, Number, Boolean, null).
     *
     * @param json input text
     * @return parsed value
     * @throws JsonSyntaxException on syntax error
     */
    public static Object parse(String json) throws JsonSyntaxException {
        if (json == null) {
            throw new JsonSyntaxException("Null JSON string");
        }
        Parser parser = new Parser(json);
        Object val = parser.parseValue();
        parser.skipWhitespace();
        if (parser.hasMore()) {
            throw new JsonSyntaxException("Unexpected character after JSON end at index " + parser.pos);
        }
        return val;
    }

    private static final class Parser {
        private final String src;
        private int pos = 0;

        public Parser(String src) {
            this.src = src;
        }

        public boolean hasMore() {
            return pos < src.length();
        }

        public void skipWhitespace() {
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        public Object parseValue() throws JsonSyntaxException {
            skipWhitespace();
            if (!hasMore()) {
                throw new JsonSyntaxException("Unexpected EOF");
            }
            char c = src.charAt(pos);
            if (c == '{') {
                return parseObject();
            } else if (c == '[') {
                return parseArray();
            } else if (c == '"') {
                return parseString();
            } else if (c == 't' || c == 'f') {
                return parseBoolean();
            } else if (c == 'n') {
                return parseNull();
            } else if (c == '-' || (c >= '0' && c <= '9')) {
                return parseNumber();
            }
            throw new JsonSyntaxException("Unexpected character '" + c + "' at position " + pos);
        }

        private JsonObject parseObject() throws JsonSyntaxException {
            JsonObject obj = new JsonObject();
            pos++; // skip '{'
            skipWhitespace();
            if (pos < src.length() && src.charAt(pos) == '}') {
                pos++;
                return obj;
            }

            while (true) {
                skipWhitespace();
                if (!hasMore()) {
                    throw new JsonSyntaxException("Unclosed object");
                }
                if (src.charAt(pos) != '"') {
                    throw new JsonSyntaxException("Expected quoted string key at position " + pos);
                }
                String key = parseString();
                skipWhitespace();
                if (!hasMore() || src.charAt(pos) != ':') {
                    throw new JsonSyntaxException("Expected ':' at position " + pos);
                }
                pos++; // skip ':'
                Object val = parseValue();
                obj.put(key, val);

                skipWhitespace();
                if (!hasMore()) {
                    throw new JsonSyntaxException("Unclosed object");
                }
                char next = src.charAt(pos);
                if (next == '}') {
                    pos++;
                    break;
                } else if (next == ',') {
                    pos++;
                } else {
                    throw new JsonSyntaxException("Expected ',' or '}' at position " + pos);
                }
            }
            return obj;
        }

        private JsonArray parseArray() throws JsonSyntaxException {
            JsonArray arr = new JsonArray();
            pos++; // skip '['
            skipWhitespace();
            if (pos < src.length() && src.charAt(pos) == ']') {
                pos++;
                return arr;
            }

            while (true) {
                Object val = parseValue();
                arr.add(val);
                skipWhitespace();
                if (!hasMore()) {
                    throw new JsonSyntaxException("Unclosed array");
                }
                char next = src.charAt(pos);
                if (next == ']') {
                    pos++;
                    break;
                } else if (next == ',') {
                    pos++;
                } else {
                    throw new JsonSyntaxException("Expected ',' or ']' at position " + pos);
                }
            }
            return arr;
        }

        private String parseString() throws JsonSyntaxException {
            pos++; // skip opening '"'
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (!hasMore()) {
                        throw new JsonSyntaxException("Unterminated escape sequence");
                    }
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"':
                            sb.append('"');
                            break;
                        case '\\':
                            sb.append('\\');
                            break;
                        case '/':
                            sb.append('/');
                            break;
                        case 'b':
                            sb.append('\b');
                            break;
                        case 'f':
                            sb.append('\f');
                            break;
                        case 'n':
                            sb.append('\n');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            if (pos + 4 > src.length()) {
                                throw new JsonSyntaxException("Invalid unicode escape");
                            }
                            String hex = src.substring(pos, pos + 4);
                            pos += 4;
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException e) {
                                throw new JsonSyntaxException("Invalid hex in unicode escape: " + hex);
                            }
                            break;
                        default:
                            sb.append(esc);
                            break;
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new JsonSyntaxException("Unclosed string literal");
        }

        private Boolean parseBoolean() throws JsonSyntaxException {
            if (src.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            } else if (src.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            throw new JsonSyntaxException("Invalid boolean literal at position " + pos);
        }

        private Object parseNull() throws JsonSyntaxException {
            if (src.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            throw new JsonSyntaxException("Invalid null literal at position " + pos);
        }

        private Number parseNumber() throws JsonSyntaxException {
            int start = pos;
            if (src.charAt(pos) == '-') {
                pos++;
            }
            while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                pos++;
            }
            boolean isFloat = false;
            if (pos < src.length() && src.charAt(pos) == '.') {
                isFloat = true;
                pos++;
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                    pos++;
                }
            }
            if (pos < src.length() && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
                isFloat = true;
                pos++;
                if (pos < src.length() && (src.charAt(pos) == '+' || src.charAt(pos) == '-')) {
                    pos++;
                }
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                    pos++;
                }
            }

            String numStr = src.substring(start, pos);
            try {
                if (isFloat) {
                    return Double.parseDouble(numStr);
                }
                long val = Long.parseLong(numStr);
                if (val >= Integer.MIN_VALUE && val <= Integer.MAX_VALUE) {
                    return Integer.valueOf((int) val);
                }
                return Long.valueOf(val);
            } catch (NumberFormatException e) {
                throw new JsonSyntaxException("Invalid number: " + numStr);
            }
        }
    }
}
