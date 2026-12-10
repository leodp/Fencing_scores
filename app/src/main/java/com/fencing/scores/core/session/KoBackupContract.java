package com.fencing.scores.core.session;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class KoBackupContract {
    public static final String META_PREFIX = "#META";
    public static final String ROSTER_PREFIX = "#ROSTER";
    public static final String ALIAS_PREFIX = "#ALIAS";
    public static final String GROUP_PREFIX = "#GROUP";
    public static final String POSITION_PREFIX = "#POS";

    private KoBackupContract() {}

    public static String packNames(String[] names) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < names.length; i++) {
            if (i > 0) json.append(',');
            json.append('"').append(escapeJson(names[i])).append('"');
        }
        json.append(']');
        return Base64.getEncoder().encodeToString(json.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static String[] unpackNames(String encoded) {
        if (encoded == null || encoded.isEmpty()) return new String[0];
        try {
            String json = new String(Base64.getDecoder().decode(encoded),
                StandardCharsets.UTF_8).trim();
            if (json.length() < 2 || json.charAt(0) != '[' || json.charAt(json.length() - 1) != ']') {
                throw new IllegalArgumentException("Invalid KO roster");
            }
            java.util.List<String> names = new java.util.ArrayList<>();
            String body = json.substring(1, json.length() - 1).trim();
            if (body.isEmpty()) return new String[0];
            int index = 0;
            while (index < body.length()) {
                while (index < body.length() && Character.isWhitespace(body.charAt(index))) index++;
                if (index >= body.length()) break;
                if (body.charAt(index) != '"') throw new IllegalArgumentException("Invalid KO roster");
                index++;
                StringBuilder name = new StringBuilder();
                while (index < body.length()) {
                    char character = body.charAt(index++);
                    if (character == '"') break;
                    if (character == '\\') {
                        if (index >= body.length()) throw new IllegalArgumentException("Invalid KO roster");
                        char escaped = body.charAt(index++);
                        if (escaped == 'n') name.append('\n');
                        else if (escaped == 'r') name.append('\r');
                        else if (escaped == '\\' || escaped == '"') name.append(escaped);
                        else if (escaped == 'u' && index + 4 <= body.length()) {
                            name.append((char) Integer.parseInt(body.substring(index, index + 4), 16));
                            index += 4;
                        } else throw new IllegalArgumentException("Invalid KO roster");
                    } else {
                        name.append(character);
                    }
                }
                names.add(name.toString());
                while (index < body.length() && Character.isWhitespace(body.charAt(index))) index++;
                if (index < body.length() && body.charAt(index) == ',') {
                    index++;
                } else if (index < body.length()) {
                    throw new IllegalArgumentException("Invalid KO roster");
                }
            }
            return names.toArray(new String[0]);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid KO roster", e);
        }
    }

    public static String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r");
    }

    public static String metaLine(int size, boolean repechage, int mode) {
        return "#META," + size + "," + repechage + "," + mode;
    }

    public static final class Metadata {
        public int koSize = 8;
        public boolean repechage;
        public int mode;
        public boolean foundMeta;
    }

    public static Metadata parseMetadata(Iterable<String> lines) {
        Metadata metadata = new Metadata();
        if (lines == null) return metadata;
        for (String line : lines) {
            if (line == null || !line.startsWith(META_PREFIX + ",")) continue;
            String[] parts = line.split(",", -1);
            metadata.foundMeta = true;
            if (parts.length >= 2) {
                try { metadata.koSize = Integer.parseInt(parts[1].trim()); } catch (Exception ignored) {}
            }
            if (parts.length >= 3) {
                metadata.repechage = Boolean.parseBoolean(parts[2].trim());
            }
            if (parts.length >= 4) {
                try { metadata.mode = Integer.parseInt(parts[3].trim()); } catch (Exception ignored) {}
            }
            break;
        }
        return metadata;
    }
}
