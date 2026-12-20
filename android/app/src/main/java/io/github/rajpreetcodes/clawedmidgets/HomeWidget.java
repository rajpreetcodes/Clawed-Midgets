package io.github.rajpreetcodes.clawedmidgets;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;
import com.google.gson.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

public class HomeWidget extends AppWidgetProvider {
    private static final String PIN = "clawed.PIN", TAP = "clawed.TAP";

    static ComponentName component(Context c) { return new ComponentName(c, HomeWidget.class); }

    static boolean owned(Context c, int instance) {
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(c).getAppWidgetInfo(instance);
        return info != null && component(c).equals(info.provider);
    }

    static boolean pin(Context c, String id) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        if (!manager.isRequestPinAppWidgetSupported()) return false;
        Intent intent = new Intent(c,HomeWidget.class).setAction(PIN)
                .setData(Uri.parse("clawed://pin/"+id+"/"+UUID.randomUUID()));
        // The launcher fills in the new instance ID. The recipient and design are fixed.
        PendingIntent callback = PendingIntent.getBroadcast(c,0,intent,
                PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_ONE_SHOT);
        return manager.requestPinAppWidget(component(c),null,callback);
    }

    @Override public void onReceive(Context c, Intent i) {
        if (PIN.equals(i.getAction()) || TAP.equals(i.getAction())) {
            int instance = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1);
            if (!owned(c,instance) || i.getData() == null) return;
            Store store = new Store(c);
            List<String> path = i.getData().getPathSegments();
            String id = path.get(0);
            JsonObject d = store.get(id);
            if (d == null) return;
            if (PIN.equals(i.getAction())) {
                store.pin(instance,id);
            } else {
                if (!id.equals(store.name(instance)) || !store.edition(id).equals(path.get(1))) return;
                int index = Integer.parseInt(path.get(2));
                Document.act(d,index,Integer.parseInt(path.get(3)));
                store.saveTap(id,d);
            }
            refresh(c);
            return;
        }
        super.onReceive(c,i);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) draw(c,id);
        FeedJob.schedule(c);
    }

    @Override public void onDeleted(Context c,int[] ids) {
        SharedPreferences.Editor edit = new Store(c).prefs.edit();
        for (int id : ids) edit.remove("pin."+id);
        edit.apply();
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m,int id,Bundle options) {
        draw(c,id);
    }

    static void refresh(Context c) {
        for (int id : AppWidgetManager.getInstance(c).getAppWidgetIds(component(c))) draw(c,id);
    }

    static void draw(Context c,int instance) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Store store = new Store(c);
        String id = store.name(instance);
        JsonObject d = store.get(id);
        RemoteViews out = new RemoteViews(c.getPackageName(),R.layout.widget);
        Intent open = new Intent(c,d == null ? PickerActivity.class : EditorActivity.class)
                .putExtra("id",id).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,instance);
        out.setOnClickPendingIntent(R.id.widget,PendingIntent.getActivity(c,instance,open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        out.removeAllViews(R.id.rows);
        String result = d == null ? "" : Document.completion(d);
        out.setViewVisibility(R.id.achievement,result.isEmpty() ? View.GONE : View.VISIBLE);
        if (d != null) {
            int bg = background(d);
            int ink = ink(d);
            out.setColorStateList(R.id.widget,"setBackgroundTintList",ColorStateList.valueOf(bg));
            out.setTextColor(R.id.title,ink);
            out.setTextColor(R.id.achievement,ink);
            out.setTextViewText(R.id.achievement,"★ " + result);
            int height = m.getAppWidgetOptions(instance).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,144);
            int count = Math.max(1,(height-48)/48);
            int size = d.getAsJsonArray("blocks").size();
            String title = d.get("title").getAsString() + (size>count ? "  ·  +" + (size-count) : "");
            out.setTextViewText(R.id.title,title);
            for (int n=0;n<Math.min(count,size);n++) {
                JsonObject b = Document.block(d,n);
                boolean countable = b.has("value"), check = b.has("checked");
                boolean large = countable && size == 1 && height >= 130;
                RemoteViews row = new RemoteViews(c.getPackageName(),large ? R.layout.single_counter : R.layout.row);
                if (large) {
                    int value = b.get("value").getAsInt(), goal = b.get("goal").getAsInt();
                    row.setTextViewText(R.id.counter_label,b.get("label").getAsString());
                    row.setTextColor(R.id.counter_label,ink);
                    row.setTextViewText(R.id.summary,value+" / "+goal);
                    row.setProgressBar(R.id.goal,goal,Math.min(value,goal),false);
                } else {
                    row.setTextViewText(R.id.summary,summary(b,snapshot(store,id)));
                }
                row.setTextColor(R.id.summary,ink);
                row.setViewVisibility(R.id.minus,countable ? View.VISIBLE : View.GONE);
                row.setViewVisibility(R.id.plus,countable || check ? View.VISIBLE : View.GONE);
                if (countable) action(c,row,store,id,instance,b,n,-1);
                if (countable || check) action(c,row,store,id,instance,b,n,1);
                out.addView(R.id.rows,row);
            }
        }
        m.updateAppWidget(instance,out);
    }

    private static void action(Context c,RemoteViews row,Store store,String id,int instance,JsonObject b,int n,int dir) {
        int target = dir == 1 ? R.id.plus : R.id.minus;
        boolean check = b.has("checked");
        if (check) row.setTextViewText(target,b.get("checked").getAsBoolean() ? "✓" : "○");
        row.setTextColor(target,0xff341938);
        row.setColorStateList(target,"setBackgroundTintList",ColorStateList.valueOf(0xffffde72));
        row.setContentDescription(target,(check ? "Toggle " : dir == 1 ? "Increase " : "Decrease ")
                + b.get("label").getAsString());
        Intent i = new Intent(c,HomeWidget.class).setAction(TAP)
                .setData(Uri.parse("clawed://tap/"+id+"/"+store.edition(id)+"/"+n+"/"+dir))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,instance);
        row.setOnClickPendingIntent(target,PendingIntent.getBroadcast(c,instance,i,PendingIntent.FLAG_IMMUTABLE));
    }

    static int background(JsonObject d) {
        return switch (d.get("theme").getAsString()) {
            case "midnight" -> 0xff301e40;
            case "peach" -> 0xffffcfac;
            case "mint" -> 0xff9be9d3;
            case "lilac" -> 0xffddd0ff;
            default -> 0xfffff9ef;
        };
    }

    static int ink(JsonObject d) {
        return "midnight".equals(d.get("theme").getAsString()) ? 0xfffff9ef : 0xff321838;
    }

    static String snapshot(Store store,String id) {
        if (store.read("url."+id).isEmpty()) return "Connect a feed";
        String value = store.read("snapshot."+id);
        if (!store.read("error."+id).isEmpty()) return value.isEmpty() ? "Update failed" : "Saved · "+value;
        return value.isEmpty() ? "Waiting for update" : value;
    }

    static String summary(JsonObject b,String snapshot) {
        String label = b.get("label").getAsString();
        String info = switch (b.get("type").getAsString()) {
            case "counter" -> b.get("value").getAsInt()+" / "+b.get("goal").getAsInt();
            case "countdown" -> {
                long days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(b.get("date").getAsString()));
                yield days == 0 ? "Today" : Math.abs(days)+(Math.abs(days)==1 ? " day" : " days")+(days<0 ? " ago" : " left");
            }
            case "chart" -> {
                JsonArray values = b.getAsJsonArray("values");
                int peak = 1;
                for (JsonElement value : values) peak = Math.max(peak,value.getAsInt());
                StringBuilder bars = new StringBuilder();
                for (JsonElement v : values) bars.append("▁▂▃▄▅▆▇█".charAt(Math.round(7f*v.getAsInt()/peak)));
                yield bars+"  "+values.get(values.size()-1).getAsInt();
            }
            case "text" -> b.get("text").getAsString();
            case "feed" -> snapshot;
            default -> "";
        };
        return info.isEmpty() ? label : label+"\n"+info;
    }
}
