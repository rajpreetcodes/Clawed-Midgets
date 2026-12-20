package io.github.rajpreetcodes.clawedmidgets;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.gson.JsonObject;
import java.util.*;

final class Store {
    final SharedPreferences prefs;

    Store(Context context) { prefs = context.getSharedPreferences("widgets", Context.MODE_PRIVATE); }
    String read(String key) { return prefs.getString(key, ""); }
    String name(int widget) { return read("pin."+widget); }
    String raw(String id) { return read("doc."+id); }
    String epoch(String id) { return read("version."+id); }
    String edition(String id) { return read("edition."+id); }

    JsonObject get(String id) {
        String source = raw(id);
        if (source.isEmpty()) return null;
        try { return Document.parse(source); }
        catch (IllegalArgumentException e) { return null; }
    }

    List<String> ids() {
        ArrayList<String> ids = new ArrayList<>();
        for (String key : prefs.getAll().keySet()) if (key.startsWith("doc.")) ids.add(key.substring(4));
        ids.sort((a,b)->Long.compare(prefs.getLong("at."+b,0),prefs.getLong("at."+a,0)));
        return ids;
    }

    void pin(int widget, String id) { prefs.edit().putString("pin."+widget,id).apply(); }

    // All writes run on the main thread, including feed completion and launcher taps.
    void save(String id, JsonObject d) {
        write(id, d, UUID.randomUUID().toString());
    }

    // Repeated taps may arrive before the launcher has drawn the preceding update.
    void saveTap(String id, JsonObject d) {
        write(id, d, edition(id));
    }

    private void write(String id, JsonObject d, String edition) {
        SharedPreferences.Editor edit = prefs.edit().putString("doc."+id,d.toString())
                .putString("edition."+id,edition)
                .putString("version."+id, UUID.randomUUID().toString())
                .putLong("at."+id,System.currentTimeMillis());
        if (!Document.hasFeed(d)) revoke(edit,id);
        edit.apply();
    }

    void delete(String id) {
        SharedPreferences.Editor edit = prefs.edit().remove("doc."+id).remove("version."+id)
                .remove("edition."+id).remove("at."+id);
        revoke(edit,id);
        edit.apply();
    }

    private void revoke(SharedPreferences.Editor edit, String id) {
        edit.remove("url."+id).remove("snapshot."+id).remove("grant."+id).remove("error."+id);
    }

    void grant(String id, String url) {
        SharedPreferences.Editor edit = prefs.edit();
        revoke(edit,id);
        if (!url.isEmpty()) edit.putString("url."+id,url).putString("grant."+id,UUID.randomUUID().toString());
        edit.apply();
    }
}
