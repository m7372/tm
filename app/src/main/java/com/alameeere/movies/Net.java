package com.alameeere.movies;

import java.util.concurrent.TimeUnit;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/** طلبات الشبكة: تتبع التحويلات، وتعيد الرابط النهائي (الدومين يتغير كثيرًا) */
public final class Net {
    private Net(){}
    public static final String UA="Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36";
    public static volatile OkHttpClient client=new OkHttpClient.Builder().connectTimeout(15,TimeUnit.SECONDS).readTimeout(25,TimeUnit.SECONDS)
        .followRedirects(true).followSslRedirects(true).retryOnConnectionFailure(true).build();

    /** طلبات متوازية داخل عملية واحدة (مثل جلب كل السيرفرات مرة وحدة) — منفصلة عن App.pool حتى لا تتعطل */
    public static final java.util.concurrent.ExecutorService io=java.util.concurrent.Executors.newFixedThreadPool(6);

    /** الدومين الأخير الذي وصلنا له بعد التحويلات، محفوظ حتى لا نمر بالتحويلات كل مرة */
    static String savedBase(String id,String def){try{return Store.prefs().getString("base_"+id,def);}catch(Exception e){return def;}}
    static void saveBase(String id,String b){try{if(b!=null&&b.startsWith("http"))Store.prefs().edit().putString("base_"+id,b).apply();}catch(Exception ignored){}}

    public static final class Page { public final String url,html;public final int code; Page(String u,String h,int c){url=u;html=h;code=c;} }

    public static Page get(String url,String referer) throws Exception {
        Request.Builder b=new Request.Builder().url(url).header("User-Agent",UA).header("Accept-Language","ar,en;q=0.8");
        if(referer!=null&&!referer.isEmpty())b.header("Referer",referer);
        try(Response r=client.newCall(b.build()).execute()){
            if(r.code()>=400&&r.code()!=404)throw new Exception("HTTP "+r.code());
            return new Page(r.request().url().toString(),r.body()!=null?r.body().string():"",r.code());
        }
    }
    public static Page postForm(String url,String referer,String... kv) throws Exception {
        FormBody.Builder f=new FormBody.Builder();for(int i=0;i+1<kv.length;i+=2)f.add(kv[i],kv[i+1]);
        Request rq=new Request.Builder().url(url).post(f.build()).header("User-Agent",UA).header("X-Requested-With","XMLHttpRequest")
            .header("Referer",referer).header("Origin",origin(referer)).build();
        try(Response r=client.newCall(rq).execute()){
            if(!r.isSuccessful())throw new Exception("HTTP "+r.code());
            return new Page(r.request().url().toString(),r.body()!=null?r.body().string():"",r.code());
        }
    }
    public static String origin(String u){
        try{java.net.URI x=new java.net.URI(u);return x.getScheme()+"://"+x.getHost()+(x.getPort()>0?":"+x.getPort():"");}catch(Exception e){int i=u.indexOf('/',8);return i>0?u.substring(0,i):u;}
    }
    public static String enc(String s){try{return java.net.URLEncoder.encode(s,"UTF-8");}catch(Exception e){return s;}}
}
