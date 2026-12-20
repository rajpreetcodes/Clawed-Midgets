package io.github.rajpreetcodes.clawedmidgets;

import android.content.Intent;
import android.view.ViewGroup;
import android.widget.*;
import com.google.gson.JsonObject;

public class MainActivity extends Screen {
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
        text(hero,"Describe a Home Screen widget or paste one from your AI assistant.",16,false,INK,6);
        button(hero,"＋   New widget",YELLOW,v->edit(null,null));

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
