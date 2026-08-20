package learning.media.infrai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class JsonCodec {
    private JsonCodec() {
    }

    static String encode(Object value) {
        if (value == null) return "null";
        if (value instanceof String text) return '"' + escape(text) + '"';
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        if (value instanceof Map<?, ?> map) {
            List<String> entries = new ArrayList<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                entries.add(encode(String.valueOf(entry.getKey())) + ":" + encode(entry.getValue()));
            }
            return "{" + String.join(",", entries) + "}";
        }
        if (value instanceof Iterable<?> values) {
            List<String> items = new ArrayList<>();
            values.forEach(item -> items.add(encode(item)));
            return "[" + String.join(",", items) + "]";
        }
        throw new IllegalArgumentException("Cannot encode " + value.getClass().getName());
    }

    static Map<String, Object> decodeObject(String json) {
        Object value = new Parser(json).parseDocument();
        if (!(value instanceof Map<?, ?> raw)) throw new IllegalArgumentException("Expected a JSON object");
        Map<String, Object> result = new LinkedHashMap<>();
        raw.forEach((key, item) -> result.put(String.valueOf(key), item));
        return result;
    }

    private static String escape(String value) {
        StringBuilder out = new StringBuilder();
        for (char ch : value.toCharArray()) {
            switch (ch) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (ch < 0x20) out.append(String.format("\\u%04x", (int) ch));
                    else out.append(ch);
                }
            }
        }
        return out.toString();
    }

    private static final class Parser {
        private final String source;
        private int cursor;

        private Parser(String source) {
            this.source = source;
        }

        private Object parseDocument() {
            Object value = parseValue();
            whitespace();
            if (cursor != source.length()) throw invalid();
            return value;
        }

        private Object parseValue() {
            whitespace();
            if (cursor >= source.length()) throw invalid();
            return switch (source.charAt(cursor)) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't' -> literal("true", true);
                case 'f' -> literal("false", false);
                case 'n' -> literal("null", null);
                default -> parseNumber();
            };
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> object = new LinkedHashMap<>();
            cursor++;
            whitespace();
            if (take('}')) return object;
            do {
                whitespace();
                String key = parseString();
                whitespace();
                expect(':');
                object.put(key, parseValue());
                whitespace();
            } while (take(','));
            expect('}');
            return object;
        }

        private List<Object> parseArray() {
            List<Object> array = new ArrayList<>();
            cursor++;
            whitespace();
            if (take(']')) return array;
            do {
                array.add(parseValue());
                whitespace();
            } while (take(','));
            expect(']');
            return array;
        }

        private String parseString() {
            expect('"');
            StringBuilder out = new StringBuilder();
            while (cursor < source.length()) {
                char ch = source.charAt(cursor++);
                if (ch == '"') return out.toString();
                if (ch != '\\') {
                    out.append(ch);
                    continue;
                }
                if (cursor >= source.length()) throw invalid();
                char escaped = source.charAt(cursor++);
                switch (escaped) {
                    case '"', '\\', '/' -> out.append(escaped);
                    case 'b' -> out.append('\b');
                    case 'f' -> out.append('\f');
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case 'u' -> {
                        if (cursor + 4 > source.length()) throw invalid();
                        out.append((char) Integer.parseInt(source.substring(cursor, cursor + 4), 16));
                        cursor += 4;
                    }
                    default -> throw invalid();
                }
            }
            throw invalid();
        }

        private Object parseNumber() {
            int start = cursor;
            while (cursor < source.length() && "-+0123456789.eE".indexOf(source.charAt(cursor)) >= 0) cursor++;
            if (start == cursor) throw invalid();
            String number = source.substring(start, cursor);
            return number.contains(".") || number.contains("e") || number.contains("E")
                    ? Double.parseDouble(number) : Long.parseLong(number);
        }

        private Object literal(String text, Object value) {
            if (!source.startsWith(text, cursor)) throw invalid();
            cursor += text.length();
            return value;
        }

        private void whitespace() {
            while (cursor < source.length() && Character.isWhitespace(source.charAt(cursor))) cursor++;
        }

        private boolean take(char expected) {
            if (cursor < source.length() && source.charAt(cursor) == expected) {
                cursor++;
                return true;
            }
            return false;
        }

        private void expect(char expected) {
            if (!take(expected)) throw invalid();
        }

        private IllegalArgumentException invalid() {
            return new IllegalArgumentException("Invalid JSON at character " + cursor);
        }
    }
}
