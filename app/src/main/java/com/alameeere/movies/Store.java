package com.alameeere.movies;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** ذاكرة البيانات على الجهاز: القوائم والتفاصيل والسيرفرات تبقى 48 ساعة */
public final class Store {
    private Store(){}
    private static File dir;private static SharedPreferences prefs;

    static void init(Context c){dir=new File(c.getCacheDir(),"data");dir.mkdirs();prefs=c.getSharedPreferences("store",Context.MODE_PRIVATE);}
    public static SharedPreferences prefs(){return prefs;}

    static String md5(String s){
        try{byte[] b=MessageDigest.getInstance("MD5").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder sb=new StringBuilder();for(byte x:b)sb.append(String.format("%02x",x));return sb.toString();}catch(Exception e){return String.valueOf(s.hashCode());}
    }

    public static final class Hit { public final String data;public final long age; Hit(String d,long a){data=d;age=a;} }

    /** يرجع البيانات إن كان عمرها أقل من 48 ساعة */
    public static Hit get(String key){
        File f=new File(dir,md5(key));
        if(!f.exists())return null;
        long age=System.currentTimeMillis()-f.lastModified();
        if(age>App.TTL){f.delete();return null;}
        try(FileInputStream in=new FileInputStream(f)){byte[] b=new byte[(int)f.length()];int off=0,n;while(off<b.length&&(n=in.read(b,off,b.length-off))>0)off+=n;return new Hit(new String(b,0,off,StandardCharsets.UTF_8),age);}catch(Exception e){return null;}
    }
    public static void put(String key,String data){
        try(FileOutputStream out=new FileOutputStream(new File(dir,md5(key)))){out.write(data.getBytes(StandardCharsets.UTF_8));}catch(Exception ignored){}
    }
    static void prune(){File[] fs=dir.listFiles();if(fs==null)return;long now=System.currentTimeMillis();for(File f:fs)if(now-f.lastModified()>App.TTL)f.delete();}
    static void clear(){File[] fs=dir.listFiles();if(fs!=null)for(File f:fs)f.delete();}

    // ---------- تحويل JSON ----------
    static JSONObject j(Models.Item i){JSONObject o=new JSONObject();try{o.put("t",i.title).put("u",i.url).put("i",i.image).put("m",i.meta).put("b",i.badge).put("s",i.source);}catch(Exception ignored){}return o;}
    static Models.Item item(JSONObject o){return new Models.Item(o.optString("s"),o.optString("t"),o.optString("u"),o.optString("i"),o.optString("m"),o.optString("b"));}
    static String items(List<Models.Item> l){JSONArray a=new JSONArray();for(Models.Item i:l)a.put(j(i));return a.toString();}
    static List<Models.Item> items(String s){List<Models.Item> l=new ArrayList<>();try{JSONArray a=new JSONArray(s);for(int i=0;i<a.length();i++)l.add(item(a.getJSONObject(i)));}catch(Exception ignored){}return l;}

    static JSONArray eps(List<Models.Episode> l){JSONArray a=new JSONArray();for(Models.Episode e:l){JSONObject o=new JSONObject();try{o.put("t",e.title).put("u",e.url).put("n",e.number);}catch(Exception ignored){}a.put(o);}return a;}
    static List<Models.Episode> eps(JSONArray a){List<Models.Episode> l=new ArrayList<>();if(a!=null)for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)l.add(new Models.Episode(o.optString("t"),o.optString("u"),o.optString("n")));}return l;}
    static String epsStr(List<Models.Episode> l){return eps(l).toString();}
    static List<Models.Episode> epsStr(String s){try{return eps(new JSONArray(s));}catch(Exception e){return new ArrayList<>();}}

    static String details(Models.Details d){
        JSONObject o=new JSONObject();
        try{
            o.put("t",d.title).put("u",d.url).put("i",d.image).put("st",d.story).put("p",d.playable).put("e",eps(d.episodes));
            JSONArray ss=new JSONArray();for(Models.Season s:d.seasons)ss.put(new JSONObject().put("t",s.title).put("u",s.url).put("k",s.key));o.put("s",ss);
            JSONObject bs=new JSONObject();for(Map.Entry<String,List<Models.Episode>> e:d.episodesBySeason.entrySet())bs.put(e.getKey(),eps(e.getValue()));o.put("bs",bs);
        }catch(Exception ignored){}
        return o.toString();
    }
    static Models.Details details(String s){
        Models.Details d=new Models.Details();
        try{
            JSONObject o=new JSONObject(s);d.title=o.optString("t");d.url=o.optString("u");d.image=o.optString("i");d.story=o.optString("st");d.playable=o.optBoolean("p");
            d.episodes.addAll(eps(o.optJSONArray("e")));
            JSONArray ss=o.optJSONArray("s");if(ss!=null)for(int i=0;i<ss.length();i++){JSONObject x=ss.getJSONObject(i);d.seasons.add(new Models.Season(x.optString("t"),x.optString("u"),x.optString("k")));}
            JSONObject bs=o.optJSONObject("bs");if(bs!=null){java.util.Iterator<String> it=bs.keys();while(it.hasNext()){String k=it.next();d.episodesBySeason.put(k,eps(bs.optJSONArray(k)));}}
        }catch(Exception ignored){}
        return d;
    }
    static String servers(List<Models.Server> l){JSONArray a=new JSONArray();for(Models.Server s:l){try{a.put(new JSONObject().put("n",s.name).put("u",s.url).put("r",s.referer));}catch(Exception ignored){}}return a.toString();}
    static List<Models.Server> servers(String s){List<Models.Server> l=new ArrayList<>();try{JSONArray a=new JSONArray(s);for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);l.add(new Models.Server(o.optString("n"),o.optString("u"),o.optString("r")));}}catch(Exception ignored){}return l;}

    // ---------- المفضلة ----------
    public static List<Models.Item> favorites(){return items(prefs.getString("favs","[]"));}
    public static boolean isFav(String url){for(Models.Item i:favorites())if(i.url.equals(url))return true;return false;}
    public static boolean toggleFav(Models.Item it){
        List<Models.Item> l=favorites();boolean removed=false;
        for(int i=0;i<l.size();i++)if(l.get(i).url.equals(it.url)){l.remove(i);removed=true;break;}
        if(!removed)l.add(0,it);
        prefs.edit().putString("favs",items(l)).apply();return !removed;
    }

    // ---------- موضع المشاهدة ----------
    public static long position(String url){return prefs.getLong("pos_"+md5(url),0);}
    public static void savePosition(String url,long p){prefs.edit().putLong("pos_"+md5(url),p).apply();}
    public static void clearPosition(String url){prefs.edit().remove("pos_"+md5(url)).apply();}
}
