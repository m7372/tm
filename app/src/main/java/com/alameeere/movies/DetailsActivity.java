package com.alameeere.movies;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONObject;

/** صفحة العمل: الوصف، زر المشاهدة، المواسم والحلقات */
public class DetailsActivity extends Activity {
    private Models.Item item;private Source source;private Models.Details details;
    private TextView title,story,favBtn,epsHeader,play,backBtn;private ImageView poster;
    private LinearLayout seasonsRow,epsBox;private HorizontalScrollView seasonsScroll;private ProgressBar spinner;
    private List<Models.Episode> episodes=new ArrayList<>();private int gen=0;

    private int dp(float v){return Ui.dp(this,v);}

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(Ui.BG);getWindow().setNavigationBarColor(Ui.BG);
        try{item=Store.item(new JSONObject(getIntent().getStringExtra("item")));}catch(Exception e){finish();return;}
        source=Repo.byId(item.source);
        build();load();
    }

    private void build(){
        ScrollView sv=new ScrollView(this);sv.setBackgroundColor(Ui.BG);sv.setFillViewport(true);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(16),dp(12),dp(16),dp(30));sv.addView(root);

        TextView back=Ui.button(this,"→ رجوع");back.setOnClickListener(v->finish());backBtn=back;
        LinearLayout top=new LinearLayout(this);top.addView(back);root.addView(top);

        LinearLayout row=new LinearLayout(this);row.setPadding(0,dp(14),0,dp(10));
        poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.CENTER_CROP);poster.setClipToOutline(true);poster.setBackground(Ui.round(this,Ui.CARD2,0,14));
        row.addView(poster,new LinearLayout.LayoutParams(dp(130),dp(195)));
        LinearLayout info=new LinearLayout(this);info.setOrientation(LinearLayout.VERTICAL);info.setPadding(dp(14),0,0,0);
        title=Ui.text(this,item.title,19,Color.WHITE,true);title.setTextDirection(View.TEXT_DIRECTION_RTL);info.addView(title);
        TextView meta=Ui.text(this,(item.badge+"  "+item.meta).trim(),13,Ui.GOLD,true);meta.setPadding(0,dp(6),0,dp(6));info.addView(meta);
        story=Ui.text(this,"",14,Ui.MUTED,false);story.setMaxLines(7);story.setEllipsize(TextUtils.TruncateAt.END);story.setTextDirection(View.TEXT_DIRECTION_RTL);
        story.setLineSpacing(0,1.2f);info.addView(story);
        row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(row);

        LinearLayout actions=new LinearLayout(this);actions.setPadding(0,dp(4),0,dp(12));
        play=Ui.goldButton(this,"▶  مشاهدة");play.setTextSize(17);play.setVisibility(View.GONE);
        play.setOnClickListener(v->startPlayer(item.url,details!=null&&!details.title.isEmpty()?details.title:item.title,episodes.isEmpty()?null:episodes,indexOf(item.url)));
        actions.addView(play,new LinearLayout.LayoutParams(0,dp(52),1));
        favBtn=Ui.button(this,"");favBtn.setOnClickListener(v->{boolean f=Store.toggleFav(item);paintFav();Toast.makeText(this,f?"أُضيف إلى المفضلة":"أُزيل من المفضلة",Toast.LENGTH_SHORT).show();});
        LinearLayout.LayoutParams fl=new LinearLayout.LayoutParams(-2,dp(52));fl.setMarginStart(dp(10));actions.addView(favBtn,fl);paintFav();
        root.addView(actions);

        seasonsScroll=new HorizontalScrollView(this);seasonsScroll.setHorizontalScrollBarEnabled(false);seasonsScroll.setVisibility(View.GONE);
        seasonsRow=new LinearLayout(this);seasonsRow.setPadding(0,0,0,dp(10));seasonsScroll.addView(seasonsRow);root.addView(seasonsScroll);

        epsHeader=Ui.text(this,"",17,Color.WHITE,true);epsHeader.setPadding(0,dp(6),0,dp(8));epsHeader.setVisibility(View.GONE);root.addView(epsHeader);
        spinner=new ProgressBar(this);spinner.setIndeterminateTintList(ColorStateList.valueOf(Ui.GOLD));
        LinearLayout.LayoutParams pl=new LinearLayout.LayoutParams(dp(40),dp(40));pl.gravity=Gravity.CENTER_HORIZONTAL;pl.topMargin=dp(20);root.addView(spinner,pl);
        epsBox=new LinearLayout(this);epsBox.setOrientation(LinearLayout.VERTICAL);root.addView(epsBox);
        setContentView(sv);
        Glide.with(this).load(item.image).diskCacheStrategy(DiskCacheStrategy.ALL).centerCrop().into(poster);
    }

    private int indexOf(String u){for(int i=0;i<episodes.size();i++)if(episodes.get(i).url.equals(u))return i;return -1;}
    private void paintFav(){boolean f=Store.isFav(item.url);favBtn.setText(f?"★ في المفضلة":"☆ المفضلة");favBtn.setTextColor(f?Ui.GOLD:Color.WHITE);}

    private void load(){
        Repo.details(source,item.url,new Repo.Cb<Models.Details>(){
            public void ok(Models.Details d,boolean c){details=d;show();}
            public void fail(Exception e){
                spinner.setVisibility(View.GONE);
                play.setVisibility(View.VISIBLE);play.requestFocus();
                story.setText("تعذر جلب التفاصيل. تحقق من الإنترنت، أو اضغط مشاهدة للمحاولة مباشرة.");
            }
        });
    }

    private void paintPlay(){long pos=Store.position(item.url);play.setText(pos>15000?"▶  متابعة من "+fmt(pos):"▶  مشاهدة");}

    private void show(){
        spinner.setVisibility(View.GONE);
        if(!details.title.isEmpty())title.setText(details.title);
        story.setText(details.story);
        if(item.image.isEmpty()&&!details.image.isEmpty())Glide.with(this).load(details.image).centerCrop().into(poster);
        play.setVisibility(details.playable?View.VISIBLE:View.GONE);paintPlay();
        // بالريموت: التركيز على «مشاهدة» مباشرة
        if(details.playable){View f=getCurrentFocus();if(f==null||f==backBtn)play.requestFocus();}
        seasonsRow.removeAllViews();
        if(!details.seasons.isEmpty()){
            seasonsScroll.setVisibility(View.VISIBLE);
            for(int i=0;i<details.seasons.size();i++){
                final int idx=i;TextView c=Ui.chip(this,shortSeason(details.seasons.get(i).title),false);
                c.setOnClickListener(v->selectSeason(idx));
                LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-2,-2);l.setMargins(dp(4),0,dp(4),0);seasonsRow.addView(c,l);
            }
        }else seasonsScroll.setVisibility(View.GONE);
        if(!details.episodes.isEmpty()){
            // صفحة حلقة: نعرض حلقات موسمها ونحدد الموسم الحالي
            int k=0;for(String key:details.episodesBySeason.keySet()){for(Models.Episode e:details.episodesBySeason.get(key))if(e.url.equals(item.url)&&k<details.seasons.size())paintSeason(k);k++;}
            showEpisodes(details.episodes);
        }else if(!details.seasons.isEmpty())selectSeason(0);
    }

    private static String shortSeason(String t){
        int i=t.indexOf("الموسم");if(i<0)return t;return t.substring(i).replace("مترجم","").replace("مدبلج","").replaceAll("\\s+"," ").trim();
    }
    private void paintSeason(int idx){for(int i=0;i<seasonsRow.getChildCount();i++)Ui.setChip((TextView)seasonsRow.getChildAt(i),i==idx);}

    private void selectSeason(int idx){
        paintSeason(idx);Models.Season s=details.seasons.get(idx);
        List<Models.Episode> local=details.episodesBySeason.get(s.key);
        if(local!=null){showEpisodes(local);return;}
        final int g=++gen;epsBox.removeAllViews();spinner.setVisibility(View.VISIBLE);epsHeader.setVisibility(View.GONE);
        Repo.season(source,s,new Repo.Cb<List<Models.Episode>>(){
            public void ok(List<Models.Episode> l,boolean c){if(g!=gen)return;spinner.setVisibility(View.GONE);showEpisodes(l);}
            public void fail(Exception e){if(g!=gen)return;spinner.setVisibility(View.GONE);epsHeader.setVisibility(View.VISIBLE);epsHeader.setText("لا توجد حلقات في هذا الموسم بعد.");}
        });
    }

    private static int num(Models.Episode e){String d=e.number.replaceAll("\\D","");if(d.isEmpty())return Integer.MAX_VALUE;try{return Integer.parseInt(d);}catch(Exception x){return Integer.MAX_VALUE;}}

    private void showEpisodes(List<Models.Episode> list){
        episodes=new ArrayList<>(list);
        boolean numeric=true;for(Models.Episode e:episodes)if(num(e)==Integer.MAX_VALUE)numeric=false;
        if(numeric)Collections.sort(episodes,(a,b)->Integer.compare(num(a),num(b)));
        epsBox.removeAllViews();
        epsHeader.setVisibility(View.VISIBLE);epsHeader.setText(episodes.isEmpty()?"لا توجد حلقات في هذا الموسم بعد.":"الحلقات ("+episodes.size()+")");
        int cols=Math.max(3,Math.min(8,getResources().getDisplayMetrics().widthPixels/dp(110)));
        LinearLayout row=null;
        for(int i=0;i<episodes.size();i++){
            if(i%cols==0){row=new LinearLayout(this);epsBox.addView(row);}
            final int idx=i;Models.Episode e=episodes.get(i);
            boolean current=e.url.equals(item.url);boolean watched=Store.position(e.url)>15000;
            TextView t=Ui.chip(this,e.number.isEmpty()?String.valueOf(i+1):"الحلقة "+e.number,current);
            t.setTextSize(14);t.setPadding(dp(6),dp(12),dp(6),dp(12));
            if(watched&&!current)t.setTextColor(Ui.GOLD);
            t.setOnClickListener(v->startPlayer(e.url,e.title.isEmpty()?item.title+" - الحلقة "+e.number:e.title,episodes,idx));
            LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(0,-2,1);l.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(t,l);
        }
        if(row!=null)while(row.getChildCount()<cols)row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
    }

    private void startPlayer(String url,String t,List<Models.Episode> eps,int idx){
        Intent i=new Intent(this,PlayerActivity.class).putExtra("url",url).putExtra("title",t).putExtra("source",source.id()).putExtra("idx",idx);
        if(eps!=null&&idx>=0)i.putExtra("eps",Store.epsStr(eps));
        startActivity(i);
    }

    static String fmt(long ms){long s=ms/1000;long h=s/3600,m=(s%3600)/60,x=s%60;return h>0?String.format(java.util.Locale.US,"%d:%02d:%02d",h,m,x):String.format(java.util.Locale.US,"%d:%02d",m,x);}

    @Override protected void onResume(){super.onResume();if(details!=null){paintPlay();if(!episodes.isEmpty())showEpisodes(episodes);}}
}
