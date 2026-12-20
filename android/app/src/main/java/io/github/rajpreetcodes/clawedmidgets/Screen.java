package io.github.rajpreetcodes.clawedmidgets;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import static android.view.ViewGroup.LayoutParams.*;

abstract class Screen extends Activity {
    static final int INK=0xff321838, LILAC=0xffded3ff, YELLOW=0xffffde72, PAPER=0xfffff9ef,
            MINT=0xffa7ecd7, PEACH=0xffffd1b3;
    Store store;
    LinearLayout body;
    ScrollView scroll;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(PAPER);
        getWindow().setDecorFitsSystemWindows(false);
        scroll.setOnApplyWindowInsetsListener((v,insets) -> {
            Insets edge = insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(edge.left,edge.top,edge.right,edge.bottom);
            return insets;
        });
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20),dp(20),dp(20),dp(30));
        scroll.addView(body,new ScrollView.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
        setContentView(scroll);
    }

    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    GradientDrawable shape(int color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(2), INK);
        return bg;
    }

    <T extends View> T add(LinearLayout parent,T view,int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT);
        p.topMargin=dp(top);
        if (parent.getOrientation()==LinearLayout.HORIZONTAL) {
            // Weighted children are remeasured without their top margin on some launchers.
            p.topMargin=0;
            p.width=0;
            p.weight=1;
            if (parent.getChildCount()>0) p.setMarginStart(dp(8));
        }
        parent.addView(view,p);
        return view;
    }

    LinearLayout row(LinearLayout parent) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setBaselineAligned(false);
        return add(parent,line,10);
    }

    LinearLayout card(LinearLayout parent,int color) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(shape(color));
        panel.setPadding(dp(14),dp(9),dp(14),dp(15));
        return add(parent,panel,12);
    }

    TextView text(LinearLayout parent,String value,int size,boolean bold,int color,int top) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP,size);
        label.setTextColor(color);
        if (bold) label.setTypeface(Typeface.DEFAULT_BOLD);
        return add(parent,label,top);
    }

    TextView note(String value) { return text(body,value,15,false,INK,8); }
    void section(String value) { text(body,value,19,true,INK,22); }

    void page(String title) {
        body.removeAllViews();
        if (!(this instanceof MainActivity)) {
            Button back = button(body,"‹   Back",PAPER,v->finish());
            back.setBackground(null);
            back.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            back.setPadding(0,0,0,0);
        }
        text(body,title,31,true,INK,6);
    }

    Button button(LinearLayout parent,String title,int color,View.OnClickListener click) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(title);
        b.setBackground(shape(color));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(48));
        b.setPadding(dp(9),dp(9),dp(9),dp(9));
        b.setTextColor(color == 0xff301e40 || color == INK ? PAPER : INK);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(15);
        b.setOnClickListener(click);
        return add(parent,b,10);
    }

    Button action(String title,int color,View.OnClickListener click) {
        return button(body,title,color,click);
    }

    EditText input(String hint,String value,int max) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setBackground(shape(Color.WHITE));
        e.setTextColor(INK);
        e.setHintTextColor(0xff736476);
        e.setPadding(dp(12),dp(12),dp(12),dp(12));
        e.setMinHeight(dp(50));
        e.setTextSize(16);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        e.setText(value);
        return e;
    }

    String value(EditText field) { return field.getText().toString().trim(); }
    void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_LONG).show(); }

    void copy(String value) {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Clawed Midgets",value));
        toast("Copied to clipboard.");
    }

    void confirm(String title,String explanation,String yes,Runnable next) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(explanation).setNegativeButton("Cancel",null)
                .setPositiveButton(yes,(d,i)->next.run()).show();
    }

    void settings() { startActivity(new Intent(this,SettingsActivity.class)); }
}
