package com.qianyu.qingchengtv;

import android.net.Uri;
import android.os.Build;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 桌面模式主文档 HTML 改写拦截器（参考 qingcheng-browser 的 DesktopHtml，精简移植为纯 Android API）。
 *
 * 只在主文档 GET 且响应是 2xx HTML 时接管：
 *   1. 用桌面 UA + 桌面 Client Hints（保留原请求头与 Cookie）通过 HttpURLConnection 重新请求；
 *   2. 流式读取 <head> 前 128KB（遇到 </head> 提前停），去掉页面原 viewport，
 *      在 <head> 最前面注入 width=1600 的 viewport + 桌面身份脚本（央视域名再追加央视专项脚本）；
 *   3. 其余字节用 SequenceInputStream 原样流回 WebView 内核；
 *   4. 同步 Set-Cookie 到 CookieManager，按需修正 Content-Length。
 *
 * 任何不符合条件或出错的情况都返回 null，让 WebView 按原始请求继续，绝不影响正常浏览。
 */
public final class DesktopHtml {

    private static final int HEAD_LIMIT = 131072;
    private static final byte[] HEAD_END = "</head>".getBytes(StandardCharsets.US_ASCII);

    private static final Pattern CHARSET_RE = Pattern.compile("(?i)charset\\s*=\\s*([^;\\s\"']+)");
    private static final Pattern META_CHARSET_RE = Pattern.compile(
            "(?i)<meta[^>]*charset\\s*=\\s*[\"']?\\s*([a-z0-9_\\-]+)");

    private DesktopHtml() {
    }

    public static WebResourceResponse intercept(WebResourceRequest request, String desktopUa) {
        if (request == null || desktopUa == null) return null;
        if (Build.VERSION.SDK_INT < 21) return null;
        HttpURLConnection conn = null;
        try {
            if (!request.isForMainFrame()) return null;
            Uri uri = request.getUrl();
            if (uri == null) return null;
            String scheme = uri.getScheme();
            if (scheme == null) return null;
            scheme = scheme.toLowerCase(Locale.US);
            if (!"http".equals(scheme) && !"https".equals(scheme)) return null;
            String method = request.getMethod();
            if (method != null && !"GET".equalsIgnoreCase(method)) return null;

            String url = uri.toString();
            Map<String, String> reqHeaders = request.getRequestHeaders();
            if (reqHeaders == null) reqHeaders = new HashMap<>();

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestMethod("GET");

            boolean hasCookie = false;
            boolean hasLang = false;
            for (Map.Entry<String, String> e : reqHeaders.entrySet()) {
                String k = e.getKey();
                String v = e.getValue();
                if (k == null || v == null) continue;
                if (k.equalsIgnoreCase("Accept-Encoding") || k.equalsIgnoreCase("Connection")
                        || k.equalsIgnoreCase("Host") || k.equalsIgnoreCase("Content-Length")) {
                    continue;
                }
                if (k.equalsIgnoreCase("Cookie")) hasCookie = true;
                if (k.equalsIgnoreCase("Accept-Language")) hasLang = true;
                try {
                    conn.setRequestProperty(k, v);
                } catch (Throwable ignored) {
                }
            }
            // 强制桌面 UA + 桌面 Client Hints（不跟随重定向，逐跳交给 WebView 再拦截）
            conn.setRequestProperty("User-Agent", desktopUa);
            conn.setRequestProperty("Accept-Encoding", "identity");
            conn.setRequestProperty("sec-ch-ua",
                    "\"Google Chrome\";v=\"124\", \"Chromium\";v=\"124\", \"Not-A.Brand\";v=\"24\"");
            conn.setRequestProperty("sec-ch-ua-mobile", "?0");
            conn.setRequestProperty("sec-ch-ua-platform", "\"Windows\"");
            if (!hasLang) conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.6");
            if (!hasCookie) {
                try {
                    String cookie = CookieManager.getInstance().getCookie(url);
                    if (cookie != null && !cookie.isEmpty()) {
                        conn.setRequestProperty("Cookie", cookie);
                    }
                } catch (Throwable ignored) {
                }
            }

            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                conn.disconnect();
                return null;
            }
            String contentEncoding = conn.getContentEncoding();
            if (contentEncoding != null && !contentEncoding.trim().isEmpty()
                    && !"identity".equalsIgnoreCase(contentEncoding.trim())) {
                conn.disconnect();
                return null;
            }
            String contentType = conn.getContentType();
            if (contentType == null) contentType = "text/html";
            String ctLower = contentType.toLowerCase(Locale.US);
            if (!ctLower.startsWith("text/html") && !ctLower.startsWith("application/xhtml+xml")) {
                conn.disconnect();
                return null;
            }

            // 响应头：同步 Set-Cookie、保留 Content-Type / Content-Length 等
            Map<String, String> respHeaders = new HashMap<>();
            for (Map.Entry<String, List<String>> e : conn.getHeaderFields().entrySet()) {
                String k = e.getKey();
                List<String> vs = e.getValue();
                if (k == null || vs == null || vs.isEmpty()) continue;
                for (String v : vs) {
                    if (k.equalsIgnoreCase("Set-Cookie") && v != null) {
                        try {
                            CookieManager.getInstance().setCookie(url, v);
                        } catch (Throwable ignored) {
                        }
                    }
                }
                if (k.equalsIgnoreCase("Content-Type")
                        || k.equalsIgnoreCase("Content-Length")
                        || k.equalsIgnoreCase("Cache-Control")
                        || k.equalsIgnoreCase("Last-Modified")
                        || k.equalsIgnoreCase("ETag")
                        || k.equalsIgnoreCase("Content-Language")) {
                    respHeaders.put(k, vs.get(0));
                }
            }
            long origLength = -1;
            String clHeader = conn.getHeaderField("Content-Length");
            if (clHeader != null) {
                try {
                    origLength = Long.parseLong(clHeader.trim());
                } catch (Throwable ignored) {
                }
            }

            // 流式读取 <head> 区域（最多 128KB，遇 </head> 立即停；按块读取，避免逐字节 syscall）
            InputStream raw = new BufferedInputStream(conn.getInputStream(), 16384);
            byte[] headBuf = new byte[HEAD_LIMIT];
            int headLen = 0;
            byte[] leftover = null;
            byte[] chunk = new byte[8192];
            while (headLen < HEAD_LIMIT) {
                int want = Math.min(chunk.length, HEAD_LIMIT - headLen);
                int n = raw.read(chunk, 0, want);
                if (n <= 0) break;
                int searchFrom = Math.max(0, headLen - (HEAD_END.length - 1));
                System.arraycopy(chunk, 0, headBuf, headLen, n);
                headLen += n;
                int cut = indexOfHeadEnd(headBuf, searchFrom, headLen);
                if (cut >= 0) {
                    int end = cut + HEAD_END.length;
                    if (end < headLen) {
                        leftover = new byte[headLen - end];
                        System.arraycopy(headBuf, end, leftover, 0, leftover.length);
                    }
                    headLen = end;
                    break;
                }
            }
            if (headLen == 0) {
                closeQuietly(raw);
                conn.disconnect();
                return null;
            }
            Charset cs = detectCharset(contentType, headBuf, headLen);
            if (cs == null) {
                // UTF-16/32 等非 ASCII 兼容编码：不冒险改写，回退给 WebView 原生加载
                closeQuietly(raw);
                conn.disconnect();
                return null;
            }
            String headText = new String(headBuf, 0, headLen, cs);
            String newHead = DesktopMode.rewriteHtml(headText, DesktopMode.isCctvHost(uri.getHost()));
            if (newHead == null) {
                closeQuietly(raw);
                conn.disconnect();
                return null;
            }
            byte[] newHeadBytes = newHead.getBytes(cs);

            if (origLength >= 0) {
                long newLen = origLength - headLen + newHeadBytes.length;
                if (newLen >= 0) respHeaders.put("Content-Length", String.valueOf(newLen));
                else respHeaders.remove("Content-Length");
            } else {
                respHeaders.remove("Content-Length");
            }

            String mime = contentType;
            int semi = mime.indexOf(';');
            if (semi >= 0) mime = mime.substring(0, semi);
            mime = mime.trim();
            if (mime.isEmpty()) mime = "text/html";

            InputStream rest = raw;
            if (leftover != null) {
                rest = new SequenceInputStream(new ByteArrayInputStream(leftover), raw);
            }
            final HttpURLConnection finalConn = conn;
            InputStream seq = new SequenceInputStream(new ByteArrayInputStream(newHeadBytes), rest);
            InputStream wrapped = new FilterInputStream(seq) {
                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                    } finally {
                        try {
                            finalConn.disconnect();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            };
            return new WebResourceResponse(mime, cs.name(), 200, "OK", respHeaders, wrapped);
        } catch (Throwable t) {
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
            return null;
        }
    }

    /** 在 buf[from, to) 内查找不区分大小写的 </head>，返回起始下标，找不到返回 -1 */
    private static int indexOfHeadEnd(byte[] buf, int from, int to) {
        int last = to - HEAD_END.length;
        for (int start = Math.max(0, from); start <= last; start++) {
            int i = 0;
            for (; i < HEAD_END.length; i++) {
                int a = buf[start + i];
                int b = HEAD_END[i];
                if (a == b) continue;
                if (a >= 'A' && a <= 'Z') a += 32;
                if (a != b) break;
            }
            if (i == HEAD_END.length) return start;
        }
        return -1;
    }

    /** 探测页面编码；遇到 UTF-16/UTF-32 返回 null（调用方回退不拦截） */
    private static Charset detectCharset(String contentType, byte[] head, int len) {
        String name = null;
        if (contentType != null) {
            Matcher m = CHARSET_RE.matcher(contentType);
            if (m.find()) name = m.group(1);
        }
        if (name == null) {
            int n = Math.min(len, 8192);
            String ascii = new String(head, 0, n, StandardCharsets.ISO_8859_1);
            Matcher m = META_CHARSET_RE.matcher(ascii);
            if (m.find()) name = m.group(1);
        }
        if (name == null) name = "UTF-8";
        name = name.replace("\"", "").replace("'", "").trim();
        String low = name.toLowerCase(Locale.US);
        if (low.startsWith("utf-16") || low.startsWith("utf-32") || low.equals("ucs-2")
                || low.equals("unicode")) {
            return null;
        }
        if (low.equals("gb2312") || low.equals("gbk") || low.equals("gb_2312-80")) name = "GBK";
        else if (low.equals("gb18030")) name = "GB18030";
        try {
            return Charset.forName(name);
        } catch (Throwable t) {
            return StandardCharsets.UTF_8;
        }
    }

    private static void closeQuietly(InputStream in) {
        try {
            if (in != null) in.close();
        } catch (Throwable ignored) {
        }
    }
}