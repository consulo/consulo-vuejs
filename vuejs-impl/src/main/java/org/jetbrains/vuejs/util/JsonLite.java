package org.jetbrains.vuejs.util;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A minimal JSON reader for web-types files: objects are {@code Map}s, arrays {@code List}s, strings / numbers /
 * booleans their Java values. Malformed input ends the value early.
 */
public final class JsonLite {
    private final String myText;
    private int myPosition;

    private JsonLite(String text) {
        myText = text;
    }

    @Nullable
    public static Object parse(String text) {
        try {
            return new JsonLite(text).readValue();
        }
        catch (RuntimeException e) {
            return null;
        }
    }

    @Nullable
    private Object readValue() {
        skipWhitespace();
        if (myPosition >= myText.length()) {
            return null;
        }
        char c = myText.charAt(myPosition);
        switch (c) {
            case '{' -> {
                return readObject();
            }
            case '[' -> {
                return readArray();
            }
            case '"' -> {
                return readString();
            }
            default -> {
                int start = myPosition;
                while (myPosition < myText.length() && ",}] \n\r\t".indexOf(myText.charAt(myPosition)) < 0) {
                    myPosition++;
                }
                String literal = myText.substring(start, myPosition);
                return switch (literal) {
                    case "true" -> Boolean.TRUE;
                    case "false" -> Boolean.FALSE;
                    case "null" -> null;
                    default -> literal;
                };
            }
        }
    }

    private Map<String, Object> readObject() {
        Map<String, Object> result = new LinkedHashMap<>();
        myPosition++;
        while (true) {
            skipWhitespace();
            if (myText.charAt(myPosition) == '}') {
                myPosition++;
                return result;
            }
            String key = readString();
            skipWhitespace();
            myPosition++; // ':'
            result.put(key, readValue());
            skipWhitespace();
            if (myText.charAt(myPosition) == ',') {
                myPosition++;
            }
        }
    }

    private List<Object> readArray() {
        List<Object> result = new ArrayList<>();
        myPosition++;
        while (true) {
            skipWhitespace();
            if (myText.charAt(myPosition) == ']') {
                myPosition++;
                return result;
            }
            result.add(readValue());
            skipWhitespace();
            if (myText.charAt(myPosition) == ',') {
                myPosition++;
            }
        }
    }

    private String readString() {
        StringBuilder result = new StringBuilder();
        myPosition++;
        while (myText.charAt(myPosition) != '"') {
            char c = myText.charAt(myPosition++);
            if (c == '\\') {
                char escaped = myText.charAt(myPosition++);
                switch (escaped) {
                    case 'n' -> result.append('\n');
                    case 't' -> result.append('\t');
                    case 'u' -> {
                        result.append((char) Integer.parseInt(myText.substring(myPosition, myPosition + 4), 16));
                        myPosition += 4;
                    }
                    default -> result.append(escaped);
                }
            }
            else {
                result.append(c);
            }
        }
        myPosition++;
        return result.toString();
    }

    private void skipWhitespace() {
        while (myPosition < myText.length() && Character.isWhitespace(myText.charAt(myPosition))) {
            myPosition++;
        }
    }
}
