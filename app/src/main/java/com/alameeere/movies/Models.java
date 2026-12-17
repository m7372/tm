package com.alameeere.movies;

import java.util.ArrayList;
import java.util.List;

/** نماذج البيانات المشتركة (جافا خالصة، بدون أندرويد) */
public final class Models {
    private Models(){}

    public static final class Item {
        public String title="", url="", image="", meta="", badge="", source="";
        public Item(){}
        public Item(String source,String title,String url,String image,String meta,String badge){this.source=source;this.title=title;this.url=url;this.image=image;this.meta=meta;this.badge=badge;}
    }
    public static final class Season {
        public String title="", url="", key="";
        public Season(String title,String url,String key){this.title=title;this.url=url;this.key=key;}
    }
    public static final class Episode {
        public String title="", url="", number="";
        public Episode(String title,String url,String number){this.title=title;this.url=url;this.number=number;}
    }
    public static final class Details {
        public String title="", url="", image="", story="";
        public boolean playable;
        public final List<Season> seasons=new ArrayList<>();
        public final List<Episode> episodes=new ArrayList<>();
        /** لاروزا: حلقات كل موسم حسب مفتاحه */
        public final java.util.LinkedHashMap<String,List<Episode>> episodesBySeason=new java.util.LinkedHashMap<>();
    }
    public static final class Server {
        public String name="", url="", referer="";
        public Server(String name,String url,String referer){this.name=name;this.url=url;this.referer=referer;}
    }
    /** رابط فيديو مباشر جاهز للمشغل */
    public static final class Stream {
        public String url="", referer="", ua=Net.UA;
        public Stream(String url,String referer){this.url=url;this.referer=referer;}
        public boolean isHls(){return url.contains(".m3u8")||url.contains("/hls");}
    }
}
