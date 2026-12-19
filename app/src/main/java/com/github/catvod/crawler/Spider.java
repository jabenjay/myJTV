package com.github.catvod.crawler;

import android.content.Context;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.Dns;
import okhttp3.OkHttpClient;

public abstract class Spider {
    private static volatile OkHttpClient defaultClient;

    public static Dns safeDns() {
        return Dns.SYSTEM;
    }

    public static OkHttpClient client() {
        OkHttpClient c = defaultClient;
        if (c == null) {
            synchronized (Spider.class) {
                c = defaultClient;
                if (c == null) {
                    c = new OkHttpClient.Builder()
                            .dns(safeDns())
                            .connectTimeout(15, TimeUnit.SECONDS)
                            .readTimeout(15, TimeUnit.SECONDS)
                            .writeTimeout(15, TimeUnit.SECONDS)
                            .build();
                    defaultClient = c;
                }
            }
        }
        return c;
    }

    public void init(Context context) throws Exception {}
    public void init(Context context, String extend) throws Exception {
        init(context);
    }
    public String homeContent(boolean filter) throws Exception { return ""; }
    public String homeVideoContent() throws Exception { return ""; }
    public String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend) throws Exception { return ""; }
    public String detailContent(List<String> ids) throws Exception { return ""; }
    public String searchContent(String key, boolean quick) throws Exception { return ""; }
    public String searchContent(String key, boolean quick, String pg) throws Exception { return searchContent(key, quick); }
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception { return ""; }
    public String action(String action) throws Exception { return ""; }
    public Object[] proxy(Map<String, String> params) throws Exception { return null; }
    public boolean isVideoFormat(String url) throws Exception { return false; }
    public boolean manualVideoCheck() throws Exception { return false; }
    public void destroy() {}
}
