package com.alameeere.movies;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/** توب سينما: نفس محددات topcinma.js في مستودع y */
public final class TopCinema implements Source {
    private static final String DEF="https://ww.topcinema.cam";
    private volatile String base;
    private static final String[] BLOCKED={"llvpn","ads","pop","blank","d0o0d","updown"};
    public String id(){return "topcinma";}
    public String name(){return "Topcinma";}
    public List<String[]> categories(){return Arrays.asList(
        new String[]{"أحدث الإضافات","/recent/"},new String[]{"أفلام","/movies/"},new String[]{"مسلسلات","/series/"},
        new String[]{"نتفليكس","/netflix-movies/"},new String[]{"أنمي","/category/anime-series/"},new String[]{"الأعلى تقييمًا","/top-rating-imdb/"});}

    private String base(){if(base==null)base=Net.savedBase(id(),DEF);return base;}
    private void setBase(String finalUrl){String o=Net.origin(finalUrl);if(!o.equals(base)){base=o;Net.saveBase(id(),o);}}
    /** إن مات الدومين المحفوظ نرجع للأصلي ونتبع تحويلاته */
    private Net.Page get(String url) throws Exception {
        String b=base();
        try{return Net.get(url,b+"/");}
        catch(Exception e){if(b.equals(DEF)||!url.startsWith(b))throw e;base=DEF;return Net.get(DEF+url.substring(b.length()),DEF+"/");}
    }
    private Document fetch(String url) throws Exception {
        boolean own=url.startsWith(base());
        Net.Page p=get(url);
        if(own)setBase(p.url);
        return Jsoup.parse(p.html,p.url);
    }
    private String abs(String path){return path.startsWith("http")?path:base()+path;}
    private static String img(Element i){if(i==null)return "";for(String a:new String[]{"data-src","data-lazy-src","src"}){String v=i.absUrl(a);if(!v.isEmpty()&&!v.endsWith("cover.jpg"))return v;}return "";}

    private List<Models.Item> parseList(Document d){
        List<Models.Item> l=new ArrayList<>();
        for(Element b:d.select("div.Small--Box:not(.Season)")){
            Element a=b.selectFirst("a.recent--block");if(a==null)a=b.selectFirst("a");if(a==null)continue;
            String u=a.absUrl("href");if(u.isEmpty())continue;
            Element t=b.selectFirst("h3.title");String title=t!=null?t.text().trim():a.attr("title");
            String num=b.select("div.number").text().trim().replaceAll("([^\\d\\s])(\\d)","$1 $2").replaceAll("(\\d)([^\\d\\s])","$1 $2");
            String quality="";for(Element li:b.select("ul.liList li")){String x=li.text().trim();if(!li.hasClass("imdbRating")&&x.matches("(?i).*(\\d+p|web|bluray|hd|cam).*")){quality=x;break;}}
            l.add(new Models.Item(id(),title,u,img(b.selectFirst("div.Poster img")),num,quality));
        }
        return l;
    }
    public List<Models.Item> list(String path,int page) throws Exception {
        String u=abs(path);if(page>1)u=u.replaceAll("/$","")+"/page/"+page+"/";
        return parseList(fetch(u));
    }
    public List<Models.Item> search(String q,int page) throws Exception {
        String u=base()+"/search/?query="+Net.enc(q);
        if(page>1)u=base()+"/search/page/"+page+"/?query="+Net.enc(q);
        return parseList(fetch(u));
    }

    public Models.Details details(String url) throws Exception {
        Document d=fetch(url);Models.Details r=new Models.Details();r.url=url;
        Element h=d.selectFirst("h1.post-title");
        if(h!=null)r.title=h.text().trim();
        else{Element ot=d.selectFirst("meta[property=og:title]");r.title=(ot!=null?ot.attr("content"):d.title()).replaceAll("\\s*-\\s*توب سينما.*$","").trim();}
        Element og=d.selectFirst("meta[property=og:image]");r.image=og!=null?og.absUrl("content"):"";
        Element st=d.selectFirst(".story p");if(st==null)st=d.selectFirst(".story");if(st!=null)r.story=st.text().trim();
        if(r.story.isEmpty()){Element md=d.selectFirst("meta[name=description]");if(md!=null)r.story=md.attr("content").trim();}
        for(Element b:d.select("section.allseasonss div.Small--Box.Season")){
            Element a=b.selectFirst("a");if(a==null)continue;Element t=b.selectFirst("h3.title");
            String su=a.absUrl("href");r.seasons.add(new Models.Season(t!=null?t.text().trim():a.attr("title"),su,su));
        }
        java.util.Collections.reverse(r.seasons);
        if(r.seasons.size()>1&&seasonNo(r.seasons.get(0).title)>seasonNo(r.seasons.get(r.seasons.size()-1).title))java.util.Collections.reverse(r.seasons);
        r.episodes.addAll(parseEpisodes(d));
        r.playable=!url.contains("/series/");
        return r;
    }
    private static final String[] ORD={"الاول","الثاني","الثالث","الرابع","الخامس","السادس","السابع","الثامن","التاسع","العاشر"};
    static int seasonNo(String t){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(\\d+)").matcher(t);if(m.find())return Integer.parseInt(m.group(1));
        String n=t.replace("أ","ا").replace("إ","ا");for(int i=ORD.length-1;i>=0;i--)if(n.contains(ORD[i]))return i+1;return 0;
    }
    private List<Models.Episode> parseEpisodes(Document d){
        List<Models.Episode> l=new ArrayList<>();
        for(Element a:d.select("section.allepcont a")){
            String u=a.absUrl("href");if(u.isEmpty())continue;
            Element t=a.selectFirst(".ep-info h2");String n=a.select(".epnum").text().replaceAll("\\D","");
            l.add(new Models.Episode(t!=null?t.text().trim():a.attr("title"),u,n));
        }
        return l;
    }
    public List<Models.Episode> seasonEpisodes(Models.Season s) throws Exception {return parseEpisodes(fetch(s.url));}

    private static boolean blocked(String u){for(String b:BLOCKED)if(u.contains(b))return true;return false;}
    private static String host(String u){try{String h=new java.net.URI(u).getHost();return h==null?"":h.replaceFirst("^www\\.","");}catch(Exception e){return "";}}

    public List<Models.Server> servers(String url) throws Exception {
        String w=url.endsWith("/watch/")?url:url.replaceAll("/$","")+"/watch/";
        boolean own=w.startsWith(base());
        Net.Page p=get(w);if(own)setBase(p.url);
        final String b=Net.origin(p.url);
        Document d=Jsoup.parse(p.html,p.url);
        List<Models.Server> out=new ArrayList<>();
        java.util.List<Element> items=d.select(".server--item");
        String postId=items.isEmpty()?"":items.get(0).attr("data-id");
        String ajax=b+"/wp-content/themes/movies2023/Ajaxat/Single/Server.php";
        java.util.LinkedHashSet<String> seen=new java.util.LinkedHashSet<>();
        if(!postId.isEmpty()){
            // نطلب كل السيرفرات مع بعض بدل واحد واحد: الانتظار قبل التشغيل يصير بطول أبطأ طلب فقط
            List<java.util.concurrent.Future<String>> jobs=new ArrayList<>();List<Element> its=new ArrayList<>();
            for(int i=0;i<items.size();i++){
                Element it=items.get(i);final String idx=it.attr("data-server");if(i==0||"0".equals(idx))continue;
                its.add(it);
                jobs.add(Net.io.submit(()->{
                    Net.Page sp=Net.postForm(ajax,p.url,"id",postId,"i",idx);
                    Element f=Jsoup.parse(sp.html,b).selectFirst("iframe");return f!=null?f.absUrl("src"):"";
                }));
            }
            for(int i=0;i<jobs.size();i++){
                String src="";try{src=jobs.get(i).get(20,java.util.concurrent.TimeUnit.SECONDS);}catch(Exception e){jobs.get(i).cancel(true);}
                if(src.startsWith("http")&&!blocked(src)&&seen.add(src)){String nm=its.get(i).text().trim();out.add(new Models.Server(nm.isEmpty()?host(src):nm,src,b+"/"));}
            }
        }
        Element f=d.selectFirst(".player--iframe iframe");if(f==null)f=d.selectFirst("iframe");
        String first=f!=null?f.absUrl("src"):"";
        // سيرفر الموقع الافتراضي جاهز بدون طلب إضافي: نضعه أولًا
        if(first.startsWith("http")&&!blocked(first)&&seen.add(first)){String nm=items.isEmpty()?"":items.get(0).text().trim();out.add(0,new Models.Server(nm.isEmpty()?host(first):nm,first,b+"/"));}
        return out;
    }
}
