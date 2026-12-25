package com.alameeere.movies;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DecodeFormat;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public class MainActivity extends Activity {
    private Source source=Repo.TOP;private int cat=0;private String query="";
    private final List<List<Models.Item>> pages=new ArrayList<>();
    private final List<Models.Item> shown=new ArrayList<>();
    private int gen=0;private boolean loading,end;
    private TextView segTop,segLaroza,status;private LinearLayout chips;private EditText search;
    private RecyclerView grid;private GridLayoutManager gl;private Adapter adapter;private ProgressBar spinner;
    private final Runnable doSearch=this::reload;
    private Updater updater;

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(Ui.BG);getWindow().setNavigationBarColor(Ui.BG);
        source=Repo.byId(Store.prefs().getString("source","topcinma"));
        updater=new Updater(this);
        build();
        App.ui.postDelayed(()->updater.check(true),4000);
        updater.handleIntent(getIntent());
        reload();
    }

    private int dp(float v){return Ui.dp(this,v);}

    private void build(){
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        // ===== الرأس =====
        LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);head.setPadding(dp(16),dp(14),dp(16),dp(8));
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.logo);logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        logo.setClipToOutline(true);logo.setBackground(Ui.round(this,Ui.CARD,0,12));head.addView(logo,new LinearLayout.LayoutParams(dp(46),dp(46)));
        TextView name=Ui.text(this,"Alameeere Movies",21,Color.WHITE,true);name.setPadding(dp(12),0,dp(12),0);
        head.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        TextView upd=Ui.button(this,"⟳ تحديث");upd.setTextSize(13);upd.setOnClickListener(v->updater.check(false));head.addView(upd);
        TextView more=Ui.button(this,"⋮");more.setPadding(dp(14),dp(8),dp(14),dp(8));
        LinearLayout.LayoutParams ml=new LinearLayout.LayoutParams(-2,-2);ml.setMarginStart(dp(8));
        more.setOnClickListener(v->menu());head.addView(more,ml);
        root.addView(head);

        // ===== المصدر =====
        LinearLayout seg=new LinearLayout(this);seg.setPadding(dp(5),dp(5),dp(5),dp(5));seg.setBackground(Ui.round(this,Ui.CARD,Ui.STROKE,18));
        segTop=segment("Topcinma");segLaroza=segment("لاروزا");
        seg.addView(segTop,new LinearLayout.LayoutParams(0,dp(46),1));seg.addView(segLaroza,new LinearLayout.LayoutParams(0,dp(46),1));
        segTop.setOnClickListener(v->setSource(Repo.TOP));segLaroza.setOnClickListener(v->setSource(Repo.LAROZA));
        LinearLayout.LayoutParams sgl=new LinearLayout.LayoutParams(-1,-2);sgl.setMargins(dp(16),dp(6),dp(16),dp(10));root.addView(seg,sgl);

        // ===== البحث =====
        LinearLayout sb=new LinearLayout(this);sb.setGravity(Gravity.CENTER_VERTICAL);sb.setPadding(dp(14),0,dp(8),0);
        sb.setBackground(Ui.round(this,Ui.CARD,Ui.STROKE,18));
        sb.addView(Ui.text(this,"⌕",24,Ui.GOLD,true));
        search=new EditText(this);search.setHint("ابحث عن فيلم أو مسلسل… ولو بجزء من الاسم");search.setHintTextColor(Ui.MUTED);
        search.setTextColor(Color.WHITE);search.setTextSize(15);search.setBackground(null);search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);search.setPadding(dp(10),dp(14),dp(10),dp(14));search.setTextDirection(View.TEXT_DIRECTION_RTL);
        sb.addView(search,new LinearLayout.LayoutParams(0,-2,1));
        TextView clear=Ui.text(this,"✕",18,Ui.MUTED,true);clear.setPadding(dp(12),dp(8),dp(12),dp(8));clear.setFocusable(true);clear.setVisibility(View.GONE);
        clear.setOnClickListener(v->{search.setText("");hideKeyboard();});sb.addView(clear);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable e){
                String q=e.toString().trim();clear.setVisibility(q.isEmpty()?View.GONE:View.VISIBLE);
                App.ui.removeCallbacks(doSearch);
                if(q.equals(query))return;
                if(q.isEmpty()){query="";reload();return;}
                localFilter(q); // نتيجة فورية مما هو معروض
                if(q.length()>=2){query=q;App.ui.postDelayed(doSearch,450);}
            }
        });
        search.setOnEditorActionListener((v,id,ev)->{
            if(id==EditorInfo.IME_ACTION_SEARCH||(ev!=null&&ev.getKeyCode()==KeyEvent.KEYCODE_ENTER)){
                String q=search.getText().toString().trim();App.ui.removeCallbacks(doSearch);hideKeyboard();
                if(!q.isEmpty()){query=q;reload();}return true;}
            return false;
        });
        LinearLayout.LayoutParams sl=new LinearLayout.LayoutParams(-1,-2);sl.setMargins(dp(16),0,dp(16),dp(10));root.addView(sb,sl);

        // ===== الأقسام =====
        HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);
        chips=new LinearLayout(this);chips.setPadding(dp(12),0,dp(12),dp(8));hs.addView(chips);root.addView(hs);

        // ===== الشبكة =====
        FrameLayout body=new FrameLayout(this);
        grid=new RecyclerView(this);grid.setClipToPadding(false);grid.setPadding(dp(10),dp(4),dp(10),dp(24));
        gl=new GridLayoutManager(this,spanCount()){
            // بالريموت: عند آخر صف لا يهرب التركيز للأعلى، بل نبقى ونحمّل الصفحة التالية
            @Override public View onInterceptFocusSearch(@NonNull View focused,int direction){
                if(direction==View.FOCUS_DOWN){
                    View item=findContainingItemView(focused);
                    // آخر صف = لا توجد بطاقة تحت هذه البطاقة
                    if(item!=null&&!end&&getPosition(item)+getSpanCount()>=getItemCount()){loadMore();return focused;}
                }
                return super.onInterceptFocusSearch(focused,direction);
            }
        };
        grid.setLayoutManager(gl);
        adapter=new Adapter();grid.setAdapter(adapter);grid.setItemViewCacheSize(30);
        grid.addOnScrollListener(new RecyclerView.OnScrollListener(){
            @Override public void onScrolled(@NonNull RecyclerView r,int dx,int dy){
                if(gl.findLastVisibleItemPosition()>=shown.size()-gl.getSpanCount()*3)loadMore();
            }
        });
        body.addView(grid,new FrameLayout.LayoutParams(-1,-1));
        status=Ui.text(this,"",15,Ui.MUTED,false);status.setGravity(Gravity.CENTER);status.setPadding(dp(30),dp(30),dp(30),dp(30));
        status.setFocusable(true);status.setClickable(true);status.setOnClickListener(v->reload());
        body.addView(status,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
        spinner=new ProgressBar(this);spinner.setIndeterminateTintList(ColorStateList.valueOf(Ui.GOLD));
        body.addView(spinner,new FrameLayout.LayoutParams(dp(42),dp(42),Gravity.CENTER));
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        paintSource();
    }

    private int spanCount(){int w=getResources().getDisplayMetrics().widthPixels;return Math.max(2,Math.min(8,w/dp(165)));}
    /** تدوير الجوال: نعيد حساب عدد الأعمدة */
    @Override public void onConfigurationChanged(@NonNull Configuration c){super.onConfigurationChanged(c);if(gl!=null)gl.setSpanCount(spanCount());}

    private TextView segment(String s){TextView t=Ui.text(this,s,16,Color.WHITE,true);t.setGravity(Gravity.CENTER);t.setFocusable(true);t.setClickable(true);return t;}
    private void paintSource(){
        boolean top=source==Repo.TOP;
        segTop.setTextColor(top?Ui.GOLD:Ui.MUTED);segLaroza.setTextColor(top?Ui.MUTED:Ui.GOLD);
        segTop.setBackground(Ui.focusable(this,top?Ui.CARD2:Ui.CARD,top?Ui.CARD2:Ui.CARD,14));
        segLaroza.setBackground(Ui.focusable(this,top?Ui.CARD:Ui.CARD2,top?Ui.CARD:Ui.CARD2,14));
        chips.removeAllViews();
        List<String[]> cats=source.categories();
        for(int i=0;i<=cats.size();i++){
            final int idx=i<cats.size()?i:-1;
            TextView c=Ui.chip(this,idx<0?"★ المفضلة":cats.get(i)[0],idx==cat&&query.isEmpty());
            c.setOnClickListener(v->{cat=idx;if(!query.isEmpty()){query="";search.setText("");}reload();});
            LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-2,-2);l.setMargins(dp(4),0,dp(4),0);chips.addView(c,l);
        }
    }
    private void paintChips(){List<String[]> cats=source.categories();for(int i=0;i<chips.getChildCount();i++){int idx=i<cats.size()?i:-1;Ui.setChip((TextView)chips.getChildAt(i),idx==cat&&query.isEmpty());}}

    private void setSource(Source s){
        if(s==source)return;source=s;cat=0;Store.prefs().edit().putString("source",s.id()).apply();paintSource();reload();
    }

    // ===== التحميل =====
    private void reload(){
        gen++;pages.clear();shown.clear();end=false;loading=false;adapter.notifyDataSetChanged();paintChips();
        if(cat<0&&query.isEmpty()){
            shown.addAll(Store.favorites());adapter.notifyDataSetChanged();spinner.setVisibility(View.GONE);
            showStatus(shown.isEmpty()?"لا توجد عناصر في المفضلة بعد.\nاضغط ★ على أي فيلم أو مسلسل لإضافته.":null);end=true;return;
        }
        loadPage(1);
    }
    private void loadMore(){if(!loading&&!end&&!pages.isEmpty()&&!(cat<0&&query.isEmpty()))loadPage(pages.size()+1);}

    private void loadPage(int page){
        loading=true;final int g=gen;
        if(page==1){spinner.setVisibility(View.VISIBLE);showStatus(null);}
        Repo.Cb<List<Models.Item>> cb=new Repo.Cb<List<Models.Item>>(){
            public void ok(List<Models.Item> data,boolean fromCache){
                if(g!=gen)return;spinner.setVisibility(View.GONE);loading=false;
                while(pages.size()<page)pages.add(new ArrayList<>());
                int before=rawCount();
                pages.set(page-1,data);
                rebuild();
                if(page==1&&!shown.isEmpty())focusFirst();
                if(data.isEmpty()||(page>1&&rawCount()==before))end=true;
                // البحث جمع الحلقات في بطاقات قليلة: نجلب الصفحة التالية تلقائيًا لنملأ الشاشة
                if(!query.isEmpty()&&!end&&shown.size()<12&&page<5)App.ui.post(MainActivity.this::loadMore);
                if(shown.isEmpty())showStatus(query.isEmpty()?"لا يوجد محتوى في هذا القسم الآن.":"لا توجد نتائج لـ «"+query+"» في "+source.name()+".\nجرّب جزءًا آخر من الاسم أو المصدر الآخر.");
            }
            public void fail(Exception e){
                if(g!=gen)return;spinner.setVisibility(View.GONE);loading=false;
                if(page==1&&shown.isEmpty())showStatus("تعذر الاتصال بـ "+source.name()+".\nتحقق من الإنترنت ثم اضغط هنا لإعادة المحاولة.");
                else if(page>1)end=true;
            }
        };
        List<String[]> cats=source.categories();
        String cu=cats.get(cat>=0&&cat<cats.size()?cat:0)[1];
        if(!query.isEmpty())Repo.search(source,query,page,cb);else Repo.list(source,cu,page,cb);
    }
    /** بالريموت: أول ما تفتح القائمة يكون التركيز على أول بطاقة (لو ما فيه تركيز أصلًا) */
    private void focusFirst(){
        grid.post(()->{
            View f=getCurrentFocus();
            if(f!=null&&f!=status)return;
            if(gl.findViewByPosition(0)!=null)gl.findViewByPosition(0).requestFocus();
        });
    }
    private int shownCount(){return shown.size();}
    private int rawCount(){HashSet<String> u=new HashSet<>();for(List<Models.Item> p:pages)for(Models.Item i:p)u.add(i.url);return u.size();}

    private static final java.util.regex.Pattern EP=java.util.regex.Pattern.compile("\\s*[-|–]?\\s*(ال)?حلق[ةه]\\s*(\\d+)?.*$");
    /** اسم المسلسل بدون رقم الحلقة: «مسلسل حلم اشرف 2 الحلقة 46…» ← «مسلسل حلم اشرف 2» */
    static String seriesName(String t){java.util.regex.Matcher m=EP.matcher(t);return m.find()&&m.start()>0?t.substring(0,m.start()).trim():null;}
    static int epNumber(String t){java.util.regex.Matcher m=java.util.regex.Pattern.compile("حلق[ةه]\\s*(\\d+)").matcher(t);return m.find()?Integer.parseInt(m.group(1)):Integer.MAX_VALUE;}

    private void rebuild(){
        shown.clear();HashSet<String> seen=new HashSet<>();
        if(!query.isEmpty()){
            // في البحث: بطاقة واحدة لكل مسلسل بدل كل حلقاته
            java.util.LinkedHashMap<String,Models.Item> groups=new java.util.LinkedHashMap<>();java.util.HashMap<String,Integer> counts=new java.util.HashMap<>(),best=new java.util.HashMap<>();
            for(List<Models.Item> p:pages)for(Models.Item i:p){
                if(!seen.add(i.url))continue;
                String sn=seriesName(i.title);
                if(sn==null){groups.put("u|"+i.url,i);continue;}
                String k="s|"+norm(sn);counts.put(k,counts.getOrDefault(k,0)+1);int n=epNumber(i.title);
                if(!groups.containsKey(k)||n<best.get(k)){
                    Models.Item c=new Models.Item(i.source,sn,i.url,i.image,"",i.badge);
                    if(groups.containsKey(k))groups.put(k,c);else groups.put(k,c);best.put(k,n);
                }
            }
            for(java.util.Map.Entry<String,Models.Item> e:groups.entrySet()){
                Models.Item it=e.getValue();Integer c=counts.get(e.getKey());
                if(c!=null&&c>1)it.meta=c+" حلقة";shown.add(it);
            }
            adapter.notifyDataSetChanged();showStatus(null);return;
        }
        for(List<Models.Item> p:pages)for(Models.Item i:p)if(seen.add(i.url))shown.add(i);
        adapter.notifyDataSetChanged();showStatus(null);
    }

    static String norm(String s){
        String n=Normalizer.normalize(s.toLowerCase(),Normalizer.Form.NFKD).replaceAll("[\\u064B-\\u065F\\u0670\\u0640]","");
        return n.replaceAll("[أإآ]","ا").replace('ة','ه').replace('ى','ي');
    }
    private void localFilter(String q){
        String nq=norm(q);List<Models.Item> keep=new ArrayList<>();
        for(Models.Item i:shown)if(norm(i.title).contains(nq))keep.add(i);
        if(!keep.isEmpty()){shown.clear();shown.addAll(keep);adapter.notifyDataSetChanged();}
    }

    private void showStatus(String s){status.setVisibility(s==null?View.GONE:View.VISIBLE);if(s!=null)status.setText(s);}
    private void hideKeyboard(){InputMethodManager im=(InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE);if(im!=null)im.hideSoftInputFromWindow(search.getWindowToken(),0);}

    private void menu(){
        String[] opts={"التحقق من وجود تحديث","مسح الذاكرة المؤقتة (48 ساعة)","عن التطبيق"};
        new AlertDialog.Builder(this).setItems(opts,(d,w)->{
            if(w==0)updater.check(false);
            else if(w==1){App.pool.execute(App::clearAll);Toast.makeText(this,"تم مسح الذاكرة المؤقتة",Toast.LENGTH_SHORT).show();reload();}
            else new AlertDialog.Builder(this).setTitle("Alameeere Movies").setMessage("الإصدار "+updater.versionName()+"\n\nأفلام ومسلسلات من توب سينما ولاروزا بمشغل مستقل بدون إعلانات.\nيحفظ ما تتصفحه وتشاهده 48 ساعة لتسريع الفتح.").setPositiveButton("تمام",null).show();
        }).show();
    }

    void open(Models.Item it){startActivity(new Intent(this,DetailsActivity.class).putExtra("item",Store.j(it).toString()));}

    @Override protected void onResume(){super.onResume();updater.onResume();if(cat<0&&query.isEmpty())reload();else adapter.notifyDataSetChanged();}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);updater.handleIntent(i);}
    @Override public void onBackPressed(){
        if(!query.isEmpty()){search.setText("");return;}
        if(cat!=0){cat=0;reload();return;}
        super.onBackPressed();
    }

    private class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder>{
        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p,int t){
            PosterCard c=new PosterCard(MainActivity.this);
            RecyclerView.LayoutParams l=new RecyclerView.LayoutParams(-1,-2);l.setMargins(dp(6),dp(6),dp(6),dp(6));c.setLayoutParams(l);
            return new RecyclerView.ViewHolder(c){};
        }
        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h,int pos){
            PosterCard c=(PosterCard)h.itemView;Models.Item it=shown.get(pos);
            c.title.setText(it.title);
            String b=!it.meta.isEmpty()?it.meta:it.badge;c.badge.setText(b);c.badge.setVisibility(b.isEmpty()?View.GONE:View.VISIBLE);
            c.setFav(Store.isFav(it.url));
            Glide.with(MainActivity.this).load(it.image).diskCacheStrategy(DiskCacheStrategy.ALL).format(DecodeFormat.PREFER_RGB_565).placeholder(Ui.round(MainActivity.this,Ui.CARD2,0,14)).centerCrop().into(c.image);
            c.setOnClickListener(v->open(it));
            c.star.setOnClickListener(v->{boolean f=Store.toggleFav(it);c.setFav(f);Toast.makeText(MainActivity.this,f?"أُضيف إلى المفضلة":"أُزيل من المفضلة",Toast.LENGTH_SHORT).show();});
            c.setOnLongClickListener(v->{c.star.performClick();return true;});
        }
        @Override public int getItemCount(){return shown.size();}
    }
}
