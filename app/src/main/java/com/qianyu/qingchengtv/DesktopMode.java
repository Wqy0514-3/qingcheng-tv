package com.qianyu.qingchengtv;

import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 青橙TV 固定大屏桌面模式（v1.1.2 起）。
 *
 * TV 版不再提供“手机模式 / 桌面版网页”切换：
 *   1) 所有网页统一使用 Windows Chrome 桌面 UA（可在服务器端拿到电脑版页面）；
 *   2) 主文档 HTML 改写：把布局视口固定为 1600（CSS 像素），并最先注入“桌面身份”脚本
 *      （navigator.platform / maxTouchPoints / screen / matchMedia / CSS 媒体查询等），
 *      让网页脚本与 CSS 都把电视当成一台 1600 宽的电脑浏览器；
 *   3) 央视网专项适配（tv.cctv.com / cctv.com / cctv.cn / cntv.cn）：
 *      - 页面脚本看到的 navigator.userAgent 伪装成 iPad（不含 Mobile，仍算桌面排版）；
 *      - 把央视播放器的 isHlsVodPlayer() 改为 false，让它在电视老内核上走
 *        “iPad 原生 HLS 播放器”通路（<video src="...m3u8">），绕开需要 MSE/WASM 的
 *        现代 H5E 播放器，解决央视网视频无法播放；
 *   4) 保留 fit 兜底缩放与布局宽度自检。
 *
 * 参考用户开源项目 qywangluokeji/qingcheng-browser 的
 * DesktopFit / DesktopFingerprint / DesktopHtml 思路，改写为纯 Android API（无 AndroidX）。
 */
public final class DesktopMode {

    /** 电脑版页面的布局宽度（CSS 像素），严格大于常见移动断点 1080/1024/992/768 */
    public static final int LAYOUT_WIDTH = 1600;

    /** 固定桌面 UA（HTTP 请求头 & WebSettings 都用它） */
    public static final String DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/124.0.0.0 Safari/537.36";

    /** 仅注入给央视页面 JS 看的 iPad UA：不含 Mobile，judgeisMobile()=false；含 iPad，CCTV isIPad()=true */
    public static final String IPAD_UA =
            "Mozilla/5.0 (iPad; CPU OS 12_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) "
                    + "Version/12.0 Safari/604.1";

    private DesktopMode() {
    }

    /** 是否央视系域名（走 iPad 原生 HLS 播放器分支） */
    public static boolean isCctvHost(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.US);
        int colon = h.indexOf(':');
        if (colon >= 0) h = h.substring(0, colon);
        return h.equals("cctv.com") || h.endsWith(".cctv.com")
                || h.equals("cctv.cn") || h.endsWith(".cctv.cn")
                || h.equals("cctv.com.cn") || h.endsWith(".cctv.com.cn")
                || h.equals("cntv.cn") || h.endsWith(".cntv.cn");
    }

    // ============================================================
    //  HTML 改写：viewport=1600 + 桌面身份 + 央视专项
    // ============================================================

    public static String rewriteHtml(String html, boolean cctvSite) {
        if (html == null) return null;
        String withoutOld = html.replaceAll(
                "(?i)<meta[^>]*name\\s*=\\s*(['\"]?)viewport\\1[^>]*>", "");
        String meta = "<meta name=\"viewport\" content=\"width=" + LAYOUT_WIDTH
                + ", user-scalable=yes\">";
        String script = "<script>" + fingerprintJs() + ";" + viewportJs()
                + (cctvSite ? ";" + cctvPatchJs() : "") + "</script>";
        String injection = meta + script;
        Matcher m = Pattern.compile("(?i)<head[^>]*>").matcher(withoutOld);
        if (m.find()) {
            int end = m.end();
            return withoutOld.substring(0, end) + injection + withoutOld.substring(end);
        }
        // 没有 <head>：放到 doctype 之后 / 最前面，浏览器会自动归入 head
        Matcher d = Pattern.compile("(?is)^\\s*(<!doctype[^>]*>)").matcher(withoutOld);
        if (d.find()) {
            int end = d.end();
            return withoutOld.substring(0, end) + injection + withoutOld.substring(end);
        }
        return injection + withoutOld;
    }

    // ============================================================
    //  1) 桌面身份伪装（页面脚本读硬件能力时也认为是电脑）
    // ============================================================

    private static String fingerprintJs() {
        return "(function(){try{"
                + "if(window.__qctvDesktopFp){return;}"
                + "var ua=navigator.userAgent||'';"
                + "var desk=/Windows NT|Macintosh|X11|CrOS/.test(ua)"
                + "&&!/Android|iPhone|iPad|iPod|Mobile/i.test(ua);"
                + "if(!desk){return;}"
                + "window.__qctvDesktopFp=1;"
                + "var def=function(o,p,g){try{"
                + "Object.defineProperty(o,p,{get:g,configurable:true});}catch(e){}};"
                + "def(Navigator.prototype,'platform',function(){return 'Win32';});"
                + "def(Navigator.prototype,'vendor',function(){return 'Google Inc.';});"
                + "def(Navigator.prototype,'maxTouchPoints',function(){return 0;});"
                + "try{delete window.ontouchstart;}catch(e){}"
                + "try{delete window.ontouchend;}catch(e){}"
                + "try{delete window.ontouchmove;}catch(e){}"
                + "try{delete window.ontouchcancel;}catch(e){}"
                + "try{delete HTMLElement.prototype.ontouchstart;}catch(e){}"
                + "try{delete HTMLElement.prototype.ontouchend;}catch(e){}"
                + "try{delete HTMLElement.prototype.ontouchmove;}catch(e){}"
                + "try{delete HTMLElement.prototype.ontouchcancel;}catch(e){}"
                + "try{delete Element.prototype.ontouchstart;}catch(e){}"
                + "try{delete Document.prototype.ontouchstart;}catch(e){}"
                + "try{delete Window.prototype.ontouchstart;}catch(e){}"
                + "var SW=1600,SH=900;"
                + "def(Screen.prototype,'width',function(){return SW;});"
                + "def(Screen.prototype,'height',function(){return SH;});"
                + "def(Screen.prototype,'availWidth',function(){return SW;});"
                + "def(Screen.prototype,'availHeight',function(){return SH-40;});"
                + "def(window,'outerWidth',function(){return SW;});"
                + "def(window,'outerHeight',function(){return SH;});"
                + "try{delete window.orientation;}catch(e){}"
                + "var mm=window.matchMedia;"
                + "if(mm){"
                + "var fake=function(q,m){return{media:q,matches:m,onchange:null,"
                + "addListener:function(){},removeListener:function(){},"
                + "addEventListener:function(){},removeEventListener:function(){},"
                + "dispatchEvent:function(){return false;}};};"
                + "window.matchMedia=function(q){"
                + "var s=String(q||'').toLowerCase().replace(/\\s+/g,' ');"
                + "if(s.indexOf('pointer: coarse')>=0||s.indexOf('any-pointer: coarse')>=0)"
                + "{return fake(q,false);}"
                + "if(s.indexOf('hover: none')>=0||s.indexOf('any-hover: none')>=0)"
                + "{return fake(q,false);}"
                + "if(s.indexOf('pointer: fine')>=0||s.indexOf('any-pointer: fine')>=0)"
                + "{return fake(q,true);}"
                + "if(s.indexOf('hover: hover')>=0||s.indexOf('any-hover: hover')>=0)"
                + "{return fake(q,true);}"
                + "try{return mm.call(window,q);}catch(e){return fake(q,false);}"
                + "};"
                + "}"
                + "if(!window.chrome){try{window.chrome={runtime:{}};}catch(e){}}"
                + "try{"
                + "var B=[{brand:'Chromium',version:'120'},{brand:'Google Chrome',version:'120'},"
                + "{brand:'Not_A Brand',version:'24'}];"
                + "var F=[{brand:'Chromium',version:'120.0.0.0'},"
                + "{brand:'Google Chrome',version:'120.0.0.0'},{brand:'Not_A Brand',version:'24.0.0.0'}];"
                + "def(Navigator.prototype,'userAgentData',function(){return{"
                + "brands:B,mobile:false,platform:'Windows',"
                + "getHighEntropyValues:function(){return Promise.resolve({"
                + "architecture:'x86',bitness:'64',brands:B,fullVersionList:F,"
                + "mobile:false,model:'',platform:'Windows',platformVersion:'15.0.0',"
                + "uaFullVersion:'120.0.0.0'});},"
                + "toJSON:function(){return{brands:B,mobile:false,platform:'Windows'};}"
                + "};});"
                + "}catch(e){}"
                + "}catch(e){}})()";
    }

    // ============================================================
    //  2) 视口守护：始终把 meta viewport 钉在 width=1600
    //     （同源 CSS 里的 hover:none / pointer:coarse 也改写成恒假）
    // ============================================================

    private static String viewportJs() {
        String want = "width=" + LAYOUT_WIDTH + ", user-scalable=yes";
        return "(function(){try{"
                + "if(window.__qctvVpGuard){return;}"
                + "window.__qctvVpGuard=1;"
                + "var WANT='" + want + "';"
                + "function fix(){try{"
                + "function vpMetas(){var r=[];try{var ms=document.getElementsByTagName('meta');"
                + "for(var vi=0;vi<ms.length;vi++){var vn=ms[vi].getAttribute('name');"
                + "if(vn&&vn.toLowerCase()==='viewport')r.push(ms[vi]);}}catch(e){}return r;}"
                + "var all=vpMetas();"
                + "var first=all.length?all[0]:null;"
                + "var need=!first;"
                + "if(!need){need=all.length>1||first.getAttribute('content')!==WANT;}"
                + "if(need){"
                + "var h=document.head||document.documentElement;"
                + "if(!h){return false;}"
                + "for(var di=all.length-1;di>=0;di--){"
                + "try{var p2=all[di].parentNode;if(p2){p2.removeChild(all[di]);}}catch(e){}"
                + "}"
                + "var nm=document.createElement('meta');"
                + "nm.setAttribute('name','viewport');"
                + "nm.setAttribute('content',WANT);"
                + "h.insertBefore(nm,h.firstChild);"
                + "setTimeout(function(){try{window.dispatchEvent(new Event('resize'))}catch(e){}},60);"
                + "}"
                + "return true;"
                + "}catch(e){return false;}}"
                + "function watchMeta(){try{"
                + "var ms=vpMetas();"
                + "for(var wi=0;wi<ms.length;wi++){var m=ms[wi];if(!m.__qctvWatched){"
                + "m.__qctvWatched=1;"
                + "new MutationObserver(later).observe(m,"
                + "{attributes:true,attributeFilter:['content']});"
                + "}"
                + "}}catch(e){}}"
                + "var cssScans=0,lastCss=0;"
                + "function fixCss(){try{"
                + "var sheets=document.styleSheets;var changed=0;"
                + "function walkCss(rules,depth){"
                + "var ch=0;if(!rules||depth>3)return 0;"
                + "var lim=rules.length;if(lim>20000)lim=20000;"
                + "for(var ri=0;ri<lim;ri++){"
                + "var r=rules[ri];if(!r)continue;var tp=r.type;"
                + "if(tp===4||tp===3){"
                + "var ml=r.media;if(ml){var mt=ml.mediaText||'';"
                + "if(mt&&mt!=='not all'&&/(hover|pointer)\\s*:/i.test(mt)&&!/^\\s*not\\b/i.test(mt)){"
                + "var nt=mt.replace(/\\(\\s*(?:any-)?hover\\s*:\\s*(?:none|on-demand)\\s*\\)/ig,'(min-width: 999999px)')"
                + ".replace(/\\(\\s*(?:any-)?pointer\\s*:\\s*(?:coarse|none)\\s*\\)/ig,'(min-width: 999999px)')"
                + ".replace(/\\(\\s*(?:any-)?hover\\s*:\\s*hover\\s*\\)/ig,'(min-width: 0px)')"
                + ".replace(/\\(\\s*(?:any-)?pointer\\s*:\\s*fine\\s*\\)/ig,'(min-width: 0px)');"
                + "if(nt!==mt){try{ml.mediaText=nt;ch++;}catch(e){}}"
                + "}}}"
                + "if((tp===4||tp===12)&&r.cssRules){try{ch+=walkCss(r.cssRules,depth+1);}catch(e){}}"
                + "}return ch;}"
                + "for(var si=0;si<sheets.length;si++){"
                + "var rules=null;try{rules=sheets[si].cssRules;}catch(e){continue;}"
                + "if(!rules)continue;"
                + "changed+=walkCss(rules,0);"
                + "}return changed;}catch(e){return 0;}}"
                + "function maybeCss(){try{"
                + "if(cssScans>=14)return;"
                + "var now=Date.now();if(now-lastCss<700)return;"
                + "lastCss=now;cssScans++;fixCss();"
                + "}catch(e){}}"
                + "fix();"
                + "watchMeta();"
                + "maybeCss();"
                + "try{document.addEventListener('load',function(ev){"
                + "var t=ev.target;if(t&&t.tagName&&t.tagName.toUpperCase()==='LINK'){"
                + "lastCss=0;cssScans=Math.min(cssScans,8);maybeCss();}"
                + "},true);}catch(e){}"
                + "if(!fix()){window.__qctvVpGuard=0;}"
                + "var pending=false;"
                + "function later(){if(pending){return;}pending=true;"
                + "setTimeout(function(){pending=false;fix();watchMeta();maybeCss();},180);}"
                + "try{"
                + "new MutationObserver(later)"
                + ".observe(document.head||document.documentElement,"
                + "{childList:true,subtree:true});"
                + "}catch(e){}"
                + "var n=0;"
                + "var t=setInterval(function(){fix();watchMeta();maybeCss();if(++n>=20){clearInterval(t);}},250);"
                + "}catch(e){}})()";
    }

    // ============================================================
    //  3) 央视网专项：iPad 身份 + 旧原生 HLS 播放器
    // ============================================================

    private static String cctvPatchJs() {
        return "(function(){try{"
                + "if(window.__qctvCctv)return;window.__qctvCctv=1;"
                + "var IUA='" + IPAD_UA + "';"
                + "try{Object.defineProperty(Navigator.prototype,'userAgent',"
                + "{get:function(){return IUA;},configurable:true});}catch(e){}"
                + "try{if(navigator.userAgent!==IUA){Object.defineProperty(navigator,'userAgent',"
                + "{get:function(){return IUA;},configurable:true});}}catch(e){}"
                // 央视现代 H5 播放器依赖 MSE / WASM / 新版内核特性，TCL 电视（Chromium 66）不可用；
                // 把 isHlsVodPlayer 改为 false，让 createVodPlayer 进入 iPad 原生 HLS 播放器分支。
                + "var tries=0;"
                + "function patch(){"
                + "try{"
                + "var f=window.isHlsVodPlayer;"
                + "if(typeof f==='function'&&!f.__qctv){"
                + "var nf=function(){return false;};nf.__qctv=1;"
                + "try{window.isHlsVodPlayer=nf;}catch(e){}"
                + "if(window.isHlsVodPlayer!==nf){try{Object.defineProperty(window,'isHlsVodPlayer',"
                + "{value:nf,writable:true,configurable:false});}catch(e){}}"
                + "}"
                + "}catch(e){}"
                + "}"
                + "patch();"
                + "var iv=setInterval(function(){tries++;patch();"
                + "if(tries>=900)clearInterval(iv);},25);"
                + "}catch(e){}})()";
    }

    // ============================================================
    //  4) 兜底缩放 / 自检
    // ============================================================

    public static void fit(WebView view) {
        if (view == null) return;
        String js = fitJs(view);
        if (js != null) {
            try {
                view.evaluateJavascript(js, null);
            } catch (Throwable ignored) {
            }
        }
    }

    public static void fitWithRetry(WebView view) {
        if (view == null) return;
        fit(view);
        Handler h = new Handler(Looper.getMainLooper());
        for (long delay : new long[]{180, 700, 1500}) {
            h.postDelayed(() -> fit(view), delay);
        }
    }

    private static String fitJs(WebView view) {
        if (view == null || view.getContext() == null) return null;
        return "(function(){try{"
                + "var de=document.documentElement;if(!de){return;}"
                + "var cw=de.clientWidth||0;"
                + "if(!(cw>=1000)){return;}"
                + "var vv=window.visualViewport;"
                + "var visCss=(vv&&vv.width)||window.innerWidth||0;"
                + "if(!(visCss>0)){return;}"
                + "var z=visCss/cw;"
                + "if(!(z>0.5&&z<2)){return;}"
                + "if(Math.abs(z-1)<0.02){return;}"
                + "var cur=parseFloat(de.style.zoom)||1;"
                + "var nz=cur*z;"
                + "if(nz>0.2&&nz<2){de.style.zoom=nz.toFixed(4);}"
                + "}catch(e){}})()";
    }

    /** 自检：页面如果没按 1600 宽排版（例如返回非 HTML / 特殊编码未走改写），补装视口守护 */
    public static void verify(WebView view) {
        if (view == null) return;
        final int minOk = (int) (LAYOUT_WIDTH * 0.7f);
        try {
            view.evaluateJavascript(
                    "(function(){return (document.documentElement&&document.documentElement.clientWidth)||0;})()",
                    value -> {
                        try {
                            double w = Double.parseDouble(value == null ? "0"
                                    : value.replace("\"", "").trim());
                            if (w > 0 && w < minOk) {
                                try {
                                    view.evaluateJavascript(viewportJs(), null);
                                } catch (Throwable ignored) {
                                }
                                fit(view);
                            }
                        } catch (Exception ignored) {
                        }
                    });
        } catch (Throwable ignored) {
        }
    }
}