package com.alameeere.movies;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** يستخرج رابط m3u8/mp4 المباشر من صفحة السيرفر (يفك سكربتات eval(p,a,c,k,e,d) المضغوطة) */
public final class Extractor {
    private Extractor(){}
    private static final Pattern PACKED=Pattern.compile("eval\\(function\\(p,a,c,k,e,[dr]\\).*?\\.split\\('\\|'\\)",Pattern.DOTALL);
    private static final Pattern ARGS=Pattern.compile("\\}\\('(.*)',\\s*(\\d+),\\s*(\\d+),\\s*'(.*?)'\\.split\\('\\|'\\)",Pattern.DOTALL);
    private static final Pattern WORD=Pattern.compile("\\b\\w+\\b");
    private static final Pattern MEDIA=Pattern.compile("https?://[^\"'\\s<>\\\\]+?\\.(?:m3u8|mp4)(?:\\?[^\"'\\s<>\\\\]*)?");
    private static final Pattern REL=Pattern.compile("[\"'](/[^\"'\\s<>]+?\\.m3u8(?:\\?[^\"'\\s<>]*)?)[\"']");
    private static final String DIGITS="0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    static String unpack(String packed){
        Matcher m=ARGS.matcher(packed);if(!m.find())return null;
        String p=m.group(1).replace("\\'","'");int a=Integer.parseInt(m.group(2));int c=Integer.parseInt(m.group(3));String[] k=m.group(4).split("\\|",-1);
        StringBuffer sb=new StringBuffer();Matcher w=WORD.matcher(p);
        while(w.find()){String word=w.group();int n=decode(word,a);String rep=(n>=0&&n<k.length&&n<c&&!k[n].isEmpty())?k[n]:word;w.appendReplacement(sb,Matcher.quoteReplacement(rep));}
        w.appendTail(sb);return sb.toString();
    }
    private static int decode(String s,int base){int n=0;for(char ch:s.toCharArray()){int d=DIGITS.indexOf(ch);if(d<0||d>=base)return -1;n=n*base+d;if(n<0)return -1;}return n;}
    static String clean(String s){return s.replace("\\/","/").replace("\\u0026","&").replace("&amp;","&");}

    static String findMedia(String body,String origin){
        String b=clean(body);Matcher m=MEDIA.matcher(b);String mp4=null;
        while(m.find()){String u=m.group();String low=u.toLowerCase();
            if(low.contains("thumb")||low.contains("preview")||low.contains("sprite")||low.contains("/ads"))continue;
            if(low.contains(".m3u8"))return u;if(mp4==null)mp4=u;}
        if(mp4!=null)return mp4;
        Matcher r=REL.matcher(b);if(r.find()&&origin!=null)return origin+r.group(1);
        return null;
    }

    public static Models.Stream extract(Models.Server s) throws Exception {
        Net.Page p=Net.get(s.url,s.referer);String html=p.html;
        List<String> bodies=new ArrayList<>();Matcher m=PACKED.matcher(html);
        while(m.find()){int end=Math.min(html.length(),m.end()+400);try{String u=unpack(html.substring(m.start(),end));if(u!=null)bodies.add(u);}catch(Exception ignored){}}
        bodies.add(html);
        String origin=Net.origin(p.url);
        for(String b:bodies){String u=findMedia(b,origin);if(u!=null)return new Models.Stream(u,origin+"/");}
        return null;
    }
}
