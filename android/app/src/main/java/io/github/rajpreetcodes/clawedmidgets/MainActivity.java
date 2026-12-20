package io.github.rajpreetcodes.clawedmidgets;

import android.content.Intent;
import android.net.Uri;
import android.view.ViewGroup;
import android.widget.*;
import com.google.gson.JsonObject;
import com.google.zxing.client.android.Intents;
import com.journeyapps.barcodescanner.ScanOptions;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.CompletableFuture;

public class MainActivity extends Screen {
    private static final int SCAN = 40, FILE = 41;

    private void scan() {
        ScanOptions options = new ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("Scan the widget code from Send to phone on your computer")
                .setOrientationLocked(false).setBeepEnabled(false);
        startActivityForResult(options.createScanIntent(this),SCAN);
    }

    private void pickFile() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,
                        new String[]{"application/json","text/plain","application/octet-stream","text/json"});
        startActivityForResult(pick,FILE);
    }

    private void review(JsonObject doc) {
        if (!isDestroyed() && !isFinishing())
            startActivity(new Intent(this,EditorActivity.class).putExtra("import",doc.toString()));
    }

    private JsonObject readFile(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException();
            return Document.fromFile(Provider.readBytes(in,16384));
        } catch (IOException | SecurityException e) {
            throw new IllegalArgumentException("Choose a widget file up to 16 KiB. Try saving it to Downloads first.");
        }
    }

    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if (result != RESULT_OK || data == null) return;
        if (code == SCAN) {
            try { review(Document.fromQR(data.getStringExtra(Intents.Scan.RESULT))); }
            catch (IllegalArgumentException e) { toast(e.getMessage()); }
        } else if (code == FILE && data.getData() != null) {
            Uri uri = data.getData();
            if (!"content".equals(uri.getScheme())) { toast("Choose a file in the Files app."); return; }
            CompletableFuture.supplyAsync(()->readFile(uri)).whenCompleteAsync((doc,error)->{
                if (isDestroyed() || isFinishing()) return;
                if (error == null) review(doc);
                else toast(error.getCause() instanceof IllegalArgumentException ? error.getCause().getMessage() : "Choose a valid widget file.");
            },getMainExecutor());
        }
    }

    private void edit(String id,String starter) {
        startActivity(new Intent(this,EditorActivity.class).putExtra("id",id).putExtra("starter",starter));
    }

    @Override protected void onResume() {
        super.onResume();
        body.removeAllViews();
        LinearLayout top = row(body);
        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.mascot);
        top.addView(mascot,new LinearLayout.LayoutParams(dp(76),dp(76)));
        TextView title = text(top,"Clawed\nMidgets",28,true,INK,0);
        title.setPadding(dp(10),0,0,0);
        Button ai = button(top,"AI setup",LILAC,v->settings());
        ai.setLayoutParams(new LinearLayout.LayoutParams(dp(92),ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout hero = card(body,LILAC);
        text(hero,"Make it yours.",24,true,INK,4);
        text(hero,"Start here or scan a widget from your computer.",16,false,INK,6);
        button(hero,"＋   New widget",YELLOW,v->edit(null,null));
        LinearLayout transfer = row(hero);
        button(transfer,"Scan QR",MINT,v->scan());
        button(transfer,"Import file",PAPER,v->pickFile());

        section("Your widgets");
        if (store.ids().isEmpty()) note("Start with a preset below. No account or API key needed.");
        for (String id : store.ids()) {
            JsonObject d = store.get(id);
            if (d == null) continue;
            LinearLayout card = card(body,HomeWidget.background(d));
            int ink = HomeWidget.ink(d);
            text(card,d.get("title").getAsString(),21,true,ink,4);
            text(card,HomeWidget.summary(Document.block(d,0),HomeWidget.snapshot(store,id)),15,false,ink,6);
            LinearLayout actions = row(card);
            button(actions,"Open",PAPER,v->edit(id,null));
            button(actions,"Pin",YELLOW,v->pin(id));
        }

        section("Offline starters");
        LinearLayout line=body;
        int i=0;
        for (String name : Document.STARTERS) {
            if (i%2==0) line=row(body);
            button(line,name,HomeWidget.background(Document.starter(name)),v->edit(null,name));
            i++;
        }
        note("Tap a pinned title to edit. Resize on the Home Screen to reveal more rows.");
    }

    void pin(String id) {
        if (!HomeWidget.pin(this,id)) toast("Hold the Home Screen, select Widgets, add Clawed Midgets and tap the widget to choose.");
    }
}
