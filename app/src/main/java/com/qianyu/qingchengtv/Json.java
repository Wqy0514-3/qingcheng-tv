package com.qianyu.qingchengtv;

import org.json.JSONArray;
import org.json.JSONObject;

/** 极简 JSON 组装辅助（吞掉受检的 JSONException，避免样板 try/catch） */
final class Json {
    private Json() {}

    static JSONObject obj() {
        return new JSONObject();
    }

    static JSONArray arr() {
        return new JSONArray();
    }

    static JSONObject put(JSONObject o, String k, Object v) {
        try {
            o.put(k, v);
        } catch (Exception ignored) {
        }
        return o;
    }

    static JSONArray add(JSONArray a, Object v) {
        try {
            a.put(v);
        } catch (Exception ignored) {
        }
        return a;
    }

    static JSONObject parse(String s) {
        try {
            return new JSONObject(s);
        } catch (Exception e) {
            return new JSONObject();
        }
    }
}