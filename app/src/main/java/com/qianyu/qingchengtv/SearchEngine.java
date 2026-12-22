package com.qianyu.qingchengtv;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;

/**
 * 搜索源定义：百度、必应、360。
 */
public enum SearchEngine {
    BAIDU("baidu", "百度", "https://www.baidu.com/s?wd=%s"),
    BING("bing", "必应", "https://cn.bing.com/search?q=%s"),
    SO("so", "360", "https://www.so.com/s?q=%s");

    public final String id;
    public final String label;
    private final String searchTemplate;

    SearchEngine(String id, String label, String searchTemplate) {
        this.id = id;
        this.label = label;
        this.searchTemplate = searchTemplate;
    }

    /** 生成搜索地址（关键词按 UTF-8 编码，空格转为 %20） */
    public String searchUrl(String query) {
        return String.format(Locale.ROOT, searchTemplate, encodeQuery(query));
    }

    /** 严格按 id 查找，找不到返回 null（用于遥控指令校验，避免未知来源被悄悄切回百度） */
    public static SearchEngine find(String id) {
        if (id != null) {
            for (SearchEngine e : values()) {
                if (e.id.equals(id)) return e;
            }
        }
        return null;
    }

    public static SearchEngine fromId(String id) {
        SearchEngine e = find(id);
        return e != null ? e : BAIDU;
    }

    public static SearchEngine next(SearchEngine current) {
        SearchEngine[] all = values();
        return all[(current.ordinal() + 1) % all.length];
    }

    public static String encodeQuery(String q) {
        try {
            return URLEncoder.encode(q == null ? "" : q, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return q == null ? "" : q;
        }
    }
}