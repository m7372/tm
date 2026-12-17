package com.alameeere.movies;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** بطاقة الملصق: الصورة + الشارة + نجمة المفضلة + العنوان */
public class PosterCard extends LinearLayout {
    public final ImageView image;public final TextView badge,star,title;

    public PosterCard(Context c){
        super(c);setOrientation(VERTICAL);
        setFocusable(true);setClickable(true);
        setBackground(Ui.focusable(c,Ui.CARD,Ui.STROKE,16));
        int p=Ui.dp(c,2);setPadding(p,p,p,p);
        FrameLayout frame=new FrameLayout(c){
            @Override protected void onMeasure(int w,int h){int width=MeasureSpec.getSize(w);super.onMeasure(w,MeasureSpec.makeMeasureSpec(width*3/2,MeasureSpec.EXACTLY));}
        };
        frame.setClipToOutline(true);frame.setBackground(Ui.round(c,Ui.CARD2,0,14));
        image=new ImageView(c);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(image,new FrameLayout.LayoutParams(-1,-1));
        badge=Ui.text(c,"",12,Color.WHITE,true);badge.setPadding(Ui.dp(c,8),Ui.dp(c,3),Ui.dp(c,8),Ui.dp(c,3));
        badge.setBackground(Ui.round(c,Color.argb(190,0,0,0),0,8));badge.setSingleLine(true);
        FrameLayout.LayoutParams bl=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);bl.setMargins(Ui.dp(c,8),Ui.dp(c,8),Ui.dp(c,8),0);
        frame.addView(badge,bl);
        star=Ui.text(c,"★",18,Color.rgb(190,190,200),true);star.setGravity(Gravity.CENTER);
        star.setBackground(Ui.round(c,Color.argb(170,30,30,30),0,20));
        FrameLayout.LayoutParams sl=new FrameLayout.LayoutParams(Ui.dp(c,38),Ui.dp(c,38),Gravity.BOTTOM|Gravity.LEFT);sl.setMargins(Ui.dp(c,8),0,0,Ui.dp(c,8));
        frame.addView(star,sl);
        addView(frame,new LayoutParams(-1,-2));
        title=Ui.text(c,"",14,Color.WHITE,true);title.setMaxLines(2);title.setMinLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(Ui.dp(c,10),Ui.dp(c,8),Ui.dp(c,10),Ui.dp(c,10));title.setTextDirection(View.TEXT_DIRECTION_RTL);
        addView(title,new LayoutParams(-1,-2));
    }
    public void setFav(boolean f){star.setTextColor(f?Ui.GOLD:Color.rgb(190,190,200));}
}
