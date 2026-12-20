package io.github.rajpreetcodes.clawedmidgets;

import static org.junit.Assert.*;
import org.junit.Test;
import com.google.gson.JsonObject;

public class DocumentTest {
    @Test public void transferAcceptsOnlyWidgetData() {
        JsonObject water = Document.starter("Water");
        water.addProperty("title","Water 💧 पानी");
        water.addProperty("celebrate",false);
        Document.act(water,0,1);
        byte[] bytes = water.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String code = "CM1:" + java.util.Base64.getEncoder().encodeToString(bytes);
        assertEquals(water,Document.fromQR(code));
        assertEquals(water,Document.fromFile(bytes));
        for (String bad : new String[]{null,"https://example.org","CM2:"+code,"CM1:@","CM1:e30=",
                "CM1:/w==","CM1:"+"a".repeat(1444)}) {
            assertThrows(IllegalArgumentException.class,()->Document.fromQR(bad));
        }
        assertThrows(IllegalArgumentException.class,()->Document.fromFile(new byte[16385]));
    }

    @Test public void completionTracksProgressAndQuietMode() {
        JsonObject water = Document.starter("Water");
        for (int i=0; i<7; i++) Document.act(water,0,1);
        assertEquals("",Document.completion(water));
        Document.act(water,0,1);
        assertEquals("Goal reached",Document.completion(water));
        Document.act(water,0,1);
        assertEquals("Goal reached",Document.completion(water));
        water.addProperty("celebrate",false);
        assertEquals("",Document.completion(Document.parse(water.toString())));
        water.addProperty("celebrate","false");
        assertThrows(IllegalArgumentException.class, () -> Document.parse(water.toString()));
        JsonObject tasks = Document.starter("Checklist");
        for (int i=0; i<3; i++) Document.act(tasks,i,1);
        assertEquals("All done",Document.completion(tasks));
        Document.act(tasks,1,1);
        assertEquals("",Document.completion(tasks));
    }

    @Test public void startersAndActions() {
        for (String name : Document.STARTERS) {
            JsonObject d = Document.starter(name);
            assertEquals(d, Document.parse(d.toString()));
        }
        JsonObject water = Document.starter("Water");
        Document.act(water, 0, -1);
        assertEquals(0, Document.block(water, 0).get("value").getAsInt());
        Document.act(water, 0, 1);
        assertEquals(1, Document.block(water, 0).get("value").getAsInt());
        JsonObject tasks = Document.starter("Checklist");
        Document.act(tasks, 1, 1);
        assertTrue(Document.block(tasks, 1).get("checked").getAsBoolean());
        Document.act(tasks, 1, 1);
        assertFalse(Document.block(tasks, 1).get("checked").getAsBoolean());
    }

    @Test public void validatesEachBoundary() {
        String base = Document.starter("Water").toString();
        for (String bad : new String[]{base + "{}", "{broken}", base.replace("counter", "script"),
                base.replace("\"value\":0", "\"value\":false"),base.replace("\"value\":0", "\"value\":-1"),
                base.replace("\"value\":0", "\"value\":1.5"),base.replace("\"goal\":8", "\"goal\":0"),
                base.replace("\"version\":1", "\"version\":2"),base.replace("\"version\":1", "\"version\":1,\"url\":\"x\""),
                base.replace("paper", "ultraviolet").replace("mint","ultraviolet"),
                " ".repeat(16384)+base}) {
            assertThrows(bad, IllegalArgumentException.class, () -> Document.parse(bad));
        }
        JsonObject date = Document.starter("Countdown");
        Document.block(date, 0).addProperty("date","2027-02-29");
        assertThrows(IllegalArgumentException.class, () -> Document.parse(date.toString()));
        JsonObject feed = Document.starter("Live feed");
        feed.getAsJsonArray("blocks").add(Document.block(feed, 0).deepCopy());
        assertThrows(IllegalArgumentException.class, () -> Document.parse(feed.toString()));
    }

    @Test public void countsCodePoints() {
        JsonObject d = Document.starter("Water");
        d.addProperty("title", "🌷".repeat(48));
        assertEquals(d, Document.parse(d.toString()));
        d.addProperty("title", "🌷".repeat(49));
        assertThrows(IllegalArgumentException.class, () -> Document.parse(d.toString()));
    }
}
