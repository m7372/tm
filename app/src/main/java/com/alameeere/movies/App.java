package com.alameeere.movies;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import androidx.media3.database.StandaloneDatabaseProvider;
import androidx.media3.datasource.cache.CacheSpan;
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;
import java.io.File;
import java.io.InputStream;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import okhttp3.OkHttpClient;

@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
public class App extends Application {
    /** مدة الذاكرة المؤقتة: 48 ساعة */
    public static final long TTL=48L*3600_000L;
    public static final ExecutorService pool=Executors.newFixedThreadPool(6);
    public static final Handler ui=new Handler(Looper.getMainLooper());
    public static App self;
    private static SimpleCache videoCache;

    @Override public void onCreate(){
        super.onCreate();self=this;
        setupTls();
        Store.init(this);
        pool.execute(()->{Store.prune();pruneVideoCache();});
    }

    /** أندرويد 6 لا يعرف شهادات Let's Encrypt الحديثة: نضيفها لكل اتصالات التطبيق */
    private void setupTls(){
        try{
            TrustManagerFactory sys=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());sys.init((KeyStore)null);
            final X509TrustManager sysTm=(X509TrustManager)sys.getTrustManagers()[0];
            KeyStore ks=KeyStore.getInstance(KeyStore.getDefaultType());ks.load(null,null);
            CertificateFactory cf=CertificateFactory.getInstance("X.509");
            int[] raws={R.raw.isrg_x1,R.raw.isrg_x2};
            for(int i=0;i<raws.length;i++){try(InputStream in=getResources().openRawResource(raws[i])){ks.setCertificateEntry("isrg"+i,cf.generateCertificate(in));}}
            TrustManagerFactory extra=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());extra.init(ks);
            final X509TrustManager extraTm=(X509TrustManager)extra.getTrustManagers()[0];
            X509TrustManager trust=new X509TrustManager(){
                public void checkClientTrusted(X509Certificate[] c,String a)throws java.security.cert.CertificateException{sysTm.checkClientTrusted(c,a);}
                public void checkServerTrusted(X509Certificate[] c,String a)throws java.security.cert.CertificateException{
                    try{sysTm.checkServerTrusted(c,a);}catch(java.security.cert.CertificateException e){extraTm.checkServerTrusted(c,a);}
                }
                public X509Certificate[] getAcceptedIssuers(){ArrayList<X509Certificate> l=new ArrayList<>(Arrays.asList(sysTm.getAcceptedIssuers()));l.addAll(Arrays.asList(extraTm.getAcceptedIssuers()));return l.toArray(new X509Certificate[0]);}
            };
            SSLContext ssl=SSLContext.getInstance("TLS");ssl.init(null,new TrustManager[]{trust},null);
            HttpsURLConnection.setDefaultSSLSocketFactory(ssl.getSocketFactory());
            Net.client=new OkHttpClient.Builder().sslSocketFactory(ssl.getSocketFactory(),trust)
                .connectTimeout(15,TimeUnit.SECONDS).readTimeout(25,TimeUnit.SECONDS)
                .followRedirects(true).followSslRedirects(true).retryOnConnectionFailure(true).build();
        }catch(Exception ignored){}
    }

    /** ذاكرة الفيديو: تحفظ ما شاهدته لمدة 48 ساعة، فالرجوع للخلف والإعادة فوريان.
     *  حجمها حسب المساحة الفارغة: خُمسها، بين 64MB و700MB، حتى لا تمتلئ ذاكرة الرسيفرات الصغيرة */
    public static synchronized SimpleCache videoCache(){
        if(videoCache==null){
            File dir=new File(self.getCacheDir(),"video");dir.mkdirs();
            long free=0;try{free=self.getCacheDir().getUsableSpace();}catch(Exception ignored){}
            long max=Math.max(64L<<20,Math.min(700L<<20,free/5));
            videoCache=new SimpleCache(dir,new LeastRecentlyUsedCacheEvictor(max),new StandaloneDatabaseProvider(self));
        }
        return videoCache;
    }
    /** جهاز ضعيف: ذاكرة 1.5GB أو أقل، أو مصنّف من النظام كجهاز منخفض الذاكرة */
    private static Boolean weak;
    public static boolean weakDevice(){
        if(weak==null){
            boolean w=false;
            try{
                android.app.ActivityManager am=(android.app.ActivityManager)self.getSystemService(ACTIVITY_SERVICE);
                android.app.ActivityManager.MemoryInfo mi=new android.app.ActivityManager.MemoryInfo();am.getMemoryInfo(mi);
                w=am.isLowRamDevice()||mi.totalMem<=1536L*1024*1024||am.getMemoryClass()<=128;
            }catch(Exception ignored){}
            weak=w;
        }
        return weak;
    }
    static void pruneVideoCache(){
        try{
            SimpleCache c=videoCache();long old=System.currentTimeMillis()-TTL;
            for(String k:new ArrayList<>(c.getKeys()))for(CacheSpan s:new ArrayList<>(c.getCachedSpans(k)))if(s.lastTouchTimestamp<old)try{c.removeSpan(s);}catch(Exception ignored){}
        }catch(Throwable ignored){}
    }
    static void clearAll(){
        Store.clear();
        try{SimpleCache c=videoCache();for(String k:new ArrayList<>(c.getKeys()))c.removeResource(k);}catch(Throwable ignored){}
    }
}
