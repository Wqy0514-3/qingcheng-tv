package com.qianyu.qingchengtv;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * 局域网手机遥控服务（纯 Java 标准库实现，无任何第三方依赖）。
 *
 * v1.1.5：
 *  - 取消随机口令，固定监听端口 39285（被占用时顺延尝试 39286~39304，最后回退系统分配），
 *    只要电视 IP 不变，同一个遥控网址在应用重启后仍然有效；
 *  - 支持多台手机同时连接（每个来源 IP 独立计数、各自长轮询）；
 *  - 只接受「本机回环 / 局域网私有网段」来源的请求，其他来源一律 403；
 *  - 页面与接口全部由本机生成，不引用任何外部资源；
 *  - 长轮询（20 秒）下发状态，手机点按钮时通过 /api/cmd 下发指令。
 */
public final class RemoteServer {
    public interface Callback {
        /** 在服务线程回调，调用方需自行切回主线程 */
        void onRemoteCommand(String action, String value);
    }

    /** 固定首选端口：电视 IP 不变时，手机收藏的 http://电视IP:39285/ 可长期使用 */
    public static final int PREFERRED_PORT = 39285;
    private static final int PORT_TRIES = 20;
    private static final int LONG_POLL_MS = 20000;
    private static final long CLIENT_TTL_MS = LONG_POLL_MS + 6000L;
    private static final int MAX_BODY = 8192;
    private static final Pattern ACTION_PATTERN = Pattern.compile("^[a-z_]{1,20}$");

    private final Callback callback;
    private final String htmlTemplate;
    private final Object lock = new Object();
    private final ConcurrentHashMap<String, Long> clients = new ConcurrentHashMap<>();
    private final AtomicInteger threadSeq = new AtomicInteger();

    private ServerSocket serverSocket;
    private ExecutorService pool;
    private Thread acceptThread;
    private volatile boolean running = false;
    private volatile int port = 0;
    private volatile String stateJson = "{}";
    private volatile long seq = 1;

    public RemoteServer(String htmlTemplate, Callback callback) {
        this.htmlTemplate = htmlTemplate;
        this.callback = callback;
    }

    public synchronized boolean start() {
        if (running) return true;
        ServerSocket bound = null;
        try {
            for (int i = 0; i < PORT_TRIES && bound == null; i++) {
                int p = PREFERRED_PORT + i;
                ServerSocket cand = null;
                try {
                    cand = new ServerSocket();
                    cand.setReuseAddress(true);
                    cand.bind(new InetSocketAddress("0.0.0.0", p), 32);
                    bound = cand;
                } catch (Exception e) {
                    if (cand != null) {
                        try { cand.close(); } catch (Exception ignored) {}
                    }
                }
            }
            if (bound == null) {
                ServerSocket cand = new ServerSocket();
                cand.setReuseAddress(true);
                cand.bind(new InetSocketAddress("0.0.0.0", 0), 32);
                bound = cand;
            }
            serverSocket = bound;
            port = bound.getLocalPort();
            clients.clear();
            running = true;
            final ThreadFactory tf = r -> {
                Thread t = new Thread(r, "qctv-remote-" + threadSeq.incrementAndGet());
                t.setDaemon(true);
                return t;
            };
            ThreadPoolExecutor tpe = new ThreadPoolExecutor(4, 64, 30L, TimeUnit.SECONDS,
                    new SynchronousQueue<Runnable>(), tf);
            tpe.allowCoreThreadTimeOut(true);
            pool = tpe;
            acceptThread = new Thread(this::acceptLoop, "qctv-remote-accept");
            acceptThread.setDaemon(true);
            acceptThread.start();
            return true;
        } catch (Exception e) {
            running = false;
            serverSocket = null;
            port = 0;
            return false;
        }
    }

    public synchronized void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (Exception ignored) {
        }
        serverSocket = null;
        synchronized (lock) {
            lock.notifyAll();
        }
        if (pool != null) {
            pool.shutdownNow();
            pool = null;
        }
        try {
            clients.clear();
        } catch (Exception ignored) {
        }
        acceptThread = null;
    }

    public boolean isRunning() {
        return running;
    }

    public int port() {
        return port;
    }

    /** 电视上展示的遥控地址（无口令、固定端口）；未连接局域网时返回 null */
    public String url() {
        if (!running) return null;
        String ip = lanIp();
        if (ip == null) return null;
        return "http://" + ip + ":" + port + "/";
    }

    /** 展示用 IP:端口 */
    public String addr() {
        if (!running) return null;
        String ip = lanIp();
        return ip == null ? null : ip + ":" + port;
    }

    public void setState(String json) {
        synchronized (lock) {
            if (json != null) stateJson = json;
            seq++;
            lock.notifyAll();
        }
    }

    /** 最近一次轮询后仍活跃的手机数量（按来源 IP 去重） */
    public int onlineCount() {
        pruneClients();
        return clients.size();
    }

    /** 是否有手机遥控页面处于打开状态 */
    public boolean isClientOnline() {
        return onlineCount() > 0;
    }

    /** 当前活跃手机的来源 IP 快照，用于扫码弹窗识别“新手机刚连上” */
    public java.util.Set<String> onlineIps() {
        pruneClients();
        return new java.util.HashSet<>(clients.keySet());
    }

    private void touchClient(String ip) {
        if (ip == null || ip.isEmpty()) return;
        clients.put(ip, System.currentTimeMillis());
        pruneClients();
    }

    private void pruneClients() {
        long cutoff = System.currentTimeMillis() - CLIENT_TTL_MS;
        for (Map.Entry<String, Long> e : clients.entrySet()) {
            Long t = e.getValue();
            if (t == null || t < cutoff) clients.remove(e.getKey(), t);
        }
    }

    private static final long LAN_IP_TTL_MS = 4000L;
    private static volatile String sCachedIp;
    private static volatile long sCachedIpAt;

    /** 获取本机局域网 IPv4 地址（带短缓存，避免扫码弹窗每 400ms 遍历一次网卡） */
    public static String lanIp() {
        long now = System.currentTimeMillis();
        if (now - sCachedIpAt >= 0 && now - sCachedIpAt < LAN_IP_TTL_MS) return sCachedIp;
        String ip = scanLanIp();
        sCachedIp = ip;
        sCachedIpAt = now;
        return ip;
    }

    /**
     * 遍历网卡获取本机局域网 IPv4 地址：优先无线/有线网卡，忽略回环、虚拟网卡与链路本地地址。
     */
    private static String scanLanIp() {
        List<String[]> found = new ArrayList<>(); // [score, ip]
        try {
            Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            while (nis != null && nis.hasMoreElements()) {
                NetworkInterface ni = nis.nextElement();
                try {
                    if (!ni.isUp() || ni.isLoopback()) continue;
                    String name = ni.getName() == null ? "" : ni.getName().toLowerCase(Locale.ROOT);
                    if (name.startsWith("dummy") || name.startsWith("tun") || name.startsWith("ppp")
                            || name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("docker")
                            || name.startsWith("veth") || name.startsWith("br-")) {
                        continue;
                    }
                    int score = 1;
                    if (name.startsWith("wlan") || name.startsWith("wifi") || name.startsWith("wl")) score = 3;
                    else if (name.startsWith("eth") || name.startsWith("en")) score = 2;
                    Enumeration<InetAddress> addrs = ni.getInetAddresses();
                    while (addrs.hasMoreElements()) {
                        InetAddress a = addrs.nextElement();
                        if (a instanceof Inet4Address && a.isSiteLocalAddress() && !a.isLoopbackAddress()) {
                            found.add(new String[]{String.valueOf(score), a.getHostAddress()});
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        } catch (Exception ignored) {
        }
        if (found.isEmpty()) return null;
        Collections.sort(found, (a, b) -> Integer.compare(Integer.parseInt(b[0]), Integer.parseInt(a[0])));
        return found.get(0)[1];
    }

    private void acceptLoop() {
        final ServerSocket ss = serverSocket;
        while (running && ss != null) {
            try {
                final Socket s = ss.accept();
                ExecutorService p = pool;
                if (p != null) {
                    try {
                        p.execute(() -> handle(s));
                    } catch (RejectedExecutionException re) {
                        closeQuietly(s);
                    }
                } else {
                    closeQuietly(s);
                }
            } catch (Exception e) {
                if (!running) break;
            }
        }
    }

    private void handle(Socket sock) {
        try {
            sock.setSoTimeout(15000);
            InputStream in = new BufferedInputStream(sock.getInputStream(), 4096);
            OutputStream out = sock.getOutputStream();

            InetAddress remote = sock.getInetAddress();
            if (!isAllowedClient(remote)) {
                respond(out, 403, "text/plain; charset=utf-8", "Forbidden: LAN only".getBytes(StandardCharsets.UTF_8));
                return;
            }

            String requestLine = readLine(in, 8192);
            if (requestLine == null || requestLine.isEmpty()) return;
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) {
                respond(out, 400, "text/plain; charset=utf-8", "Bad Request".getBytes(StandardCharsets.UTF_8));
                return;
            }
            String method = parts[0].toUpperCase(Locale.ROOT);
            String target = parts[1];

            int contentLength = 0;
            String header;
            int headerCount = 0;
            while ((header = readLine(in, 8192)) != null && !header.isEmpty()) {
                if (++headerCount > 100) return;
                int idx = header.indexOf(':');
                if (idx > 0 && header.substring(0, idx).trim().equalsIgnoreCase("Content-Length")) {
                    try {
                        contentLength = Integer.parseInt(header.substring(idx + 1).trim());
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            if (contentLength < 0 || contentLength > MAX_BODY) {
                respond(out, 413, "text/plain; charset=utf-8", "Payload Too Large".getBytes(StandardCharsets.UTF_8));
                return;
            }
            byte[] body = new byte[0];
            if (contentLength > 0) {
                body = readExactly(in, contentLength);
                if (body == null) return;
            }

            String path = target;
            String query = "";
            int qi = target.indexOf('?');
            if (qi >= 0) {
                path = target.substring(0, qi);
                query = target.substring(qi + 1);
            }
            Map<String, String> qs = parseQuery(query);
            String clientIp = remote == null ? "" : remote.getHostAddress();

            // 不再校验随机口令：同一局域网内只要知道电视固定地址即可打开遥控页（旧 ?t=xxx 链接同样可用）
            if (path.equals("/") && method.equals("GET")) {
                byte[] page = htmlTemplate.replace("__TOKEN__", "").getBytes(StandardCharsets.UTF_8);
                respond(out, 200, "text/html; charset=utf-8", page);
                return;
            }

            if (path.equals("/api/poll") && method.equals("GET")) {
                touchClient(clientIp);
                long clientSeq = parseLong(qs.get("seq"), -1);
                long deadline = System.currentTimeMillis() + LONG_POLL_MS;
                synchronized (lock) {
                    while (running && clientSeq >= 0 && seq == clientSeq) {
                        long remain = deadline - System.currentTimeMillis();
                        if (remain <= 0) break;
                        try {
                            lock.wait(Math.min(remain, 1000));
                        } catch (InterruptedException e) {
                            break;
                        }
                    }
                }
                touchClient(clientIp);
                JSONObject o = Json.obj();
                Json.put(o, "seq", seq);
                Json.put(o, "state", safeObject(stateJson));
                Json.put(o, "online", true);
                Json.put(o, "clients", onlineCount());
                respond(out, 200, "application/json; charset=utf-8", o.toString().getBytes(StandardCharsets.UTF_8));
                return;
            }

            if (path.equals("/api/cmd") && method.equals("POST")) {
                touchClient(clientIp);
                String action = "";
                String value = "";
                try {
                    JSONObject b = new JSONObject(new String(body, StandardCharsets.UTF_8));
                    action = b.optString("action", "");
                    value = b.optString("value", "");
                } catch (Exception ignored) {
                }
                if (!ACTION_PATTERN.matcher(action).matches() || value.length() > 2048) {
                    respond(out, 400, "application/json; charset=utf-8", "{\"error\":\"bad command\"}".getBytes(StandardCharsets.UTF_8));
                    return;
                }
                try {
                    callback.onRemoteCommand(action, value);
                } catch (Exception ignored) {
                }
                JSONObject o = Json.obj();
                Json.put(o, "ok", true);
                Json.put(o, "seq", seq);
                Json.put(o, "state", safeObject(stateJson));
                Json.put(o, "clients", onlineCount());
                respond(out, 200, "application/json; charset=utf-8", o.toString().getBytes(StandardCharsets.UTF_8));
                return;
            }

            if (path.equals("/favicon.ico")) {
                respond(out, 204, "image/x-icon", new byte[0]);
                return;
            }

            respond(out, 404, "text/plain; charset=utf-8", "Not Found".getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        } finally {
            closeQuietly(sock);
        }
    }

    private static JSONObject safeObject(String json) {
        try {
            return new JSONObject(json);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    /** 只允许本机回环和局域网私有地址访问 */
    private static boolean isAllowedClient(InetAddress addr) {
        if (addr == null) return false;
        return addr.isLoopbackAddress() || addr.isSiteLocalAddress();
    }

    private static Map<String, String> parseQuery(String q) {
        Map<String, String> map = new java.util.HashMap<>();
        if (q == null || q.isEmpty()) return map;
        for (String pair : q.split("&")) {
            int i = pair.indexOf('=');
            String k = i >= 0 ? pair.substring(0, i) : pair;
            String v = i >= 0 ? pair.substring(i + 1) : "";
            try {
                map.put(java.net.URLDecoder.decode(k, "UTF-8"), java.net.URLDecoder.decode(v, "UTF-8"));
            } catch (Exception ignored) {
                map.put(k, v);
            }
        }
        return map;
    }

    private static long parseLong(String s, long def) {
        try {
            return Long.parseLong(s);
        } catch (Exception e) {
            return def;
        }
    }

    private static String readLine(InputStream in, int max) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') {
                byte[] b = buf.toByteArray();
                int len = b.length;
                if (len > 0 && b[len - 1] == '\r') len--;
                return new String(b, 0, len, StandardCharsets.UTF_8);
            }
            buf.write(c);
            if (buf.size() > max) throw new IOException("header line too long");
        }
        return null;
    }

    private static byte[] readExactly(InputStream in, int len) throws IOException {
        byte[] buf = new byte[len];
        int off = 0;
        while (off < len) {
            int n = in.read(buf, off, len - off);
            if (n < 0) return null;
            off += n;
        }
        return buf;
    }

    private static void respond(OutputStream out, int code, String contentType, byte[] body) throws IOException {
        String reason;
        switch (code) {
            case 200: reason = "OK"; break;
            case 204: reason = "No Content"; break;
            case 400: reason = "Bad Request"; break;
            case 403: reason = "Forbidden"; break;
            case 404: reason = "Not Found"; break;
            case 413: reason = "Payload Too Large"; break;
            default: reason = "Error"; break;
        }
        StringBuilder head = new StringBuilder();
        head.append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n");
        head.append("Content-Type: ").append(contentType).append("\r\n");
        head.append("Content-Length: ").append(body.length).append("\r\n");
        head.append("Cache-Control: no-store\r\n");
        head.append("X-Content-Type-Options: nosniff\r\n");
        head.append("Referrer-Policy: no-referrer\r\n");
        head.append("Connection: close\r\n\r\n");
        out.write(head.toString().getBytes(StandardCharsets.UTF_8));
        if (body.length > 0) out.write(body);
        out.flush();
    }

    private static void closeQuietly(Socket s) {
        try {
            if (s != null) s.close();
        } catch (Exception ignored) {
        }
    }
}