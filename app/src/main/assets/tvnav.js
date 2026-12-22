/*
 * 青橙TV 网页注入脚本（v1.7）：
 *   - 电视遥控器方向键空间导航（焦点框）——用于首页和连接了物理鼠标的网页
 *   - 虚拟鼠标模式辅助：悬停事件模拟 QCTV.hover / 坐标滚动判断 QCTV.canScrollUp / 输入框点击桥接
 *   - 视频控制 + 失败提示 + 播放诊断 QCTV.diag()
 * 在 onPageFinished 时由宿主注入；只用 ES5 语法，兼容老旧 Android WebView。
 */
(function () {
  if (window.__QCTV_NAV__) { return; }
  window.__QCTV_NAV__ = true;
  if (window.QCTV && window.QCTV.version === '1.4') { return; }

  var Q = window.QCTV = window.QCTV || {};

  var cur = null;
  var lastInput = null;
  var activeVideo = null;
  var active = true;
  var cursorMode = false;      // 宿主处于“虚拟鼠标模式”时为 true：不显示焦点框、但允许真实点击输入框弹出输入框
  var suppressFocus = false;   // 程序内部 focus() 时屏蔽 focusin 桥接
  var armAt = 0;               // 最近一次真实触摸的时间戳：只有用户真的点了输入框才弹出宿主输入框
  var ring = null;
  var lastReport = '';
  var reportTimer = null;
  var lastHoverEl = null;
  var lastToastText = '';
  var lastJsErr = '';

  // ---------- 与宿主通信：用隐藏 iframe 里的原生 prompt，避免被网页改写 window.prompt ----------
  var PROMPT = null;
  try {
    var fr = document.createElement('iframe');
    fr.setAttribute('data-qctv', 'bridge');
    fr.style.cssText = 'display:none;width:0;height:0;border:0';
    (document.body || document.documentElement).appendChild(fr);
    if (fr.contentWindow && fr.contentWindow.prompt) {
      var cp = fr.contentWindow.prompt;
      PROMPT = function (msg) { return cp.call(fr.contentWindow, msg); };
    }
  } catch (e) { PROMPT = null; }
  if (!PROMPT) {
    PROMPT = function (msg) {
      try { return window.prompt(msg); } catch (e2) { return null; }
    };
  }
  // 网页处于全屏（HTML5 视频全屏）时，WebView 会因为 JS 弹窗（prompt）而强制退出全屏，
  // 所以全屏期间暂停上报，退出全屏后再补报。
  function isDocFullscreen() {
    try { return !!(document.fullscreenElement || document.webkitFullscreenElement); } catch (e) { return false; }
  }
  function native(msg) {
    if (isDocFullscreen()) { return null; }
    try { return PROMPT('QCTV|' + msg); } catch (e) { return null; }
  }
  function notifyToast(msg) {
    lastToastText = String(msg == null ? '' : msg);
    try { native('web:toast|' + encodeURIComponent(lastToastText)); } catch (e) {}
  }

  // ---------- 焦点框 ----------
  function ensureRing() {
    if (ring && ring.parentNode) { return ring; }
    ring = document.createElement('div');
    ring.setAttribute('data-qctv', 'ring');
    ring.style.cssText = 'position:fixed;pointer-events:none;z-index:2147483646;display:none;left:0;top:0;width:0;height:0;box-sizing:border-box;' +
      'border:3px solid #FF8A3D;border-radius:8px;box-shadow:0 0 0 2px rgba(0,0,0,0.55),0 0 14px rgba(255,138,61,0.6);';
    try { (document.body || document.documentElement).appendChild(ring); } catch (e) {}
    return ring;
  }

  function drawRing(el) {
    if (!active || cursorMode) { if (ring) { ring.style.display = 'none'; } return; }
    if (!el || !document.contains(el)) { if (ring) { ring.style.display = 'none'; } return; }
    var r;
    try { r = el.getBoundingClientRect(); } catch (e) { return; }
    if (r.width < 1 || r.height < 1) { if (ring) { ring.style.display = 'none'; } return; }
    var rr = ensureRing();
    rr.style.display = 'block';
    rr.style.left = (r.left - 3) + 'px';
    rr.style.top = (r.top - 3) + 'px';
    rr.style.width = (r.width + 6) + 'px';
    rr.style.height = (r.height + 6) + 'px';
  }

  // ---------- 可聚焦元素与空间搜索 ----------
  var SEL = 'a[href],button,video,input:not([type=hidden]),select,textarea,summary,[tabindex],[contenteditable="true"],[contenteditable=""],' +
    '[role="button"],[role="link"],[role="tab"],[role="menuitem"],[onclick]';

  function isVisibleEl(el) {
    if (!el || el.disabled) { return false; }
    if (el.getAttribute) {
      if (el.getAttribute('aria-hidden') === 'true') { return false; }
      if (el.getAttribute('data-qctv')) { return false; }
    }
    var r;
    try { r = el.getBoundingClientRect(); } catch (e) { return false; }
    if (r.width < 6 || r.height < 6) { return false; }
    var s;
    try { s = window.getComputedStyle(el); } catch (e2) { return true; }
    if (!s) { return true; }
    if (s.visibility === 'hidden' || s.display === 'none' || parseFloat(s.opacity) < 0.05) { return false; }
    return true;
  }

  function collect() {
    var out = [], i, el, nodes;
    try { nodes = document.querySelectorAll(SEL); } catch (e) { return out; }
    for (i = 0; i < nodes.length && out.length < 900; i++) {
      el = nodes[i];
      if (isVisibleEl(el)) { out.push(el); }
    }
    return out;
  }

  function center(r) { return { x: r.left + r.width / 2, y: r.top + r.height / 2 }; }

  function firstInView(list) {
    var i, r;
    for (i = 0; i < list.length; i++) {
      r = list[i].getBoundingClientRect();
      if (r.bottom > 0 && r.top < window.innerHeight && r.right > 0 && r.left < window.innerWidth) { return list[i]; }
    }
    return list[0];
  }

  function nearestToCenter() {
    var list = collect(), i, r, c, d, best = null, bd = 1e12;
    var cx = window.innerWidth / 2, cy = window.innerHeight / 2;
    for (i = 0; i < list.length; i++) {
      r = list[i].getBoundingClientRect();
      if (r.bottom < 0 || r.top > window.innerHeight) { continue; }
      c = center(r);
      d = Math.abs(c.y - cy) * 1.6 + Math.abs(c.x - cx) * 0.4;
      if (d < bd) { bd = d; best = list[i]; }
    }
    return best;
  }

  // 页面可以通过 data-nav-up / data-nav-down / data-nav-left / data-nav-right 指定方向键的去向；
  // 值为 "none" 表示该方向明确不移动。返回：元素=目标；null=不移动；undefined=未指定（走默认空间搜索）
  function navHint(el, dir) {
    var sel = '';
    try { sel = (el.getAttribute && el.getAttribute('data-nav-' + dir)) || ''; } catch (e) {}
    if (!sel) { return undefined; }
    if (sel === 'none') { return null; }
    try {
      var t = document.querySelector(sel);
      if (t && t !== el && isVisibleEl(t)) { return t; }
    } catch (e2) {}
    return undefined;
  }

  function pick(dir) {
    var curEl = (cur && document.contains(cur)) ? cur : null;
    var list = collect();
    if (!list.length) { return null; }
    if (!curEl) { return firstInView(list); }
    var hinted = navHint(curEl, dir);
    if (hinted === null) { return null; }
    if (hinted) { return hinted; }
    var cr = curEl.getBoundingClientRect(), cc = center(cr);
    var best = null, bestScore = 1e12, i, el, r, c, dx, dy, main, cross, ov, score;
    for (i = 0; i < list.length; i++) {
      el = list[i];
      if (el === curEl) { continue; }
      r = el.getBoundingClientRect();
      c = center(r);
      dx = c.x - cc.x;
      dy = c.y - cc.y;
      if (dir === 'right') {
        if (dx < 8) { continue; }
        main = dx; cross = Math.abs(dy);
        ov = (Math.min(r.bottom, cr.bottom) - Math.max(r.top, cr.top)) > 0;
      } else if (dir === 'left') {
        if (dx > -8) { continue; }
        main = -dx; cross = Math.abs(dy);
        ov = (Math.min(r.bottom, cr.bottom) - Math.max(r.top, cr.top)) > 0;
      } else if (dir === 'down') {
        if (dy < 8) { continue; }
        main = dy; cross = Math.abs(dx);
        ov = (Math.min(r.right, cr.right) - Math.max(r.left, cr.left)) > 0;
      } else {
        if (dy > -8) { continue; }
        main = -dy; cross = Math.abs(dx);
        ov = (Math.min(r.right, cr.right) - Math.max(r.left, cr.left)) > 0;
      }
      score = main + cross * 2.5 + (ov ? 0 : 4000);
      if (score < bestScore) { bestScore = score; best = el; }
    }
    return best;
  }

  // ---------- 聚焦 / 滚动 ----------
  function ensureVisible(el) {
    var r = el.getBoundingClientRect();
    var h = window.innerHeight, w = window.innerWidth;
    if (r.top < 8 || r.bottom > h - 8 || r.left < 4 || r.right > w - 4) {
      try { el.scrollIntoView({ block: 'center', inline: 'center', behavior: 'auto' }); }
      catch (e) { try { el.scrollIntoView(true); } catch (e2) {} }
    }
  }

  function setCur(el, doScroll) {
    cur = el;
    if (!el) { return; }
    try {
      if (typeof el.focus === 'function') {
        suppressFocus = true;
        try { el.focus({ preventScroll: true }); } catch (e) { el.focus(); }
        suppressFocus = false;
      }
    } catch (e2) { suppressFocus = false; }
    if (doScroll) { ensureVisible(el); }
    drawRing(el);
    if (setCur._t) { window.clearTimeout(setCur._t); }
    setCur._t = window.setTimeout(function () {
      if (cur === el && document.contains(el)) { drawRing(el); }
    }, 120);
  }

  function canScrollDown() {
    var d = document.documentElement, b = document.body;
    var sh = Math.max(d ? d.scrollHeight : 0, b ? b.scrollHeight : 0);
    var se = window.pageYOffset || (d ? d.scrollTop : 0) || 0;
    return sh - se - window.innerHeight > 24;
  }

  function canScrollUp() {
    return (window.pageYOffset || (document.documentElement ? document.documentElement.scrollTop : 0) || 0) > 24;
  }

  /** 判断某坐标（CSS 像素）所在的元素或其祖先滚动容器是否还能向上滚动（虚拟鼠标在顶部边缘按「上」时用） */
  function canScrollUpAt(x, y) {
    if (canScrollUp()) { return true; }
    try {
      var el = (typeof x === 'number' && typeof y === 'number' && isFinite(x) && isFinite(y)) ? document.elementFromPoint(x, y) : null;
      var guard = 0;
      while (el && el !== document.documentElement && el !== document.body && guard < 40) {
        if (el.scrollTop > 2) { return true; }
        try {
          if (el.contentDocument && el.contentDocument.documentElement && el.contentDocument.documentElement.scrollTop > 2) { return true; }
        } catch (e2) {}
        el = el.parentElement;
        guard++;
      }
    } catch (e) {}
    return false;
  }

  function scrollPage(delta) {
    window.scrollBy(0, delta);
    window.setTimeout(function () {
      var el = nearestToCenter();
      if (el) { cur = el; drawRing(el); }
    }, 70);
    return 'scroll';
  }

  // ---------- 对外接口 ----------
  Q.nav = function (dir) {
    active = true;
    if (cur && !document.contains(cur)) { cur = null; }
    var next = pick(dir);
    if (!next) {
      if (dir === 'down' && canScrollDown()) { return scrollPage(Math.max(160, Math.round(window.innerHeight * 0.72))); }
      if (dir === 'up' && canScrollUp()) { return scrollPage(-Math.max(160, Math.round(window.innerHeight * 0.72))); }
      if (!cur) {
        var f = nearestToCenter();
        if (f) { setCur(f, true); return 'move'; }
      }
      return 'none';
    }
    setCur(next, true);
    return 'move';
  };

  Q.focusFirst = function () {
    active = true;
    if (cur && document.contains(cur)) { drawRing(cur); return 'ok'; }
    var list = collect();
    if (!list.length) { return 'none'; }
    setCur(firstInView(list), true);
    return 'ok';
  };

  Q.setActive = function (on) {
    active = !!on;
    if (!active) {
      if (ring) { ring.style.display = 'none'; }
    } else if (cur && document.contains(cur)) {
      drawRing(cur);
    }
    return '1';
  };

  /** 宿主进入/退出虚拟鼠标模式 */
  Q.setCursorMode = function (on) {
    cursorMode = !!on;
    if (cursorMode && ring) { ring.style.display = 'none'; }
    try { document.documentElement.setAttribute('data-qctv-cursor', cursorMode ? '1' : '0'); } catch (e) {}
    return '1';
  };
  Q.isCursorOn = function () { return cursorMode ? '1' : '0'; };

  /** 虚拟鼠标悬停：按坐标在页面上补发鼠标移入/移出事件，让网页的悬停菜单、按钮高亮生效 */
  function fireMouse(el, type, x, y, bubbles) {
    try {
      var ev = document.createEvent('MouseEvents');
      ev.initMouseEvent(type, !!bubbles, true, window, 0, 0, 0, Math.round(x), Math.round(y),
        false, false, false, false, 0, null);
      el.dispatchEvent(ev);
    } catch (e) {}
  }

  Q.hover = function (x, y) {
    if (isDocFullscreen()) { return '0'; }
    var el = null;
    try { el = document.elementFromPoint(x, y); } catch (e) {}
    if (el && el.getAttribute && el.getAttribute('data-qctv')) { el = null; }
    if (el === lastHoverEl) {
      if (el) { fireMouse(el, 'mousemove', x, y, true); }
      return '1';
    }
    if (lastHoverEl && document.contains(lastHoverEl)) {
      fireMouse(lastHoverEl, 'mouseout', x, y, true);
      fireMouse(lastHoverEl, 'mouseleave', x, y, false);
    }
    lastHoverEl = el;
    if (el) {
      fireMouse(el, 'mouseover', x, y, true);
      fireMouse(el, 'mouseenter', x, y, false);
      fireMouse(el, 'mousemove', x, y, true);
    }
    return '1';
  };

  /** 虚拟鼠标在画面顶部边缘按「上」时：宿主先问这里还能不能向上滚；不能滚就改去顶栏 */
  Q.canScrollUp = function (x, y) {
    return canScrollUpAt(x, y) ? '1' : '0';
  };

  Q.ok = function () {
    var el = (cur && document.contains(cur)) ? cur : null;
    if (!el) {
      var list = collect();
      if (list.length) { el = firstInView(list); setCur(el, true); return 'focus'; }
      var v0 = findVideo();
      if (v0) { toggleVideo(v0); return 'video'; }
      return 'none';
    }
    var tag = (el.tagName || '').toUpperCase();
    if (tag === 'INPUT' || tag === 'TEXTAREA' || el.isContentEditable) {
      var tp = (el.getAttribute('type') || 'text').toLowerCase();
      if (tag === 'INPUT' && (tp === 'checkbox' || tp === 'radio' || tp === 'submit' || tp === 'button' || tp === 'reset' || tp === 'range')) {
        try { el.click(); } catch (e) {}
        return 'click';
      }
      if (tag === 'INPUT' && tp === 'file') { return 'none'; }
      lastInput = el;
      native('web:input|' + encodeURIComponent(el.value || '') + '|' + encodeURIComponent(el.getAttribute('placeholder') || ''));
      return 'input';
    }
    if (tag === 'VIDEO') { toggleVideo(el); return 'video'; }
    try {
      el.click();
    } catch (e3) {
      try {
        var ev = document.createEvent('MouseEvents');
        ev.initEvent('click', true, true);
        el.dispatchEvent(ev);
      } catch (e4) {}
    }
    return 'click';
  };

  Q.applyInput = function (text, submit) {
    var el = lastInput;
    if (!el || !document.contains(el)) { return '0'; }
    suppressFocus = true;
    try { el.focus(); } catch (e) {}
    suppressFocus = false;
    try {
      var proto = (el.tagName || '').toUpperCase() === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
      var desc = Object.getOwnPropertyDescriptor(proto, 'value');
      if (desc && desc.set) { desc.set.call(el, text); } else { el.value = text; }
    } catch (e2) { el.value = text; }
    try {
      el.dispatchEvent(new Event('input', { bubbles: true }));
      el.dispatchEvent(new Event('change', { bubbles: true }));
    } catch (e3) {}
    if (submit) {
      try {
        if (el.form && typeof el.form.requestSubmit === 'function') { el.form.requestSubmit(); return '1'; }
      } catch (e4) {}
      try {
        var kd = new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true });
        var kp = new KeyboardEvent('keypress', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true });
        el.dispatchEvent(kd);
        el.dispatchEvent(kp);
      } catch (e5) {}
      try {
        if (el.form && typeof el.form.submit === 'function') { el.form.submit(); return '1'; }
      } catch (e6) {}
    }
    return '1';
  };

  // ---------- 输入框点击桥接（虚拟鼠标点击输入框时弹出宿主输入框） ----------
  /** 找出坐标下面的文本输入框（沿祖先向上找） */
  function pickInputAt(x, y) {
    var el = null;
    try { el = document.elementFromPoint(x, y); } catch (e) { return null; }
    var guard = 0;
    while (el && el !== document.body && el !== document.documentElement && guard < 30) {
      var tag = (el.tagName || '').toUpperCase();
      if (tag === 'INPUT') {
        var tp = (el.getAttribute('type') || 'text').toLowerCase();
        if (tp === 'checkbox' || tp === 'radio' || tp === 'submit' || tp === 'button' || tp === 'reset' || tp === 'range' || tp === 'file') { return null; }
        return el;
      }
      if (tag === 'TEXTAREA' || el.isContentEditable) { return el; }
      el = el.parentElement;
      guard++;
    }
    return null;
  }

  /** 宿主虚拟鼠标点击前先问这里是不是输入框：是就直接弹出青橙TV的输入对话框，返回 '1' */
  Q.tapProbe = function (x, y) {
    var el = pickInputAt(x, y);
    if (!el) { return '0'; }
    lastInput = el;
    native('web:input|' + encodeURIComponent(el.value || '') + '|' + encodeURIComponent(el.getAttribute ? (el.getAttribute('placeholder') || '') : ''));
    return '1';
  };

  // 只有“刚刚真的发生了触摸”才认为是用户点击了输入框；页面自动聚焦、从顶栏返回网页区时 WebView 恢复焦点
  // 都不应该弹出输入框。
  document.addEventListener('touchstart', function () { armAt = new Date().getTime(); }, true);
  document.addEventListener('mousedown', function () { armAt = new Date().getTime(); }, true);
  Q.armClick = function () { armAt = new Date().getTime(); return '1'; };

  document.addEventListener('focusin', function (e) {
    if (suppressFocus) { return; }
    var armed = cursorMode && (new Date().getTime() - armAt < 1200);
    if (!active && !armed) { return; }
    var el = e.target;
    if (!el) { return; }
    var tag = (el.tagName || '').toUpperCase();
    if (tag !== 'INPUT' && tag !== 'TEXTAREA' && !el.isContentEditable) { return; }
    if (tag === 'INPUT') {
      var tp = (el.getAttribute('type') || 'text').toLowerCase();
      if (tp === 'checkbox' || tp === 'radio' || tp === 'submit' || tp === 'button' || tp === 'reset' || tp === 'range' || tp === 'file') { return; }
    }
    lastInput = el;
    try {
      window.setTimeout(function () { try { el.blur(); } catch (e2) {} }, 0);
    } catch (e3) {}
    native('web:input|' + encodeURIComponent(el.value || '') + '|' + encodeURIComponent(el.getAttribute('placeholder') || ''));
  }, true);

  // ---------- 视频 ----------
  function findVideo() {
    if (activeVideo && document.contains(activeVideo)) { return activeVideo; }
    var vs;
    try { vs = document.querySelectorAll('video'); } catch (e) { return null; }
    var best = null, bestArea = 0, i, v, r, area;
    for (i = 0; i < vs.length; i++) {
      v = vs[i];
      try { r = v.getBoundingClientRect(); } catch (e2) { continue; }
      area = r.width * r.height;
      if (area > bestArea && (v.currentSrc || v.src || v.readyState > 0)) { bestArea = area; best = v; }
    }
    if (!best && vs.length) { best = vs[0]; }
    return best;
  }

  function reportMedia(force) {
    if (reportTimer) { window.clearTimeout(reportTimer); reportTimer = null; }
    var v = (activeVideo && document.contains(activeVideo)) ? activeVideo : findVideo();
    var playing = false;
    if (v) {
      try { playing = !v.paused && !v.ended && v.readyState > 2; } catch (e) {}
    }
    var present = !!v;
    var key = (playing ? '1' : '0') + (present ? '1' : '0');
    if (isDocFullscreen()) { return; } // 全屏中不弹 prompt，退出全屏后由 fullscreenchange 触发补报
    if (force || key !== lastReport) {
      lastReport = key;
      native('web:media|' + (playing ? '1' : '0') + '|' + (present ? '1' : '0'));
    }
  }

  function scheduleReport() {
    if (reportTimer) { return; }
    reportTimer = window.setTimeout(function () { reportTimer = null; reportMedia(true); }, 80);
  }

  /** 播放视频；失败时把具体原因提示到电视屏幕上（不再静默失败），网络错误自动重试一次 */
  function playVideo(v) {
    if (!v) { return; }
    function attempt(retried) {
      try {
        var p = v.play();
        if (p && typeof p.catch === 'function') {
          p.catch(function (err) {
            if (!retried && v.error && v.error.code === 2) {
              // MEDIA_ERR_NETWORK：重新加载一次再试
              try { v.load(); } catch (e0) {}
              window.setTimeout(function () { attempt(true); }, 600);
              return;
            }
            var name = (err && err.name) ? err.name : '播放失败';
            var m = (err && err.message) ? ('：' + err.message) : '';
            var tip = '视频播放失败（' + name + m + '）';
            notifyToast(tip.length > 48 ? tip.substring(0, 48) + '…' : tip);
          });
        }
      } catch (e) {
        var msg = (e && e.message) ? e.message : '未知错误';
        notifyToast('视频播放失败：' + msg);
      }
    }
    attempt(false);
  }

  function toggleVideo(v) {
    try {
      if (v.paused || v.ended) {
        playVideo(v);
      } else {
        v.pause();
      }
    } catch (e) {}
  }

  function isFsNow() {
    try { return !!(document.fullscreenElement || document.webkitFullscreenElement); } catch (e) { return false; }
  }

  /** 进入全屏：优先标准 requestFullscreen；若浏览器要求用户手势而直接拒绝，再尝试视频原生全屏作兜底 */
  function doFullscreen(v) {
    if (!v || isFsNow()) { return; }
    var settled = false;
    function fb() {
      if (settled) { return; }
      settled = true;
      try {
        if (v.webkitEnterFullscreen) { v.webkitEnterFullscreen(); }
        else { notifyToast('全屏失败：网页或系统不允许，可点视频自带的放大按钮'); }
      } catch (e) { notifyToast('全屏失败：网页不允许'); }
    }
    var r = null;
    try {
      if (v.requestFullscreen) { r = v.requestFullscreen(); }
      else if (v.webkitRequestFullscreen) { r = v.webkitRequestFullscreen(); }
      else { fb(); return; }
    } catch (e) { fb(); return; }
    if (r && typeof r.then === 'function') {
      r.then(function () { settled = true; }, function () { fb(); });
    } else { settled = true; }
  }

  /**
   * 给宿主的“全屏”指令做手势铺垫：放一个极小的临时按钮并聚焦它，
   * 宿主随后向 WebView 派发真实的 Enter 按键，浏览器会以“用户操作”的身份触发按钮的点击，
   * 这样在电视遥控器/手机遥控里按“全屏”也能进入网页视频全屏（不是无手势脚本调用，不会被拒绝）。
   */
  Q.armFs = function () {
    var v = findVideo();
    if (!v) { return '0'; }
    try {
      var old = document.getElementById('qctvFsArm');
      if (old && old.parentNode) { old.parentNode.removeChild(old); }
      var b = document.createElement('button');
      b.id = 'qctvFsArm';
      b.type = 'button';
      b.textContent = 'fs';
      b.setAttribute('aria-hidden', 'true');
      b.style.cssText = 'position:fixed;left:0;top:0;width:6px;height:6px;opacity:0.01;padding:0;margin:0;border:0;background:#000;z-index:2147483647;';
      b.onclick = function () {
        try { if (b.parentNode) { b.parentNode.removeChild(b); } } catch (e) {}
        doFullscreen(v);
      };
      (document.body || document.documentElement).appendChild(b);
      b.focus();
      window.setTimeout(function () {
        try { if (b.parentNode) { b.parentNode.removeChild(b); } } catch (e) {}
      }, 1500);
      return '1';
    } catch (e) { return '0'; }
  };

  Q.media = function (cmd, arg) {
    var v = findVideo();
    if (!v) { return 'novideo'; }
    try {
      if (cmd === 'toggle') { toggleVideo(v); }
      else if (cmd === 'play') { playVideo(v); }
      else if (cmd === 'pause') { v.pause(); }
      else if (cmd === 'seekback') { v.currentTime = Math.max(0, (v.currentTime || 0) - (arg || 10)); }
      else if (cmd === 'seekfwd') { v.currentTime = (v.currentTime || 0) + (arg || 10); }
      else if (cmd === 'volup') { v.volume = Math.min(1, (v.volume || 0) + 0.1); }
      else if (cmd === 'voldown') { v.volume = Math.max(0, (v.volume || 0) - 0.1); }
      else if (cmd === 'mute') { v.muted = !v.muted; }
      else if (cmd === 'fullscreen') { doFullscreen(v); }
    } catch (e) {}
    return 'ok';
  };

  Q.hasVideo = function () { return findVideo() ? '1' : '0'; };

  document.addEventListener('play', function (e) {
    var t = e.target;
    if (t && (t.tagName || '').toUpperCase() === 'VIDEO') { activeVideo = t; scheduleReport(); }
  }, true);
  document.addEventListener('pause', function (e) {
    var t = e.target;
    if (t && (t.tagName || '').toUpperCase() === 'VIDEO') { scheduleReport(); }
  }, true);
  document.addEventListener('ended', function () { scheduleReport(); }, true);
  document.addEventListener('loadedmetadata', function () { scheduleReport(); }, true);
  document.addEventListener('fullscreenchange', function () { scheduleReport(); });
  document.addEventListener('webkitfullscreenchange', function () { scheduleReport(); });

  window.addEventListener('scroll', function () {
    if (active && !cursorMode && cur && document.contains(cur)) { drawRing(cur); }
  }, true);
  window.addEventListener('resize', function () {
    if (active && !cursorMode && cur && document.contains(cur)) { drawRing(cur); }
  });

  window.setInterval(function () { reportMedia(false); }, 3000);
  window.setTimeout(function () { reportMedia(true); }, 500);

  // ---------- 遥控器确认键 ----------
  // 宿主不再用 evaluateJavascript 调 QCTV.ok()，而是向 WebView 派发真实的 Enter 按键事件。
  // 这样点击动作发生在受信任的 keydown 事件里，网页会获得“用户激活”（user activation），
  // Chromium 才不会把这一页当作“无手势自动跳转”而在返回键时跳过它。
  function isEnterKey(e) {
    var k = e.keyCode || e.which || 0;
    return k === 13 || k === 23; // Enter / DPAD_CENTER
  }
  var lastSubmitKeyAt = 0;
  window.addEventListener('keydown', function (e) {
    if (!isEnterKey(e)) { return; }
    if (e.target && e.target.id === 'qctvFsArm') { return; } // 全屏铺垫按钮：交给浏览器原生 Enter 激活
    var pending = (Q._pendingSubmit !== null && Q._pendingSubmit !== undefined);
    if (!active && !pending) { return; }
    e.preventDefault();
    e.stopPropagation();
    if (e.repeat) { return; }
    if (pending) {
      var t = Q._pendingSubmit;
      Q._pendingSubmit = null;
      lastSubmitKeyAt = new Date().getTime();
      try { Q.applyInput(t, true); } catch (err) {}
      return;
    }
    try { Q.ok(); } catch (err) {}
  }, true);
  window.addEventListener('keypress', function (e) {
    if (!isEnterKey(e)) { return; }
    if (!active && !(new Date().getTime() - lastSubmitKeyAt < 1500)) { return; }
    e.preventDefault();
    e.stopPropagation();
  }, true);
  window.addEventListener('keyup', function (e) {
    if (!isEnterKey(e)) { return; }
    if (!active && !(new Date().getTime() - lastSubmitKeyAt < 1500)) { return; }
    e.preventDefault();
    e.stopPropagation();
  }, true);

  // 宿主输入对话框点“填入并提交”时调用：先记下文本，再由宿主派发真实 Enter 触发提交
  Q.prepareSubmit = function (text) {
    Q._pendingSubmit = (text === null || text === undefined) ? '' : String(text);
    return 'ready';
  };
  Q._pendingSubmit = null;

  // ---------- 网页错误记录与播放诊断（给宿主遥控 diag 指令查询，只在本机局域网可见） ----------
  window.addEventListener('error', function (e) {
    try {
      if (e && e.message) {
        lastJsErr = String(e.message).substring(0, 110) + (e.lineno ? (' @L' + e.lineno) : '');
      }
    } catch (e2) {}
  }, true);
  window.addEventListener('unhandledrejection', function (e) {
    try {
      var r = e && e.reason;
      lastJsErr = 'reject:' + String((r && r.message) ? r.message : r).substring(0, 100);
    } catch (e2) {}
  });

  Q.diag = function () {
    var o = { ver: '1.7', cur: cursorMode ? '1' : '0' };
    try {
      var probe = document.createElement('video');
      o.hls = probe.canPlayType('application/vnd.apple.mpegurl') || '';
      o.mse = (window.MediaSource && MediaSource.isTypeSupported && MediaSource.isTypeSupported('video/mp4; codecs="avc1.42E01E, mp4a.40.2"')) ? '1' : '0';
      o.ua = String(navigator.userAgent || '').substring(0, 100);
      var vs = document.querySelectorAll('video');
      o.n = vs.length;
      var v = (activeVideo && document.contains(activeVideo)) ? activeVideo : findVideo();
      if (v) {
        var bf = [];
        try { for (var i = 0; i < v.buffered.length && i < 2; i++) { bf.push(Math.round(v.buffered.start(i)) + '-' + Math.round(v.buffered.end(i))); } } catch (e1) {}
        o.v = {
          rs: v.readyState, ns: v.networkState, p: v.paused ? 1 : 0,
          ct: isFinite(v.currentTime) ? Math.round(v.currentTime * 10) / 10 : 0,
          d: isFinite(v.duration) ? Math.round(v.duration) : -1,
          w: v.videoWidth || 0, h: v.videoHeight || 0,
          e: v.error ? (v.error.code + ':' + String(v.error.message || '').substring(0, 60)) : '',
          src: String(v.currentSrc || v.src || '').substring(0, 120),
          m: v.muted ? 1 : 0, bf: bf.join(',')
        };
      }
      if (lastToastText) o.tip = lastToastText.substring(0, 90);
      if (lastJsErr) o.jse = lastJsErr.substring(0, 110);
    } catch (e3) { o.de = String(e3); }
    try { return JSON.stringify(o); } catch (e4) { return ''; }
  };

  Q.version = '1.7';
})();