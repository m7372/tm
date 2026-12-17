package com.alameeere.movies;

import java.util.List;

/** مصدر محتوى (توب سينما أو لاروزا) */
public interface Source {
    String id();
    String name();
    /** الأقسام: [الاسم، المسار] */
    List<String[]> categories();
    List<Models.Item> list(String categoryPath,int page) throws Exception;
    List<Models.Item> search(String query,int page) throws Exception;
    Models.Details details(String url) throws Exception;
    List<Models.Episode> seasonEpisodes(Models.Season s) throws Exception;
    List<Models.Server> servers(String url) throws Exception;
}
