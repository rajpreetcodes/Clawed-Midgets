package io.github.rajpreetcodes.clawedmidgets;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.InputStream;
import java.io.IOException;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProviderTest {
    @Test public void examplesSurviveChatCompletions() throws IOException {
        for (String file : new String[]{"water", "scoreboard", "checklist", "countdown", "overview"}) {
            try (InputStream in = getClass().getResourceAsStream("/examples/"+file+".json")) {
                assertNotNull(in);
                String doc = Provider.read(in,16384);
                JsonObject message = new JsonObject(), choice = new JsonObject(), reply = new JsonObject();
                message.addProperty("content","```json\n"+doc+"\n```");
                choice.add("message",message);
                JsonArray choices = new JsonArray();
                choices.add(choice);
                reply.add("choices",choices);
                assertEquals(Document.parse(doc), Provider.decode(reply));
                message.addProperty("content","No document supplied.");
                assertThrows(IllegalArgumentException.class, () -> Provider.decode(reply));
            }
        }
    }

    @Test public void validatesProviders() {
        for (String[] option : Provider.SERVICES)
            assertEquals("https",Provider.endpoint(option[1]).getProtocol());
        for (String bad : new String[]{"http://example.com","https://user:pass@example.com",
                "https://example.com?key=x","file:///tmp","https://example.com#fragment"})
            assertThrows(IllegalArgumentException.class,()->Provider.endpoint(bad));
    }
}
