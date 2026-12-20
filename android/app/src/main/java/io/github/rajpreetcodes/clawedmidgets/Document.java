package io.github.rajpreetcodes.clawedmidgets;

import com.google.gson.*;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;

final class Document {
    static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    static final List<String> THEMES = List.of("paper", "midnight", "lilac", "mint", "peach");
    static final List<String> STARTERS = List.of("Water", "Scoreboard", "Checklist", "Countdown", "Chart", "Live feed");

    static JsonObject fromQR(String code) {
        String hint = "Scan the widget code from Send to phone in Clawed Midgets.";
        require(code != null && code.startsWith("CM1:") && code.length() <= 1444, hint);
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(code.substring(4)); }
        catch (IllegalArgumentException invalid) { throw new IllegalArgumentException(hint); }
        return fromFile(bytes);
    }

    static JsonObject fromFile(byte[] bytes) {
        require(bytes.length <= 16384, "Choose a widget file up to 16 KiB.");
        try {
            return parse(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString());
        } catch (CharacterCodingException invalid) {
            throw new IllegalArgumentException("Choose a UTF-8 widget file.");
        }
    }

    static JsonObject parse(String source) {
        require(source.getBytes(StandardCharsets.UTF_8).length <= 16384, "Keep the widget under 16 KiB.");
        try {
            JsonObject doc = JSON.fromJson(source, JsonObject.class);
            require(doc != null, "Paste a widget first.");
            if (doc.has("celebrate")) {
                keys(doc, "version","title","theme","blocks","celebrate");
                require(doc.getAsJsonPrimitive("celebrate").isBoolean(), "Celebrate must be true or false.");
            } else keys(doc, "version","title","theme","blocks");
            integer(doc.get("version"), 1, 1);
            string(doc, "title", 48);
            require(THEMES.contains(string(doc,"theme",8)), "Unknown theme.");
            JsonArray blocks = doc.getAsJsonArray("blocks");
            require(blocks.size() >= 1 && blocks.size() <= 8, "Use 1 to 8 blocks.");
            boolean feed = false;
            for (JsonElement el : blocks) {
                JsonObject b = el.getAsJsonObject();
                string(b,"label",64);
                switch (string(b,"type",16)) {
                    case "text" -> { keys(b,"type","label","text"); string(b,"text",240); }
                    case "counter" -> {
                        keys(b,"type","label","value","goal");
                        integer(b.get("value"),0,999999);
                        integer(b.get("goal"),1,999999);
                    }
                    case "check" -> {
                        keys(b,"type","label","checked");
                        require(b.getAsJsonPrimitive("checked").isBoolean(), "Checked must be true or false.");
                    }
                    case "countdown" -> {
                        keys(b,"type","label","date");
                        String date = string(b,"date",10);
                        require(date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") && LocalDate.parse(date).getYear()>0,
                                "Use YYYY-MM-DD for dates.");
                    }
                    case "chart" -> {
                        keys(b,"type","label","values");
                        JsonArray a = b.getAsJsonArray("values");
                        require(a.size() >= 2 && a.size() <= 24, "A chart needs 2 to 24 values.");
                        for (JsonElement n : a) integer(n,0,999999);
                    }
                    case "feed" -> { keys(b,"type","label"); require(!feed,"Only one feed is allowed."); feed = true; }
                    default -> throw new IllegalArgumentException("Unsupported block type.");
                }
            }
            require(doc.toString().getBytes(StandardCharsets.UTF_8).length <= 16384, "Widget too large to save.");
            return doc;
        } catch (JsonParseException | ClassCastException | IllegalStateException | NullPointerException | DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid widget. Check the JSON fields, types and dates.");
        }
    }

    private static void keys(JsonObject obj, String... fields) {
        require(obj.keySet().equals(Set.of(fields)), "Expected only " + String.join(", ", fields) + ".");
    }

    static String string(JsonObject obj,String field,int length) {
        JsonElement e = obj.get(field);
        require(e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString(), "Expected text in " + field + ".");
        String s = e.getAsString();
        require(s.codePoints().anyMatch(c -> !Character.isWhitespace(c) && !Character.isSpaceChar(c))
                && s.codePointCount(0,s.length()) <= length && StandardCharsets.UTF_8.newEncoder().canEncode(s),
                "Use 1 to " + length + " characters for " + field + ".");
        return s;
    }

    private static void integer(JsonElement el, int min, int max) {
        String message = "Expected a whole number from " + min + " to " + max + ".";
        require(el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber(), message);
        try {
            int n = el.getAsBigDecimal().intValueExact();
            require(n>=min && n<=max,message);
        } catch (ArithmeticException e) { throw new IllegalArgumentException(message); }
    }

    static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    static JsonObject block(JsonObject d,int i) { return d.getAsJsonArray("blocks").get(i).getAsJsonObject(); }

    static boolean hasFeed(JsonObject d) {
        for (JsonElement b : d.getAsJsonArray("blocks"))
            if (b.getAsJsonObject().get("type").getAsString().equals("feed")) return true;
        return false;
    }

    static String completion(JsonObject d) {
        if (d.has("celebrate") && !d.get("celebrate").getAsBoolean()) return "";
        boolean tasks = false, all = true, counter = false;
        for (JsonElement item : d.getAsJsonArray("blocks")) {
            JsonObject b = item.getAsJsonObject();
            if (b.has("value")) {
                counter = true;
                if (b.get("value").getAsInt() >= b.get("goal").getAsInt()) return "Goal reached";
            }
            if (b.has("checked")) {
                tasks = true;
                all &= b.get("checked").getAsBoolean();
            }
        }
        if (!tasks || !all) return "";
        return counter ? "List done" : "All done";
    }

    static void act(JsonObject d, int index, int direction) {
        JsonObject b = block(d,index);
        if (b.has("checked")) b.addProperty("checked",!b.get("checked").getAsBoolean());
        if (b.has("value")) b.addProperty("value", Math.max(0,Math.min(999999,b.get("value").getAsInt()+direction)));
    }

    static JsonObject starter(String name) {
        String blocks = switch(name) {
            case "Water" -> """
                {"type":"counter","label":"Glasses today","value":0,"goal":8}""";
            case "Scoreboard" -> """
                {"type":"counter","label":"Home","value":0,"goal":11},
                {"type":"counter","label":"Away","value":0,"goal":11}""";
            case "Checklist" -> """
                {"type":"check","label":"Pack lunch","checked":false},
                {"type":"check","label":"Grab keys","checked":false},
                {"type":"check","label":"Charge phone","checked":false}""";
            case "Countdown" -> "{\"type\":\"countdown\",\"label\":\"Trip\",\"date\":\"" + LocalDate.now().plusDays(21) + "\"}";
            case "Chart" -> """
                {"type":"chart","label":"Pages this week","values":[5,10,16,9,22,28,20]},
                {"type":"text","label":"Book club","text":"Next chapter on Friday"}""";
            case "Live feed" -> """
                {"type":"feed","label":"Latest update"}""";
            default -> throw new IllegalArgumentException("Unknown starter.");
        };
        String theme = List.of("mint","midnight","peach","lilac","paper","lilac").get(STARTERS.indexOf(name));
        return parse("{\"version\":1,\"title\":\"" + name + "\",\"theme\":\"" + theme + "\",\"blocks\":[" + blocks + "]}");
    }
}
