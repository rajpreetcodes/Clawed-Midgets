package io.github.rajpreetcodes.clawedmidgets;

import android.app.AlertDialog;
import android.content.*;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import com.google.gson.*;
import java.io.IOException;
import java.net.URL;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

public class EditorActivity extends Screen {
    private String id, version, baseline;
    private JsonObject draft;
    private EditText prompt;
    private TextView status;
    private Button generate;
    private LinearLayout preview;
    private int revision;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Future<?> pending;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        id = getIntent().getStringExtra("id");
        String starter = getIntent().getStringExtra("starter");
        if (state != null) {
            id = state.getString("id");
            version = state.getString("version");
            baseline = state.getString("baseline");
            if (state.containsKey("draft")) draft = Document.parse(state.getString("draft"));
        } else if (id!=null) {
            if (!load()) return;
        } else if (getIntent().hasExtra("import")) {
            draft = Document.parse(getIntent().getStringExtra("import"));
        } else if (starter!=null) draft = Document.starter(starter);

        page(id == null ? (getIntent().hasExtra("import") ? "Import widget" : "New widget") : "Edit widget");
        preview = add(body,new LinearLayout(this),0);
        preview.setOrientation(LinearLayout.VERTICAL);
        section("Describe a change or idea");
        prompt = add(body,input("A lilac study tracker with a goal of 6 sessions",state == null ? "" : state.getString("prompt"),4000),10);
        prompt.setMinLines(2);
        LinearLayout bar = row(body);
        generate = button(bar,"Generate",YELLOW,v->request(false));
        button(bar,"AI setup",PAPER,v->settings());
        status = note("");
        section("Use another assistant");
        note("Copy the prompt to your chat, then paste the reply. Review the preview before saving.");
        LinearLayout manual = row(body);
        button(manual,"Copy prompt",LILAC,v->request(true));
        button(manual,"Paste JSON",LILAC,v->json());
        if (id==null) action("Start offline",PAPER,v->selectStarter());
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        if (status == null) return;
        if (pending==null) providerNote();
        if (id!=null && !store.epoch(id).equals(version)) {
            if (draft!=null && draft.toString().equals(baseline) && pending==null) {
                if (load()) render();
            } else status.setText(R.string.stale);
        }
    }

    private boolean load() {
        JsonObject latest = store.get(id);
        if (latest == null) {
            toast("Widget removed. Choose another one.");
            finish();
            return false;
        }
        version=store.epoch(id);
        draft=latest;
        baseline=draft.toString();
        revision++;
        return true;
    }

    private void providerNote() {
        String url = store.read("endpoint");
        status.setText(url.isEmpty() ? "Set up a provider or use Copy prompt below."
                : "Generate sends your request and draft to " + Provider.endpoint(url).getHost() + " · " + store.read("model"));
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("id",id);
        state.putString("version",version);
        state.putString("baseline",baseline);
        if (prompt!=null) state.putString("prompt",value(prompt));
        if (draft!=null) state.putString("draft",draft.toString());
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private void render() {
        preview.removeAllViews();
        if (draft==null) return;
        int ink = HomeWidget.ink(draft);
        LinearLayout panel = card(preview,HomeWidget.background(draft));
        text(panel,draft.get("title").getAsString(),24,true,ink,4);
        String result = Document.completion(draft);
        if (!result.isEmpty()) text(panel,"★ " + result,15,true,ink,4);
        for (int i=0;i<draft.getAsJsonArray("blocks").size();i++) {
            final int index=i;
            JsonObject b = Document.block(draft,index);
            String data = id==null ? "Connect after saving" : HomeWidget.snapshot(store,id);
            LinearLayout line = row(panel);
            TextView label = text(line,HomeWidget.summary(b,data),16,false,ink,14);
            label.setOnClickListener(v->editBlock(index));
            if (b.has("value")) {
                control(line,"−","Decrease ",b,index,-1);
                control(line,"+","Increase ",b,index,1);
            } else if (b.has("checked")) {
                control(line,b.get("checked").getAsBoolean()?"✓":"○","Toggle ",b,index,1);
            }
        }
        text(preview,"Preview  ·  Tap a label to edit its block.",14,false,INK,8);
        boolean incoming = getIntent().hasExtra("import") && id==null;
        if (incoming) {
            button(preview,"Save & pin",YELLOW,v->{
                save();
                if (id!=null && !HomeWidget.pin(this,id))
                    new AlertDialog.Builder(this).setTitle("Widget saved")
                        .setMessage("Hold an empty spot on your Home Screen, choose Widgets, then Clawed Midgets. Select your saved design.")
                        .setPositiveButton("Got it",null).show();
            });
        }
        LinearLayout tools = row(preview);
        button(tools,"Title",PAPER,v->rename());
        button(tools,"Theme",PAPER,v->theme());
        button(tools,"＋ Block",PAPER,v->addBlock());
        button(preview,incoming ? "Save without pinning" : (id==null ? "Save widget" : "Save changes"),incoming ? PAPER : YELLOW,v->save());
        LinearLayout actions = row(preview);
        button(actions,"Copy JSON",PAPER,v->copy(draft.toString()));
        if (draft.getAsJsonArray("blocks").asList().stream().anyMatch(item ->
                item.getAsJsonObject().has("value") || item.getAsJsonObject().has("checked"))) {
            CheckBox celebrations = new CheckBox(this);
            celebrations.setText(R.string.celebrations);
            celebrations.setTextColor(INK);
            celebrations.setChecked(!draft.has("celebrate") || draft.get("celebrate").getAsBoolean());
            celebrations.setOnCheckedChangeListener((button,enabled)->{
                JsonObject next = draft.deepCopy();
                if (enabled) next.remove("celebrate"); else next.addProperty("celebrate",false);
                apply(next);
            });
            add(preview,celebrations,8);
        }
        if (id!=null) {
            button(actions,"Pin saved",MINT,v->{
                if (changed()) { toast("Save your changes before pinning."); return; }
                if (!HomeWidget.pin(this,id)) toast("Use the Home Screen widget picker to add Clawed Midgets.");
            });
            if (Document.hasFeed(draft)) button(preview,"Feed settings",LILAC,v->feed());
            LinearLayout manage = row(preview);
            button(manage,"Reload saved",PAPER,v->confirm("Reload widget?","Discard this draft and load the latest saved data.","Reload",()->{
                if (load()) render();
            }));
            button(manage,"Delete",PEACH,v->confirm("Delete widget?","All pinned copies will stop showing its content. This cannot be undone.","Delete",()->{
                if (!store.epoch(id).equals(version)) { status.setText(R.string.stale); return; }
                store.delete(id);
                HomeWidget.refresh(this);
                finish();
            }));
        }
    }

    private boolean changed() { return !store.epoch(id).equals(version) || !draft.toString().equals(baseline); }

    private void control(LinearLayout line,String symbol,String operation,JsonObject b,int index,int direction) {
        Button control = button(line,symbol,YELLOW,v->{
            boolean wasIncomplete = Document.completion(draft).isEmpty();
            Document.act(draft,index,direction);
            revision++;
            render();
            if (wasIncomplete && !Document.completion(draft).isEmpty() && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                View panel = preview.getChildAt(0);
                panel.setScaleX(.94f);
                panel.setScaleY(.94f);
                panel.animate().scaleX(1).scaleY(1).setDuration(400)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(2)).start();
            }
        });
        control.setContentDescription(operation+b.get("label").getAsString());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(48),dp(48));
        p.setMargins(dp(6),0,0,0);
        control.setLayoutParams(p);
    }

    private void save() {
        if (id!=null && !store.epoch(id).equals(version)) {
            confirm("Widget changed elsewhere","To preserve more recent taps, reload the saved widget and apply your changes again.","Reload",()->{
                if (load()) render();
            });
            return;
        }
        try { draft = Document.parse(draft.toString()); }
        catch (IllegalArgumentException e) { toast(e.getMessage()); return; }
        if (id==null) id=UUID.randomUUID().toString();
        store.save(id,draft);
        version=store.epoch(id);
        baseline=draft.toString();
        HomeWidget.refresh(this);
        render();
        toast("Saved. Pin it here or from Your widgets.");
    }

    private void apply(JsonObject candidate) {
        draft=Document.parse(candidate.toString());
        revision++;
        render();
    }

    private void selectStarter() {
        new AlertDialog.Builder(this).setTitle("Start from a preset")
                .setItems(Document.STARTERS.toArray(new String[0]),(d,i)->{
                    apply(Document.starter(Document.STARTERS.get(i)));
                    scroll.smoothScrollTo(0,0);
                }).show();
    }

    private void theme() {
        new AlertDialog.Builder(this).setTitle("Choose a color")
                .setItems(Document.THEMES.toArray(new String[0]),(d,i)->{
                    draft.addProperty("theme",Document.THEMES.get(i));
                    revision++;
                    render();
                }).show();
    }

    private LinearLayout fields() {
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(dp(20),dp(4),dp(20),dp(8));
        return fields;
    }

    private EditText field(LinearLayout fields,String label,String initial,int max) {
        text(fields,label,14,true,INK,10);
        return add(fields,input(label,initial,max),4);
    }

    private void form(LinearLayout fields,String title,String ok,Runnable submit,String extra,Runnable alternative) {
        ScrollView scroller = new ScrollView(this);
        scroller.addView(fields);
        AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(title).setView(scroller)
                .setNegativeButton("Cancel",null).setPositiveButton(ok,null);
        if (alternative!=null) builder.setNeutralButton(extra,(d,i)->alternative.run());
        AlertDialog dialog=builder.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                submit.run();
                dialog.dismiss();
            } catch (NumberFormatException e) { toast("Enter whole numbers only."); }
            catch (IllegalArgumentException e) { toast(e.getMessage()); }
        });
    }

    private void rename() {
        LinearLayout f=fields();
        EditText title=field(f,"Widget title",draft.get("title").getAsString(),96);
        form(f,"Rename","Preview",()->{
            JsonObject next=draft.deepCopy();
            next.addProperty("title",value(title));
            apply(next);
        },null,null);
    }

    private void json() {
        LinearLayout fields=fields();
        EditText input=field(fields,"Widget JSON","",32768);
        input.setMinLines(4);
        input.setMaxLines(10);
        ClipboardManager clip=getSystemService(ClipboardManager.class);
        ClipData data=clip.getPrimaryClip();
        if (data!=null && data.getItemCount()>0 && data.getItemAt(0).getText()!=null) {
            CharSequence text=data.getItemAt(0).getText();
            if (text.length()<=32768 && (text.toString().trim().startsWith("{")||text.toString().trim().startsWith("```")))
                input.setText(text);
        }
        form(fields,"Import JSON","Preview",()->{
            apply(Provider.imported(value(input)));
            scroll.smoothScrollTo(0,0);
        },null,null);
    }

    private void addBlock() {
        if (draft.getAsJsonArray("blocks").size()>=8) { toast("Maximum 8 blocks."); return; }
        String[] types={"Text","Counter","Check","Countdown","Chart","Feed"};
        new AlertDialog.Builder(this).setTitle("Add a block").setItems(types,(dialog,i)->{
            if (i==5 && Document.hasFeed(draft)) { toast("Only one feed is allowed."); return; }
            String[] sample={"Chart","Water","Checklist","Countdown","Chart","Live feed"};
            JsonObject next=draft.deepCopy();
            next.getAsJsonArray("blocks").add(Document.block(Document.starter(sample[i]),i==0 ? 1 : 0));
            apply(next);
            editBlock(next.getAsJsonArray("blocks").size()-1);
        }).show();
    }

    private void editBlock(int index) {
        JsonObject next = draft.deepCopy();
        JsonObject b = Document.block(next,index);
        LinearLayout f=fields();
        Map<String,EditText> entries = new LinkedHashMap<>();
        for (String key : b.keySet()) {
            if (key.equals("type") || key.equals("checked")) continue;
            String hint = switch (key) {
                case "date" -> "Date (YYYY-MM-DD)";
                case "values" -> "Values separated by commas";
                default -> key.substring(0,1).toUpperCase(Locale.ROOT)+key.substring(1);
            };
            String str = key.equals("values") ? b.get(key).toString().replace("[","").replace("]","") : b.get(key).getAsString();
            EditText e = field(f,hint,str,1024);
            if (key.equals("value") || key.equals("goal")) e.setInputType(InputType.TYPE_CLASS_NUMBER);
            entries.put(key,e);
        }
        JsonArray blocks = next.getAsJsonArray("blocks");
        form(f,"Edit "+b.get("type").getAsString(),"Preview",()->{
            for (Map.Entry<String,EditText> entry : entries.entrySet()) {
                String s=value(entry.getValue());
                switch (entry.getKey()) {
                    case "value","goal" -> b.addProperty(entry.getKey(),Integer.parseInt(s));
                    case "values" -> {
                        JsonArray nums = new JsonArray();
                        for (String n:s.split(",",-1)) nums.add(Integer.parseInt(n.trim()));
                        b.add("values",nums);
                    }
                    default -> b.addProperty(entry.getKey(),s);
                }
            }
            apply(next);
        },"Remove",blocks.size() == 1 ? null : ()->{
            JsonObject clean=draft.deepCopy();
            clean.getAsJsonArray("blocks").remove(index);
            apply(clean);
        });
    }

    private void feed() {
        if (changed()) { toast("Save before changing feed access."); return; }
        LinearLayout fields=fields();
        EditText url=field(fields,"HTTPS feed URL",store.read("url."+id),2048);
        text(fields,"Allow background GET requests to this address. It should return a JSON object with a text field. No API key is sent.",15,false,INK,8);
        form(fields,"Feed access","Allow",()->{
            String address=value(url);
            Provider.endpoint(address);
            if (changed()) throw new IllegalArgumentException("Reload before connecting.");
            if (!address.equals(store.read("url."+id))) store.grant(id,address);
            FeedJob.schedule(this);
            HomeWidget.refresh(this);
            render();
            toast("Refresh requested. Reopen the widget to see the latest value.");
        },"Revoke",()->{
            store.grant(id,"");
            HomeWidget.refresh(this);
            render();
        });
    }

    private void request(boolean clipboard) {
        if (pending!=null && !clipboard) {
            pending.cancel(true);
            pending=null;
            revision++;
            generate.setText(R.string.generate);
            providerNote();
            return;
        }
        if (value(prompt).isEmpty()) { prompt.setError("Describe what you want to make or change."); return; }
        String instructions;
        try { instructions=Provider.instructions(this); }
        catch (IOException e) { toast("Couldn't read the widget format."); return; }
        String content=Provider.request(value(prompt),draft);
        if (clipboard) { copy(instructions+"\n"+content); return; }
        String endpoint=store.read("endpoint"), model=store.read("model"), sealed=store.read("key");
        if (endpoint.isEmpty()) { settings(); return; }
        int start=revision;
        int seq=++sequence;
        generate.setText(R.string.cancel);
        status.setText(R.string.creating);
        pending=worker.submit(()->{
            try {
                JsonObject doc=Provider.generate(endpoint,model,sealed,instructions,content);
                runOnUiThread(()->complete(seq,start,doc,null));
            } catch (Exception e) {
                String msg=e instanceof IOException && e.getMessage()!=null && e.getMessage().matches("HTTP [0-9]{3}")
                        ? e.getMessage()+". Check the endpoint, key, model and quota."
                        : "No valid response. Check your connection and AI setup, then retry.";
                runOnUiThread(()->complete(seq,start,null,msg));
            }
        });
    }

    private int sequence;

    private void complete(int seq,int start,JsonObject doc,String error) {
        if (isDestroyed() || isFinishing() || seq!=sequence || pending==null) return;
        pending=null;
        generate.setText(R.string.generate);
        if (start!=revision) { status.setText(R.string.retry); return; }
        if (error!=null) { status.setText(error); return; }
        if (draft!=null && draft.has("celebrate") && !doc.has("celebrate") && !draft.get("celebrate").getAsBoolean())
            doc.addProperty("celebrate",false);
        apply(doc);
        prompt.setText("");
        providerNote();
        scroll.smoothScrollTo(0,0);
    }
}
