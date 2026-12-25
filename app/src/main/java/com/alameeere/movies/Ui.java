package com.alameeere.movies;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.widget.TextView;

/** ألوان وعناصر الواجهة (الداكن والذهبي) */
public final class Ui {
    private Ui(){}
    public static final int BG=Color.rgb(10,12,17), CARD=Color.rgb(20,24,33), CARD2=Color.rgb(27,32,44),
        STROKE=Color.rgb(40,46,60), GOLD=Color.rgb(232,184,74), TEXT=Color.WHITE, MUTED=Color.rgb(160,166,180), DARK=Color.rgb(25,20,8);

    public static int dp(Context c,float v){return (int)(v*c.getResources().getDisplayMetrics().density+.5f);}
    public static GradientDrawable round(Context c,int fill,int stroke,float radius){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(c,radius));
        if(stroke!=0)g.setStroke(dp(c,1.2f),stroke);return g;
    }
    /** خلفية تظهر إطارًا ذهبيًا عند التركيز بالريموت */
    public static Drawable focusable(Context c,int fill,int stroke,float radius){
        StateListDrawable s=new StateListDrawable();
        GradientDrawable f=round(c,fill,GOLD,radius);f.setStroke(dp(c,2.5f),GOLD);
        s.addState(new int[]{android.R.attr.state_focused},f);
        s.addState(new int[]{android.R.attr.state_pressed},round(c,CARD2,GOLD,radius));
        // الماوس: إطار ذهبي خفيف عند مرور المؤشر
        GradientDrawable hv=round(c,fill,GOLD,radius);hv.setStroke(dp(c,1.5f),Color.argb(170,232,184,74));
        s.addState(new int[]{android.R.attr.state_hovered},hv);
        s.addState(new int[]{},round(c,fill,stroke,radius));
        return s;
    }
    public static TextView text(Context c,String s,float size,int color,boolean bold){
        TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    public static TextView chip(Context c,String s,boolean selected){
        TextView t=text(c,s,15,TEXT,true);
        t.setGravity(Gravity.CENTER);t.setPadding(dp(c,18),dp(c,9),dp(c,18),dp(c,9));
        t.setFocusable(true);t.setClickable(true);setChip(t,selected);return t;
    }
    public static void setChip(TextView t,boolean selected){
        t.setTextColor(selected?DARK:TEXT);
        t.setBackground(focusable(t.getContext(),selected?GOLD:CARD,selected?GOLD:STROKE,22));
    }
    public static TextView button(Context c,String s){
        TextView t=text(c,s,15,TEXT,true);t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c,16),dp(c,10),dp(c,16),dp(c,10));t.setFocusable(true);t.setClickable(true);
        t.setBackground(focusable(c,Color.argb(140,20,24,33),Color.argb(120,255,255,255),14));return t;
    }
    public static TextView goldButton(Context c,String s){
        TextView t=button(c,s);t.setTextColor(DARK);t.setBackground(focusable(c,GOLD,GOLD,16));return t;
    }
}
