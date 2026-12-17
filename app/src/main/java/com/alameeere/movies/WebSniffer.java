package com.alameeere.movies;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * للسيرفرات التي تخفي رابط الفيديو داخل سكربتات معقدة: نفتحها في متصفح مخفي
 * بلا نوافذ منبثقة ونحجب الإعلانات، ونلتقط رابط m3u8/mp4 لحظة طلبه، ثم يتولى المشغل التشغيل.
 */
public final class WebSniffer {
    public interface Cb{void found(Models.Stream s);void failed();}
    private static final String[] ADS={"doubleclick","googlesyndication","adservice","popads","popcash","propeller","adsterra","onclick","exoclick","juicyads","hilltop","adcash","trafficjunky","clickadu","a-ads","mgid","taboola","outbrain","histats","pushame","notix","monetag"};
    private final Activity act;private WebView web;private boolean done;private Cb cb;

    public WebSniffer(Activity a){act=a;}

    @SuppressLint("SetJavaScriptEnabled")
    public void start(Models.Server s,Cb callback){
        stop();done=false;cb=callback;
        web=new WebView(act);
        WebSettings ws=web.getSettings();ws.setJavaScriptEnabled(true);ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);ws.setSupportMultipleWindows(false);ws.setJavaScriptCanOpenWindowsAutomatically(false);
        ws.setUserAgentString(Net.UA);ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,true);
        final WebView me=web;
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                String u=r.getUrl().toString();String low=u.toLowerCase();
                for(String a:ADS)if(low.contains(a))return new WebResourceResponse("text/plain","utf-8",new ByteArrayInputStream(new byte[0]));
                if((low.contains(".m3u8")||low.contains(".mp4"))&&!low.contains(".js")&&!low.contains("thumb")&&!low.contains("preview")){
                    Map<String,String> h=r.getRequestHeaders();
                    String ref=h!=null&&h.get("Referer")!=null?h.get("Referer"):Net.origin(s.url)+"/";
                    Models.Stream st=new Models.Stream(u,ref);
                    App.ui.post(()->finish(st));
                }
                return null;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                // لا ننتقل لصفحات إعلانية: نبقى في صفحة السيرفر
                return true;
            }
            @Override public void onPageFinished(WebView v,String url){
                // نضغط زر التشغيل تلقائيًا لبدء طلب الفيديو
                String js="(function(){try{var v=document.querySelector('video');if(v){v.muted=true;var p=v.play();if(p&&p.catch)p.catch(function(){});}"
                    +"var b=document.querySelectorAll('.vjs-big-play-button,.jw-icon-display,.plyr__control--overlaid,#play,.play-button,button[aria-label*=Play],.fp-play,.start-button');"
                    +"for(var i=0;i<b.length;i++){try{b[i].click();}catch(e){}}"
                    +"if(window.jwplayer){try{jwplayer().play();}catch(e){}}}catch(e){}})()";
                v.evaluateJavascript(js,null);
                App.ui.postDelayed(()->{if(!done&&web==me)me.evaluateJavascript(js,null);},2500);
            }
        });
        ViewGroup root=act.findViewById(android.R.id.content);
        root.addView(web,new FrameLayout.LayoutParams(2,2));
        web.setAlpha(0f);
        HashMap<String,String> h=new HashMap<>();if(!s.referer.isEmpty())h.put("Referer",s.referer);
        web.loadUrl(s.url,h);
        App.ui.postDelayed(timeout,20000);
    }
    private final Runnable timeout=()->{if(!done){done=true;Cb c=cb;stop();if(c!=null)c.failed();}};
    private void finish(Models.Stream s){if(done)return;done=true;Cb c=cb;stop();if(c!=null)c.found(s);}
    public void stop(){
        App.ui.removeCallbacks(timeout);
        if(web!=null){WebView w=web;web=null;try{w.stopLoading();((ViewGroup)w.getParent()).removeView(w);w.destroy();}catch(Exception ignored){}}
    }
    public void cancel(){done=true;cb=null;stop();}
}
