package io.github.rajpreetcodes.clawedmidgets;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;
import com.google.gson.JsonObject;

public class PickerActivity extends Screen {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setResult(RESULT_CANCELED);
    }

    @Override protected void onResume() {
        super.onResume();
        int instance = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1);
        if (!HomeWidget.owned(this,instance)) { finish(); return; }
        page("Choose a widget");
        for (String id : store.ids()) {
            JsonObject d = store.get(id);
            if (d == null) continue;
            action(d.get("title").getAsString(),HomeWidget.background(d),v -> {
                if (!HomeWidget.owned(this,instance)) { finish(); return; }
                store.pin(instance,id);
                HomeWidget.draw(this,instance);
                setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,instance));
                finish();
            });
        }
        action("Create a widget",YELLOW,v -> startActivity(new Intent(this,MainActivity.class)));
    }
}
