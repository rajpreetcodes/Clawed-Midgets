package io.github.rajpreetcodes.clawedmidgets;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.util.Arrays;

public class SettingsActivity extends Screen {
    private EditText url,model,token;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page("AI setup");
        note("Use any HTTPS endpoint that accepts OpenAI Chat Completions. API billing is separate from chat subscriptions.");
        action("Choose a provider preset",LILAC,v->presets());
        section("Full chat completions URL");
        url = add(body,input("https://…/v1/chat/completions",store.read("endpoint"),2048),8);
        url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        section("Model ID");
        model = add(body,input("Model name",store.read("model"),200),8);
        model.setSingleLine();
        section("API key");
        token = add(body,input(store.read("key").isEmpty() ? "Optional for keyless endpoints" : "Blank keeps key for this URL","",4096),8);
        token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setSaveEnabled(false);
        token.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        note("Changing the URL clears the saved key. Generate sends your request and the current widget to this endpoint. Feed access is separate.");
        action("Save provider",YELLOW,v->save());
        action("Disconnect and clear key",PAPER,v->{
            store.prefs.edit().remove("endpoint").remove("key").remove("model").apply();
            finish();
        });
        section("Using a chat app?");
        note("No connection needed. In a new widget, describe your idea, copy the prompt into ChatGPT, OpenCode or another assistant, then paste its JSON here in the editor.");
    }

    void presets() {
        String[] names = Arrays.stream(Provider.SERVICES).map(s->s[0]).toArray(String[]::new);
        new android.app.AlertDialog.Builder(this).setTitle("Choose preset").setItems(names,(dialog,i)->{
            url.setText(Provider.SERVICES[i][1]);
            model.setText(Provider.SERVICES[i][2]);
            token.setText("");
        }).show();
    }

    private void save() {
        String endpoint = value(url);
        try { Provider.endpoint(endpoint); }
        catch (IllegalArgumentException e) { url.setError(e.getMessage()); return; }
        if (value(model).isEmpty()) { model.setError("Enter a model ID."); return; }
        try {
            String key = value(token).isEmpty() && endpoint.equals(store.read("endpoint"))
                    ? store.read("key") : Provider.seal(endpoint,value(token));
            store.prefs.edit().putString("endpoint",endpoint).putString("model",value(model)).putString("key",key).apply();
            finish();
        } catch (Exception e) { toast("Couldn't secure the key on this device. Settings unchanged."); }
    }
}
