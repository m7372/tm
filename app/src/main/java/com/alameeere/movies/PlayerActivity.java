package com.alameeere.movies;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.DisplayCutout;
import android.view.GestureDetector;
import android.view.InputDevice;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackGroup;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/** مشغل مستقل بلا إعلانات: سيرفرات، جودات، تمديد، تقديم وتأخير 10 ثوانٍ */
@OptIn(markerClass=UnstableApi.class)
public class PlayerActivity extends Activity {
    private static final long STEP=10_000;
    private ExoPlayer player;private PlayerView view;
    private TextView titleV,status,serverBtn,qualityBtn,fitBtn,nextBtn,seekHint,errorText,retryBtn,liveQ;private String lastQ="";private boolean swallowOk;private LinearLayout topBar,errorBox;private ProgressBar spinner;
    private android.widget.ImageView watermark;
    private Source source;private String url,title;private List<Models.Episode> eps=new ArrayList<>();private int idx=-1;
    private List<Models.Server> servers=new ArrayList<>();private int current=-1;private final HashSet<Integer> failed=new HashSet<>();
    private WebSniffer sniffer;private int gen=0;private int fit=0;private boolean started;
    private int safeLeft,safeTop,safeRight,safeBottom;
    private static final int[] FITS={AspectRatioFrameLayout.RESIZE_MODE_FIT,AspectRatioFrameLayout.RESIZE_MODE_FILL,AspectRatioFrameLayout.RESIZE_MODE_ZOOM};
    private static final String[] FIT_NAMES={"ملاءمة","تمديد","تكبير"};

    private int dp(float v){return Ui.dp(this,v);}

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        source=Repo.byId(getIntent().getStringExtra("source"));
        url=getIntent().getStringExtra("url");title=getIntent().getStringExtra("title");idx=getIntent().getIntExtra("idx",-1);
        String e=getIntent().getStringExtra("eps");if(e!=null)eps=Store.epsStr(e);
        fit=Store.prefs().getInt("fit",0);if(fit<0||fit>=FITS.length)fit=0;
        sniffer=new WebSniffer(this);
        updateCutoutMode();
        build();immersive();
        startEpisode();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void build(){
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        view=new PlayerView(this);view.setShowNextButton(false);view.setShowPreviousButton(false);
        view.setShowShuffleButton(false);view.setShowSubtitleButton(false);view.setControllerShowTimeoutMs(3500);
        view.setResizeMode(FITS[fit]);view.setKeepContentOnPlayerReset(true);
        view.setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER);
        root.addView(view,new FrameLayout.LayoutParams(-1,-1));

        topBar=new LinearLayout(this);topBar.setGravity(Gravity.CENTER_VERTICAL);topBar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        topBar.setPadding(dp(14),dp(10),dp(14),dp(10));
        topBar.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{Color.argb(200,0,0,0),Color.TRANSPARENT}));
        TextView back=Ui.button(this,"→");back.setOnClickListener(v->finish());topBar.addView(back);
        titleV=Ui.text(this,title,16,Color.WHITE,true);titleV.setSingleLine(true);titleV.setEllipsize(TextUtils.TruncateAt.END);titleV.setPadding(dp(12),0,dp(12),0);
        topBar.addView(titleV,new LinearLayout.LayoutParams(0,-2,1));
        serverBtn=barBtn("السيرفر");serverBtn.setOnClickListener(v->chooseServer());
        qualityBtn=barBtn("الجودة");qualityBtn.setOnClickListener(v->chooseQuality());
        fitBtn=barBtn("⛶ "+FIT_NAMES[fit]);fitBtn.setOnClickListener(v->cycleFit());
        nextBtn=barBtn("التالية ⏭");nextBtn.setOnClickListener(v->next());
        root.addView(topBar,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));

        // الجودة الفعلية التي تُعرض الآن (من دقة الفيديو المفكوك نفسه)
        liveQ=Ui.text(this,"",13,Color.WHITE,true);liveQ.setPadding(dp(10),dp(5),dp(10),dp(5));
        liveQ.setBackground(Ui.round(this,Color.argb(170,0,0,0),Color.argb(140,232,184,74),10));liveQ.setVisibility(View.GONE);
        FrameLayout.LayoutParams ql=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.LEFT);ql.setMargins(dp(18),0,0,dp(78));
        root.addView(liveQ,ql);

        watermark=new android.widget.ImageView(this);watermark.setImageResource(R.drawable.watermark);
        watermark.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);watermark.setAlpha(0.35f);
        FrameLayout.LayoutParams wl=new FrameLayout.LayoutParams(dp(120),dp(104),Gravity.BOTTOM|Gravity.RIGHT);
        wl.setMargins(0,0,dp(18),dp(18));root.addView(watermark,wl);
        // الفيديو نفسه يمتد لحواف الشاشة، لكن أزرار التحكم والشعار تبقى بعيدًا عن الكاميرا وأشرطة النظام
        root.setOnApplyWindowInsetsListener((v,insets)->{
            int left=insets.getSystemWindowInsetLeft(),top=insets.getSystemWindowInsetTop();
            int right=insets.getSystemWindowInsetRight(),bottom=insets.getSystemWindowInsetBottom();
            if(Build.VERSION.SDK_INT>=28){
                DisplayCutout cutout=insets.getDisplayCutout();
                if(cutout!=null){
                    left=Math.max(left,cutout.getSafeInsetLeft());top=Math.max(top,cutout.getSafeInsetTop());
                    right=Math.max(right,cutout.getSafeInsetRight());bottom=Math.max(bottom,cutout.getSafeInsetBottom());
                }
            }
            safeLeft=left;safeTop=top;safeRight=right;safeBottom=bottom;
            topBar.setPadding(dp(14)+left,dp(10)+top,dp(14)+right,dp(10));
            wl.setMargins(0,0,dp(18)+right,dp(18)+bottom);watermark.setLayoutParams(wl);
            FrameLayout.LayoutParams qlp=(FrameLayout.LayoutParams)liveQ.getLayoutParams();qlp.setMargins(dp(18)+left,0,0,dp(78)+bottom);liveQ.setLayoutParams(qlp);
            applyPlayerInsets();
            return insets;
        });
        spinner=new ProgressBar(this);spinner.setIndeterminateTintList(ColorStateList.valueOf(Ui.GOLD));
        root.addView(spinner,new FrameLayout.LayoutParams(dp(52),dp(52),Gravity.CENTER));
        status=Ui.text(this,"",14,Color.WHITE,false);status.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams sl=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER);sl.topMargin=dp(70);root.addView(status,sl);

        seekHint=Ui.text(this,"",22,Color.WHITE,true);seekHint.setPadding(dp(18),dp(10),dp(18),dp(10));seekHint.setBackground(Ui.round(this,Color.argb(150,0,0,0),0,20));seekHint.setVisibility(View.GONE);
        root.addView(seekHint,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));

        errorBox=new LinearLayout(this);errorBox.setOrientation(LinearLayout.VERTICAL);errorBox.setGravity(Gravity.CENTER);errorBox.setVisibility(View.GONE);
        errorBox.setPadding(dp(24),dp(20),dp(24),dp(20));errorBox.setBackground(Ui.round(this,Color.argb(230,20,24,33),Ui.STROKE,18));
        errorText=Ui.text(this,"",15,Color.WHITE,true);errorText.setGravity(Gravity.CENTER);errorBox.addView(errorText);
        LinearLayout eb=new LinearLayout(this);eb.setPadding(0,dp(14),0,0);
        TextView retry=Ui.goldButton(this,"إعادة المحاولة");retry.setOnClickListener(v->{errorBox.setVisibility(View.GONE);failed.clear();loadServers(true);});eb.addView(retry);retryBtn=retry;
        TextView pick=Ui.button(this,"اختيار سيرفر");pick.setOnClickListener(v->chooseServer());LinearLayout.LayoutParams pl=new LinearLayout.LayoutParams(-2,-2);pl.setMarginStart(dp(10));eb.addView(pick,pl);
        errorBox.addView(eb);
        root.addView(errorBox,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        setContentView(root);

        view.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener)v->{
            if(v==View.VISIBLE){topBar.setVisibility(View.VISIBLE);if(!lastQ.isEmpty()){App.ui.removeCallbacks(hideQ);liveQ.setVisibility(View.VISIBLE);}}
            else{if(!topBar.hasFocus())topBar.setVisibility(View.GONE);App.ui.removeCallbacks(hideQ);liveQ.setVisibility(View.GONE);}
        });

        // نقرتان يمين/يسار الشاشة: تقديم/تأخير 10 ثوانٍ
        GestureDetector gd=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDoubleTap(@NonNull MotionEvent e){
                if(player==null)return false;
                if(e.getX()>view.getWidth()/2f)seek(STEP);else seek(-STEP);return true;
            }
            @Override public boolean onSingleTapConfirmed(@NonNull MotionEvent e){
                if(view.isControllerFullyVisible())view.hideController();else view.showController();return true;
            }
        });
        view.setOnTouchListener((v,e)->{gd.onTouchEvent(e);return true;});
    }

    private TextView barBtn(String s){
        TextView t=Ui.button(this,s);t.setTextSize(13);t.setPadding(dp(12),dp(7),dp(12),dp(7));
        LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-2,-2);l.setMarginStart(dp(6));topBar.addView(t,l);
        // بالريموت: طالما الزر عليه التركيز يبقى الشريط ظاهرًا ولا يختفي
        t.setOnFocusChangeListener((v,has)->{
            if(has){topBar.setVisibility(View.VISIBLE);view.setControllerShowTimeoutMs(-1);view.showController();}
            else App.ui.post(()->{if(!topBar.hasFocus()){view.setControllerShowTimeoutMs(3500);view.showController();}});
        });
        return t;
    }

    /** في وضع التمديد فقط، اسمح للفيديو أن يتجاوز منطقة ثقب/نتوء الكاميرا ويملأ الشاشة كاملة */
    private void updateCutoutMode(){
        if(Build.VERSION.SDK_INT<28)return;
        WindowManager.LayoutParams attrs=getWindow().getAttributes();
        attrs.layoutInDisplayCutoutMode=fit==1
            ?(Build.VERSION.SDK_INT>=30
                ?WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                :WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES)
            :WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
        getWindow().setAttributes(attrs);
    }

    private void applyPlayerInsets(){
        if(view==null)return;
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)view.getLayoutParams();
        // أندرويد 15 يفرض الرسم داخل منطقة الكاميرا، لذا نحصر التجاوز بوضع التمديد عبر الهوامش
        if(fit==1)lp.setMargins(0,0,0,0);
        else lp.setMargins(safeLeft,safeTop,safeRight,safeBottom);
        view.setLayoutParams(lp);
    }

    private void applyFit(){
        view.setResizeMode(FITS[fit]);
        fitBtn.setText("⛶ "+FIT_NAMES[fit]);
        updateCutoutMode();applyPlayerInsets();
        Store.prefs().edit().putInt("fit",fit).apply();
    }

    @SuppressWarnings("deprecation")
    private void immersive(){
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller=getWindow().getInsetsController();
            if(controller!=null){
                controller.hide(WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
            return;
        }
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            |View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
    @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)immersive();}

    private boolean hasNext(){return idx>=0&&idx+1<eps.size();}

    private void startEpisode(){
        watermark.animate().cancel();watermark.setAlpha(0.35f);
        titleV.setText(title);nextBtn.setVisibility(hasNext()?View.VISIBLE:View.GONE);
        servers.clear();failed.clear();current=-1;started=false;lastQ="";liveQ.setVisibility(View.GONE);
        loadServers(false);
    }

    private void setStatus(String s){status.setText(s==null?"":s);status.setVisibility(s==null?View.GONE:View.VISIBLE);spinner.setVisibility(s==null?View.GONE:View.VISIBLE);}

    private void loadServers(boolean fresh){
        final int g=++gen;setStatus("جارٍ جلب السيرفرات…");
        App.pool.execute(()->{
            List<Models.Server> l;Exception err=null;
            try{l=Repo.serversBlocking(source,url,fresh);if(l.isEmpty()&&!fresh)l=Repo.serversBlocking(source,url,true);}catch(Exception e){l=new ArrayList<>();err=e;}
            final List<Models.Server> res=l;final Exception er=err;
            App.ui.post(()->{
                if(g!=gen||isFinishing())return;
                servers=res;
                if(servers.isEmpty()){setStatus(null);showError(er!=null?"تعذر الاتصال بالموقع. تحقق من الإنترنت.":"لا توجد سيرفرات مشاهدة لهذا العمل بعد.");return;}
                tryServer(preferred());
            });
        });
    }

    /** نبدأ بآخر سيرفر نجح معك */
    private int preferred(){
        String last=Store.prefs().getString("last_server_"+source.id(),"");
        for(int i=0;i<servers.size();i++)if(!last.isEmpty()&&host(servers.get(i).url).equals(last)&&!failed.contains(i))return i;
        for(int i=0;i<servers.size();i++)if(!failed.contains(i))return i;
        return -1;
    }
    private static String host(String u){try{String h=Uri.parse(u).getHost();return h==null?"":h;}catch(Exception e){return "";}}

    private void tryServer(int i){
        if(i<0){setStatus(null);showError(null);return;}
        final int g=++gen;current=i;sniffer.cancel();errorBox.setVisibility(View.GONE);
        Models.Server s=servers.get(i);
        serverBtn.setText("السيرفر: "+s.name);
        setStatus("جارٍ تجهيز "+s.name+" ("+(i+1)+" من "+servers.size()+")…");
        Models.Stream c=Repo.cachedStream(s.url);
        if(c!=null){play(c,g);return;}
        App.pool.execute(()->{
            Models.Stream st=null;try{st=Extractor.extract(s);}catch(Exception ignored){}
            final Models.Stream fs=st;
            App.ui.post(()->{
                if(g!=gen||isFinishing())return;
                if(fs!=null){Repo.rememberStream(s.url,fs);play(fs,g);return;}
                // السيرفر يخفي الرابط: نجرب المتصفح المخفي
                sniffer.start(s,new WebSniffer.Cb(){
                    public void found(Models.Stream st2){if(g!=gen)return;Repo.rememberStream(s.url,st2);play(st2,g);}
                    public void failed(){if(g!=gen)return;failNext();}
                });
            });
        });
    }

    private void failNext(){
        if(current>=0){failed.add(current);Repo.forgetStream(servers.get(current).url);}
        int n=-1;for(int k=1;k<=servers.size();k++){int j=(current+k)%servers.size();if(!failed.contains(j)){n=j;break;}}
        tryServer(n);
    }

    private void showError(String msg){
        errorBox.setVisibility(View.VISIBLE);
        errorText.setText(msg!=null?msg:"تعذر تشغيل هذا العمل من السيرفرات المتاحة حاليًا.");
        // بالريموت: التركيز مباشرة على «إعادة المحاولة»
        retryBtn.requestFocus();
    }

    private void play(Models.Stream st,int g){
        long resume=player!=null&&started?player.getCurrentPosition():Store.position(url);
        releasePlayer(false);
        HashMap<String,String> h=new HashMap<>();
        if(st.referer!=null&&!st.referer.isEmpty()){h.put("Referer",st.referer);h.put("Origin",Net.origin(st.referer));}
        OkHttpDataSource.Factory http=new OkHttpDataSource.Factory(Net.client).setUserAgent(st.ua).setDefaultRequestProperties(h);
        CacheDataSource.Factory cache=new CacheDataSource.Factory().setCache(App.videoCache()).setUpstreamDataSourceFactory(http)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR);
        // الرسيفرات الضعيفة: تخزين مسبق أقل حتى لا تمتلئ الذاكرة
        boolean weak=App.weakDevice();
        DefaultLoadControl lc=new DefaultLoadControl.Builder().setBufferDurationsMs(weak?15_000:30_000,weak?50_000:120_000,1_500,3_000).build();
        // إذا فشل مفكّك ترميز الجهاز (مثل H265 على الرسيفرات) نجرب مفكّكًا آخر قبل اعتبار السيرفر معطّلًا
        DefaultRenderersFactory rf=new DefaultRenderersFactory(this).setEnableDecoderFallback(true);
        player=new ExoPlayer.Builder(this,rf).setMediaSourceFactory(new DefaultMediaSourceFactory(cache)).setLoadControl(lc)
            .setSeekBackIncrementMs(STEP).setSeekForwardIncrementMs(STEP).build();
        view.setPlayer(player);
        // الأولوية دائمًا للجودة الأقل، إلا إذا اختار المستخدم غيرها يدويًا
        applyQualityMode();
        MediaItem.Builder mi=new MediaItem.Builder().setUri(Uri.parse(st.url));
        if(st.isHls())mi.setMimeType(MimeTypes.APPLICATION_M3U8);
        player.setMediaItem(mi.build());
        if(resume>5000)player.seekTo(resume);
        final ExoPlayer p=player;
        player.addListener(new Player.Listener(){
            @Override public void onPlaybackStateChanged(int s){
                if(g!=gen||p!=player)return;
                if(s==Player.STATE_BUFFERING&&started)setStatus("جارٍ التحميل…");
                if(s==Player.STATE_READY){
                    if(!started){started=true;Store.prefs().edit().putString("last_server_"+source.id(),host(servers.get(current).url)).apply();
                        if(resume>5000)Toast.makeText(PlayerActivity.this,"متابعة من "+DetailsActivity.fmt(resume),Toast.LENGTH_SHORT).show();}
                    setStatus(null);
                }
                if(s==Player.STATE_ENDED){Store.clearPosition(url);if(hasNext())next();}
            }
            @Override public void onTracksChanged(@NonNull Tracks t){updateQualityLabel();}
            // تتغير الدقة أثناء التشغيل التلقائي: نحدّث الجودة الفعلية فورًا
            @Override public void onVideoSizeChanged(@NonNull VideoSize vs){if(p==player)updateQualityLabel();}
            @Override public void onIsPlayingChanged(boolean playing){
                if(playing&&p==player)watermark.animate().alpha(0f).setStartDelay(800).setDuration(900).start();
            }
            @Override public void onPlayerError(@NonNull PlaybackException e){
                if(g!=gen||p!=player)return;
                if(started)Toast.makeText(PlayerActivity.this,"انقطع البث، أجرّب سيرفر آخر…",Toast.LENGTH_SHORT).show();
                failNext();
            }
        });
        player.prepare();player.play();
    }

    /** تسمية الجودة من الدقة الفعلية؛ الأفلام العريضة (1920×800) تُحسب 1080p حسب عرضها */
    static String tier(int w,int h){
        int s=Math.max(Math.min(w,h),Math.max(w,h)*9/16);
        if(s>=2000)return "4K";if(s>=1300)return "1440p";if(s>=1000)return "1080p FHD";if(s>=680)return "720p HD";
        if(s>=460)return "480p";if(s>=340)return "360p";return s>0?s+"p":"";
    }
    private void updateQualityLabel(){
        if(player==null)return;Format f=player.getVideoFormat();VideoSize vs=player.getVideoSize();
        int w=vs.width>0?vs.width:(f!=null?f.width:0),h=vs.height>0?vs.height:(f!=null?f.height:0);
        int count=videoTracks().size();
        String t=tier(w,h);String q=t.isEmpty()?"الجودة":t.split(" ")[0];
        boolean auto=true;for(TrackGroup k:player.getTrackSelectionParameters().overrides.keySet())if(k.type==C.TRACK_TYPE_VIDEO)auto=false;
        qualityBtn.setText((count>1&&auto?(qMode()==0?"الأقل · ":"تلقائي · "):"")+q);
        if(t.isEmpty())return;
        int br=f!=null?(f.bitrate>0?f.bitrate:f.peakBitrate>0?f.peakBitrate:f.averageBitrate):0;
        String label="▣ "+t+"  ·  "+w+"×"+h+(br>0?"  ·  "+String.format(java.util.Locale.US,"%.1f Mbps",br/1e6):"");
        if(!label.equals(lastQ)){
            boolean changed=!lastQ.isEmpty();lastQ=label;liveQ.setText(label);
            // تظهر مع أزرار التحكم، وتظهر ثلاث ثوانٍ عند أول تشغيل أو عند تغيّر الجودة
            liveQ.setVisibility(View.VISIBLE);App.ui.removeCallbacks(hideQ);
            if(!view.isControllerFullyVisible())App.ui.postDelayed(hideQ,changed?2500:3500);
        }
    }
    private final Runnable hideQ=()->{if(view!=null&&!view.isControllerFullyVisible())liveQ.setVisibility(View.GONE);};

    private List<int[]> videoTracks(){
        List<int[]> l=new ArrayList<>();if(player==null)return l;
        List<Tracks.Group> gs=player.getCurrentTracks().getGroups();
        for(int gi=0;gi<gs.size();gi++){Tracks.Group g=gs.get(gi);if(g.getType()!=C.TRACK_TYPE_VIDEO)continue;
            for(int t=0;t<g.length;t++)if(g.isTrackSupported(t))l.add(new int[]{gi,t,g.getTrackFormat(t).height});}
        Collections_sort(l);
        return l;
    }
    private static void Collections_sort(List<int[]> l){java.util.Collections.sort(l,(a,b)->Integer.compare(b[2],a[2]));}

    /** 0 = أقل جودة (الافتراضي)، 1 = تلقائي */
    private int qMode(){return Store.prefs().getInt("qmode",0);}
    private void applyQualityMode(){
        if(player==null)return;
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO).setForceLowestBitrate(qMode()==0).build());
    }
    private void chooseQuality(){
        if(player==null){Toast.makeText(this,"انتظر حتى يبدأ التشغيل",Toast.LENGTH_SHORT).show();return;}
        List<int[]> l=videoTracks();
        if(l.size()<=1){Format f=player.getVideoFormat();Toast.makeText(this,"هذا السيرفر يوفر جودة واحدة"+(f!=null&&f.height>0?" ("+f.height+"p)":"")+". جرّب سيرفر آخر لجودات أكثر.",Toast.LENGTH_LONG).show();return;}
        String[] names=new String[l.size()+2];names[0]="أقل جودة (الافتراضي)";names[1]="تلقائي (حسب سرعة الإنترنت)";
        for(int i=0;i<l.size();i++){int hh=l.get(i)[2];names[i+2]=hh+"p"+(hh>=1080?" FHD":hh>=720?" HD":" SD");}
        new AlertDialog.Builder(this).setTitle("الجودة").setItems(names,(d,w)->{
            if(player==null)return;
            if(w<2){Store.prefs().edit().putInt("qmode",w).apply();applyQualityMode();}
            else{int[] x=l.get(w-2);TrackGroup tg=player.getCurrentTracks().getGroups().get(x[0]).getMediaTrackGroup();
                player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setForceLowestBitrate(false).setOverrideForType(new TrackSelectionOverride(tg,x[1])).build());}
            App.ui.postDelayed(this::updateQualityLabel,600);
        }).show();
    }

    private void chooseServer(){
        if(servers.isEmpty()){Toast.makeText(this,"لا توجد سيرفرات بعد",Toast.LENGTH_SHORT).show();return;}
        String[] n=new String[servers.size()];
        for(int i=0;i<n.length;i++)n[i]=(i==current?"● ":"")+servers.get(i).name+(failed.contains(i)?"  (لم يعمل)":"");
        new AlertDialog.Builder(this).setTitle("اختر السيرفر").setItems(n,(d,w)->{failed.remove(w);Repo.forgetStream(servers.get(w).url);tryServer(w);}).show();
    }

    private void cycleFit(){fit=(fit+1)%FITS.length;applyFit();}

    private void seek(long d){
        if(player==null)return;long dur=player.getDuration();long p=Math.max(0,player.getCurrentPosition()+d);if(dur>0)p=Math.min(p,dur-1000);
        player.seekTo(p);
        seekHint.setText(d>0?"10 ⏩":"⏪ 10");seekHint.setVisibility(View.VISIBLE);
        App.ui.removeCallbacks(hideHint);App.ui.postDelayed(hideHint,700);
    }
    private final Runnable hideHint=()->seekHint.setVisibility(View.GONE);

    private void next(){
        if(!hasNext())return;savePos();idx++;Models.Episode e=eps.get(idx);url=e.url;
        String base=title.contains(" - ")?title.substring(0,title.lastIndexOf(" - ")):title;
        title=e.title.isEmpty()?base+" - الحلقة "+e.number:e.title;
        releasePlayer(true);startEpisode();
    }

    private boolean inBar(View f){while(f!=null){if(f==topBar)return true;f=f.getParent() instanceof View?(View)f.getParent():null;}return false;}
    private boolean inPlayer(View f){while(f!=null){if(f==view)return true;f=f.getParent() instanceof View?(View)f.getParent():null;}return false;}
    private void focusBar(){
        topBar.setVisibility(View.VISIBLE);view.showController();
        View target=qualityBtn.getVisibility()==View.VISIBLE?qualityBtn:serverBtn;target.requestFocus();
    }
    private void focusControls(){
        view.showController();
        View pp=view.findViewById(androidx.media3.ui.R.id.exo_play_pause);
        if(pp!=null&&pp.getVisibility()==View.VISIBLE)pp.requestFocus();else view.requestFocus();
    }

    /** قائمة الإعدادات: زر القائمة في الريموت أو الضغط المطول على OK */
    private void showOptions(){
        List<String> names=new ArrayList<>();List<Runnable> acts=new ArrayList<>();
        names.add("الجودة: "+qualityBtn.getText());acts.add(this::chooseQuality);
        names.add("التمديد: "+FIT_NAMES[fit]);acts.add(this::cycleFitDialog);
        names.add(serverBtn.getText().toString());acts.add(this::chooseServer);
        if(hasNext()){names.add("الحلقة التالية");acts.add(this::next);}
        new AlertDialog.Builder(this).setTitle("الإعدادات").setItems(names.toArray(new String[0]),(d,w)->acts.get(w).run()).show();
    }
    private void cycleFitDialog(){
        new AlertDialog.Builder(this).setTitle("حجم الصورة").setSingleChoiceItems(FIT_NAMES,fit,(d,w)->{
            fit=w;applyFit();d.dismiss();
        }).show();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int k=e.getKeyCode();
        if(k==KeyEvent.KEYCODE_MENU||k==KeyEvent.KEYCODE_SETTINGS||k==KeyEvent.KEYCODE_INFO||k==KeyEvent.KEYCODE_PROG_RED){
            if(e.getAction()==KeyEvent.ACTION_UP)showOptions();return true;
        }
        boolean ok=k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_NUMPAD_ENTER;
        if(ok&&swallowOk){
            // بقية الضغطة المطوّلة: لا توقف الفيديو ولا تشغّله. ضغطة جديدة تعمل طبيعيًا
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)swallowOk=false;
            else{if(e.getAction()==KeyEvent.ACTION_UP)swallowOk=false;return true;}
        }
        if(ok&&e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()>0&&!inBar(getCurrentFocus())){
            if(e.isLongPress()||e.getRepeatCount()==1){
                View f=getCurrentFocus();if(f!=null){f.setPressed(false);f.cancelLongPress();}
                swallowOk=true;showOptions();
            }
            return true;
        }
        if(e.getAction()==KeyEvent.ACTION_DOWN){
            View f=getCurrentFocus();
            // داخل الشريط العلوي: سهم لتحت يرجع لأزرار التشغيل
            if(inBar(f)){
                if(k==KeyEvent.KEYCODE_DPAD_DOWN){focusControls();return true;}
                if(k==KeyEvent.KEYCODE_BACK){focusControls();return true;}
                return super.dispatchKeyEvent(e);
            }
            // سهم لفوق يوصلك لأزرار الجودة والتمديد والسيرفر
            if(k==KeyEvent.KEYCODE_DPAD_UP){
                if(!view.isControllerFullyVisible()){focusBar();return true;}
                View n=f!=null?f.focusSearch(View.FOCUS_UP):null;
                if(n==null||!inPlayer(n)){focusBar();return true;}
            }
        }
        if(e.getAction()==KeyEvent.ACTION_DOWN&&player!=null&&!view.isControllerFullyVisible()){
            switch(e.getKeyCode()){
                case KeyEvent.KEYCODE_DPAD_RIGHT:case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:seek(STEP);return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:case KeyEvent.KEYCODE_MEDIA_REWIND:seek(-STEP);return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_ENTER:view.showController();return true;
                default:break;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    /** الماوس (ومنها الماوس الهوائي في الرسيفرات): تحريك المؤشر يُظهر أزرار التحكم */
    @Override public boolean dispatchGenericMotionEvent(MotionEvent ev){
        if(ev.isFromSource(InputDevice.SOURCE_CLASS_POINTER)&&ev.getActionMasked()==MotionEvent.ACTION_HOVER_MOVE&&view!=null&&player!=null&&!view.isControllerFullyVisible()){
            topBar.setVisibility(View.VISIBLE);view.showController();
        }
        return super.dispatchGenericMotionEvent(ev);
    }

    private final Runnable saver=new Runnable(){public void run(){savePos();App.ui.postDelayed(this,5000);}};
    private void savePos(){
        if(player==null||!started)return;long p=player.getCurrentPosition(),d=player.getDuration();
        if(d>0&&p>d*0.95)Store.clearPosition(url);else if(p>5000)Store.savePosition(url,p);
    }
    private void releasePlayer(boolean resetGen){
        if(resetGen)gen++;
        if(player!=null){ExoPlayer p=player;player=null;p.release();}
    }

    @Override protected void onResume(){super.onResume();App.ui.post(saver);if(player!=null)player.play();}
    @Override protected void onPause(){super.onPause();App.ui.removeCallbacks(saver);savePos();if(player!=null)player.pause();}
    @Override protected void onDestroy(){super.onDestroy();App.ui.removeCallbacks(hideQ);App.ui.removeCallbacks(hideHint);sniffer.cancel();gen++;releasePlayer(false);}
}
