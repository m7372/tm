package com.alameeere.movies;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * طبقة البيانات: تعرض المحفوظ فورًا (حتى 48 ساعة) ثم تحدّثه من الموقع في الخلفية،
 * فالتصفح سلس حتى مع إنترنت بطيء.
 */
public final class Repo {
    private Repo(){}
    public static final Source TOP=new TopCinema(), LAROZA=new Laroza();
    public static Source byId(String id){return "laroza".equals(id)?LAROZA:TOP;}

    public interface Cb<T>{void ok(T data,boolean fromCache);void fail(Exception e);}
    private interface Job<T>{T run() throws Exception;}
    private interface Dec<T>{T from(String s);}
    private interface Enc<T>{String to(T v);}
    private interface Empty<T>{boolean is(T v);}
    private static final long FRESH=15*60_000L; // بعد 15 دقيقة نحدّث القوائم من الموقع

    private static <T> void load(String key,long fresh,Job<T> job,Dec<T> dec,Enc<T> enc,Cb<T> cb,Empty<T> empty){
        App.pool.execute(()->{
            Store.Hit h=Store.get(key);T cached=null;
            if(h!=null){T c=dec.from(h.data);if(!empty.is(c)){cached=c;App.ui.post(()->cb.ok(c,true));}}
            if(cached!=null&&h.age<fresh)return;
            try{
                T v=job.run();String ev=enc.to(v);
                if(!empty.is(v))Store.put(key,ev);
                if(cached==null||!ev.equals(h.data))App.ui.post(()->cb.ok(v,false));
            }catch(Exception e){if(cached==null)App.ui.post(()->cb.fail(e));}
        });
    }

    public static void list(Source s,String cat,int page,Cb<List<Models.Item>> cb){
        load("list|"+s.id()+"|"+cat+"|"+page,FRESH,()->s.list(cat,page),Store::items,Store::items,cb,List::isEmpty);
    }
    public static void search(Source s,String q,int page,Cb<List<Models.Item>> cb){
        load("search|"+s.id()+"|"+q.trim().toLowerCase()+"|"+page,60*60_000L,()->s.search(q.trim(),page),Store::items,Store::items,cb,List::isEmpty);
    }
    public static void details(Source s,String url,Cb<Models.Details> cb){
        load("details|"+url,30*60_000L,()->s.details(url),Store::details,Store::details,cb,d->d.title.isEmpty()&&d.episodes.isEmpty()&&d.seasons.isEmpty());
    }
    public static void season(Source s,Models.Season season,Cb<List<Models.Episode>> cb){
        load("season|"+season.url+"|"+season.key,30*60_000L,()->s.seasonEpisodes(season),Store::epsStr,Store::epsStr,cb,List::isEmpty);
    }

    /** السيرفرات تُحفظ 48 ساعة؛ fresh=true يتجاوز المحفوظ */
    public static List<Models.Server> serversBlocking(Source s,String url,boolean fresh) throws Exception {
        String key="servers|"+url;
        if(!fresh){Store.Hit h=Store.get(key);if(h!=null){List<Models.Server> l=Store.servers(h.data);if(!l.isEmpty())return l;}}
        List<Models.Server> l=s.servers(url);
        if(!l.isEmpty())Store.put(key,Store.servers(l));
        return l;
    }

    /** روابط البث المستخرجة تنتهي صلاحيتها، فنحفظها 3 ساعات فقط في الذاكرة */
    private static final ConcurrentHashMap<String,Object[]> streams=new ConcurrentHashMap<>();
    public static Models.Stream cachedStream(String server){Object[] o=streams.get(server);if(o==null)return null;if(System.currentTimeMillis()-(Long)o[1]>3*3600_000L){streams.remove(server);return null;}return (Models.Stream)o[0];}
    public static void rememberStream(String server,Models.Stream s){streams.put(server,new Object[]{s,System.currentTimeMillis()});}
    public static void forgetStream(String server){streams.remove(server);}
}
