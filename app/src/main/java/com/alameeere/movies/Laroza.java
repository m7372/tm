package com.alameeere.movies;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/** لاروزا: نفس محددات laroza_api.js في مستودع y */
public final class Laroza implements Source {
    private static final String DEF="https://w.laroza.now";
    private volatile String base;
    private static final String[] BLOCKED={"llvpn","ads","pop","blank","d0o0d","updown.icu"};
    public String id(){return "laroza";}
    public String name(){return "لاروزا";}
    public List<String[]> categories(){return Arrays.asList(
        new String[]{"أحدث الحلقات","/newvideos.php"},new String[]{"أفلام عربي","/category.php?cat=arabic-movies35"},
        new String[]{"مسلسلات عربية","/category.php?cat=arabic-series46"},new String[]{"مسلسلات تركية","/category.php?cat=turkish-3isk-seriess48"},
        new String[]{"أفلام أجنبية","/category.php?cat=all_movies_13"},new String[]{"مسلسلات أجنبية","/category.php?cat=english-series10"},
        new String[]{"أفلام هندية","/category.php?cat=indian-movies9"},new String[]{"برامج","/category.php?cat=tv-programs12"});}

    private String base(){if(base==null)base=Net.savedBase(id(),DEF);return base;}
    private Document fetch(String url) throws Exception {
        String b=base();Net.Page p;
        try{p=Net.get(url,b+"/");}
        catch(Exception e){if(b.equals(DEF)||!url.startsWith(b))throw e;base=DEF;url=DEF+url.substring(b.length());p=Net.get(url,DEF+"/");}
        if(!url.contains("/embed")&&!url.contains("watch")){String o=Net.origin(p.url);if(!o.equals(base)){base=o;Net.saveBase(id(),o);}}
        return Jsoup.parse(p.html,p.url);
    }
    static String play(String u){return u.replace("/video.php?vid=","/play.php?vid=");}
    private static String img(Element i){if(i==null)return "";for(String a:new String[]{"data-original-thumbnail","data-echo","data-src","src"}){String v=i.absUrl(a);if(!v.isEmpty()&&!v.contains("blank"))return v;}return "";}

    private List<Models.Item> parseList(Document d){
        List<Models.Item> l=new ArrayList<>();
        for(Element b:d.select("li.col-xs-6.col-sm-4.col-md-3")){
            Element a=b.selectFirst("a");if(a==null)continue;String u=a.absUrl("href");if(u.isEmpty())continue;
            Element t=b.selectFirst(".caption h3 a");String title=t!=null?t.text().trim():a.attr("title");
            l.add(new Models.Item(id(),title,play(u),img(b.selectFirst("img")),b.select(".pm-label-duration").text().trim(),b.select(".pm-video-labels .hot").text().trim()));
        }
        return l;
    }
    public List<Models.Item> list(String path,int page) throws Exception {
        String u=base()+path;if(page>1)u+=(u.contains("?")?"&":"?")+"page="+page;
        if(path.startsWith("/newvideos")&&page>1)u=base()+"/newvideos.php?page="+page;
        return parseList(fetch(u));
    }
    public List<Models.Item> search(String q,int page) throws Exception {
        return parseList(fetch(base()+"/search.php?keywords="+Net.enc(q)+(page>1?"&page="+page:"")));
    }

    public Models.Details details(String url) throws Exception {
        Document d=fetch(play(url));Models.Details r=new Models.Details();r.url=url;
        Element h=d.selectFirst("h1");r.title=h!=null?h.text().trim():d.title();
        Element og=d.selectFirst("meta[property=og:image]");r.image=og!=null?og.absUrl("content"):"";
        Element md=d.selectFirst("meta[name=description]");if(md!=null)r.story=md.attr("content").trim();
        if(r.story.equals(r.title))r.story="";
        for(Element li:d.select("div.SeasonsBoxUL ul li")){
            String k=li.attr("data-serie");String t=li.ownText().trim();if(t.isEmpty())t=li.text().replaceAll("\\s+"," ").trim();
            r.seasons.add(new Models.Season(t.isEmpty()?"الموسم "+k:t,url,k));
        }
        for(Element c:d.select("div.SeasonsEpisodes")){
            List<Models.Episode> l=new ArrayList<>();
            for(Element a:c.select("a")){String u=a.absUrl("href");if(u.isEmpty())continue;l.add(new Models.Episode(a.attr("title"),play(u),a.select("em").text().trim()));}
            r.episodesBySeason.put(c.attr("data-serie"),l);
        }
        if(r.seasons.size()<=1){r.seasons.clear();List<Models.Episode> all=new ArrayList<>();for(List<Models.Episode> l:r.episodesBySeason.values())all.addAll(l);r.episodes.addAll(all);r.episodesBySeason.clear();}
        else for(List<Models.Episode> l:r.episodesBySeason.values())for(Models.Episode e:l)if(e.url.equals(play(url))){r.episodes.addAll(l);break;}
        r.playable=true;
        return r;
    }
    public List<Models.Episode> seasonEpisodes(Models.Season s) throws Exception {
        Models.Details d=details(s.url);
        List<Models.Episode> l=d.episodesBySeason.get(s.key);return l!=null?l:d.episodes;
    }
    public List<Models.Server> servers(String url) throws Exception {
        Document d=fetch(play(url));List<Models.Server> out=new ArrayList<>();java.util.HashSet<String> seen=new java.util.HashSet<>();
        for(Element li:d.select("ul.WatchList li")){
            String src=li.absUrl("data-embed-url");if(!src.startsWith("http"))continue;boolean bad=false;for(String b:BLOCKED)if(src.contains(b))bad=true;
            if(bad||!seen.add(src))continue;
            String nm=li.text().trim();String h="";try{h=new java.net.URI(src).getHost().replaceFirst("^www\\.","");}catch(Exception ignored){}
            out.add(new Models.Server((nm.isEmpty()?"سيرفر":nm)+(h.isEmpty()?"":" · "+h.split("\\.")[0]),src,base()+"/"));
        }
        if(out.isEmpty()){Element f=d.selectFirst("iframe");if(f!=null&&f.absUrl("src").startsWith("http"))out.add(new Models.Server("سيرفر 1",f.absUrl("src"),base()+"/"));}
        return out;
    }
}
