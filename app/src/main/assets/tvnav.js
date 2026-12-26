/*
 * 青橙TV 网页注入脚本（v1.9）：
 *   - 电视遥控器方向键空间导航（焦点框）——用于首页和连接了物理鼠标的网页
 *   - 虚拟鼠标模式辅助：悬停事件模拟 QCTV.hover / 坐标滚动判断 QCTV.canScrollUp / 输入框点击桥接
 *   - 输入框填写增强：contenteditable / role=textbox / 同源 iframe 都支持；QCTV.applyText 供手机遥控远程输入
 *   - 独立滚动 QCTV.scrollAt：鼠标所在弹窗/子窗口优先滚自身，不带动底层页面
 *   - 视频控制 + 播放结束自动连播下一个（兼容通用播放器与常见视频平台）+ 播不了时交给内置播放器兜底
 *   - 自动连播跳到新页面后自动开播（静默 play + 点播放按钮 + 借真实手势强制开播）
 *   - 播放诊断 QCTV.diag()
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

  // ---------- 同源 iframe 深度遍历（v1.9：输入框、视频在 iframe 里也能用） ----------
  function allDocs() {
    var out = [document];
    function walk(doc, depth) {
      if (!doc || depth > 2) { return; }
      var frames;
      try { frames = doc.querySelectorAll('iframe, frame'); } catch (e) { return; }
      for (var i = 0; i < frames.length && i < 20; i++) {
        try {
          var d = frames[i].contentDocument;
          if (d && d.documentElement && out.indexOf(d) < 0) {
            out.push(d);
            walk(d, depth + 1);
          }
        } catch (e1) {}
      }
    }
    walk(document, 0);
    return out;
  }

  function allQuery(sel) {
    var docs = allDocs(), out = [], i, j, nodes;
    for (i = 0; i < docs.length; i++) {
      try { nodes = docs[i].querySelectorAll(sel); } catch (e) { continue; }
      for (j = 0; j < nodes.length; j++) { out.push(nodes[j]); }
    }
    return out;
  }

  function inDoc(el, doc) {
    try { return !!el && !!doc && !!doc.documentElement && doc.documentElement.contains(el); } catch (e) { return false; }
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

  // ---------- 弹窗 / 子窗口独立滚动 ----------
  function isScrollStyle(el, axis) {
    try {
      var s = window.getComputedStyle(el);
      var ov = axis === 'y' ? s.overflowY : s.overflowX;
      return /(auto|scroll|overlay)/.test(String(ov || ''));
    } catch (e) { return false; }
  }

  function isScrollableEl(el, axis) {
    if (!el || el === document.body || el === document.documentElement) { return false; }
    if (!isScrollStyle(el, axis)) { return false; }
    try {
      if (axis === 'y') { return el.scrollHeight > el.clientHeight + 2; }
      return el.scrollWidth > el.clientWidth + 2;
    } catch (e) { return false; }
  }

  function canScrollEl(el, axis, delta) {
    if (!isScrollableEl(el, axis)) { return false; }
    if (axis === 'y') {
      if (delta > 0) { return el.scrollTop + el.clientHeight < el.scrollHeight - 1; }
      if (delta < 0) { return el.scrollTop > 1; }
    } else {
      if (delta > 0) { return el.scrollLeft + el.clientWidth < el.scrollWidth - 1; }
      if (delta < 0) { return el.scrollLeft > 1; }
    }
    return false;
  }

  /** 向上找父节点；遇到 Shadow DOM 时越过 shadow root 回到宿主元素 */
  function parentNodeUp(node) {
    if (!node) { return null; }
    var p = node.parentElement;
    if (p) { return p; }
    try {
      var root = node.getRootNode ? node.getRootNode() : null;
      if (root && root.host) { return root.host; }
    } catch (e) {}
    return null;
  }

  function popupAncestor(el) {
    try {
      var n = el;
      var guard = 0;
      while (n && n !== document.body && n !== document.documentElement && guard < 50) {
        var role = String((n.getAttribute && n.getAttribute('role')) || '').toLowerCase();
        var cls = String(n.className || '') + ' ' + String(n.id || '');
        var tag = String(n.tagName || '').toUpperCase();
        var fixed = false;
        try { fixed = window.getComputedStyle(n).position === 'fixed'; } catch (e1) {}
        if (tag === 'DIALOG' || role === 'dialog' || role === 'alertdialog' || role === 'menu' || role === 'listbox' ||
            /(modal|dialog|popup|popover|dropdown|drawer|popup-window|layer-window|弹窗|弹层|对话框)/i.test(cls) ||
            (fixed && /(layer|overlay|mask|window|panel|box)/i.test(cls))) {
          return n;
        }
        n = parentNodeUp(n);
        guard++;
      }
    } catch (e2) {}
    return null;
  }

  function fireWheel(el, x, y, dx, dy) {
    if (!el || typeof el.dispatchEvent !== 'function') { return false; }
    try {
      var ev;
      if (typeof window.WheelEvent === 'function') {
        ev = new WheelEvent('wheel', {
          view: window, bubbles: true, cancelable: true,
          deltaX: dx, deltaY: dy, deltaMode: 0, clientX: x, clientY: y
        });
      } else {
        ev = document.createEvent('WheelEvent');
        ev.initWheelEvent('wheel', true, true, window, dx, dy, 0, 0, 0, x, y, false, false, false, false);
      }
      el.dispatchEvent(ev);
      return !!ev.defaultPrevented;
    } catch (e) { return false; }
  }

  function pickTopElementAt(doc, x, y) {
    try {
      if (doc.elementsFromPoint) {
        var stack = doc.elementsFromPoint(x, y);
        for (var i = 0; i < stack.length; i++) {
          var c = stack[i];
          if (c && c.getAttribute && c.getAttribute('data-qctv')) { continue; }
          return c;
        }
      }
      if (doc.elementFromPoint) { return doc.elementFromPoint(x, y); }
    } catch (e) {}
    return null;
  }

  function scrollInDoc(doc, win, x, y, dx, dy, onlyInner, depth) {
    if (!doc || !win || depth > 2) { return '0'; }
    var el = pickTopElementAt(doc, x, y);
    if (!el) { return '0'; }
    var tag = String(el.tagName || '').toUpperCase();
    if (tag === 'IFRAME' && depth < 2) {
      try {
        var idoc = el.contentDocument;
        var iwin = el.contentWindow;
        if (idoc && iwin) {
          var ir = el.getBoundingClientRect();
          var sub = scrollInDoc(idoc, iwin, x - ir.left, y - ir.top, dx, dy, onlyInner, depth + 1);
          if (sub === '1' || sub === '2' || sub === '3') { return '1'; }
        }
      } catch (eIf) {}
      // 跨域 iframe 或内部无法由脚本滚动：返回 '0' 交给宿主用真实触摸滑动，绝不顺手把背后的主页面滚走
      return '0';
    }
    var pop = popupAncestor(el);
    var node = el;
    var guard = 0;
    var anyScrollable = false;
    var scrolledEl = null;
    while (node && node !== doc.body && node !== doc.documentElement && guard < 60) {
      var useX = Math.abs(dx) >= Math.abs(dy) && dx !== 0;
      var useY = !useX && dy !== 0;
      var sy = useY && isScrollableEl(node, 'y');
      var sx = useX && isScrollableEl(node, 'x');
      if (sy || sx) {
        anyScrollable = true;
        if (useX && sx && canScrollEl(node, 'x', dx)) { scrolledEl = node; break; }
        if (useY && sy && canScrollEl(node, 'y', dy)) { scrolledEl = node; break; }
      }
      node = parentNodeUp(node);
      guard++;
    }
    if (scrolledEl) {
      var beforeTop = scrolledEl.scrollTop;
      var beforeLeft = scrolledEl.scrollLeft;
      if (fireWheel(el, x, y, dx, dy)) { return '1'; }
      if (Math.abs(scrolledEl.scrollTop - beforeTop) > 0.5 || Math.abs(scrolledEl.scrollLeft - beforeLeft) > 0.5) { return '1'; }
      try {
        if (dy !== 0) { scrolledEl.scrollTop += dy; }
        if (dx !== 0) { scrolledEl.scrollLeft += dx; }
      } catch (e3) {}
      return '1';
    }
    if (anyScrollable) {
      // 内部容器存在但已到边界：吃掉这次滚动，不带动背后的主页面
      return '3';
    }
    if (pop) {
      // 弹窗里没有检测到原生滚动容器：页面自己消费了 wheel 事件才算已处理；
      // 否则返回 '0'，让宿主改用真实触摸滑动（兼容自定义滚动组件、跨域 iframe 弹窗）
      if (fireWheel(el, x, y, dx, dy)) { return '1'; }
      return '0';
    }
    if (onlyInner) { return '0'; }
    var beforeY = win.pageYOffset || (doc.documentElement ? doc.documentElement.scrollTop : 0) || 0;
    var beforeX = win.pageXOffset || (doc.documentElement ? doc.documentElement.scrollLeft : 0) || 0;
    if (fireWheel(el, x, y, dx, dy)) { return '2'; }
    var afterY = win.pageYOffset || (doc.documentElement ? doc.documentElement.scrollTop : 0) || 0;
    var afterX = win.pageXOffset || (doc.documentElement ? doc.documentElement.scrollLeft : 0) || 0;
    if (Math.abs(afterY - beforeY) > 0.5 || Math.abs(afterX - beforeX) > 0.5) { return '2'; }
    try { win.scrollBy(dx, dy); } catch (e4) {}
    return '2';
  }

  function findPointerScrollable(x, y) {
    try {
      var el = pickTopElementAt(document, x, y);
      var node = el;
      var guard = 0;
      while (node && node !== document.body && node !== document.documentElement && guard < 60) {
        if (isScrollableEl(node, 'y') || isScrollableEl(node, 'x')) { return node; }
        node = parentNodeUp(node);
        guard++;
      }
    } catch (e) {}
    return null;
  }

  /** 判断某坐标（CSS 像素）所在的弹窗/子容器是否还能向上滚动（虚拟鼠标在顶部边缘按「上」时用） */
  function canScrollUpAt(x, y) {
    try {
      if (typeof x === 'number' && typeof y === 'number' && isFinite(x) && isFinite(y)) {
        var inner = findPointerScrollable(x, y);
        if (inner) {
          if (isScrollableEl(inner, 'y')) { return inner.scrollTop > 2; }
          if (isScrollableEl(inner, 'x')) { return false; }
        }
        var el = pickTopElementAt(document, x, y);
        if (el && popupAncestor(el)) { return false; }
      }
    } catch (e) {}
    return canScrollUp();
  }

  /** 按坐标滚动：优先滚鼠标下方的弹窗/子窗口，找不到内部滚动容器时才滚主页面。
   *  返回 '1'=滚动了内部容器，'3'=在弹窗/内部容器内已到边界（消费掉，不带动底层页面），
   *       '2'=滚动了主页面，'0'=未处理。*/
  Q.scrollAt = function (x, y, dx, dy) {
    var ddx = Number(dx) || 0;
    var ddy = Number(dy) || 0;
    if (!ddx && !ddy) { return '0'; }
    var r = scrollInDoc(document, window, Number(x) || 0, Number(y) || 0, ddx, ddy, false, 0);
    if (r !== '0') { scrollCount++; scrollLastMode = 'at:' + r; }
    return r;
  };

  /** 只滚动鼠标下方的弹窗/子窗口内部容器；不在内部容器/弹窗内时返回 '0'，交由宿主做触摸滑动 */
  Q.scrollInner = function (x, y, dx, dy) {
    var ddx = Number(dx) || 0;
    var ddy = Number(dy) || 0;
    if (!ddx && !ddy) { return '0'; }
    var r = scrollInDoc(document, window, Number(x) || 0, Number(y) || 0, ddx, ddy, true, 0);
    if (r !== '0') { scrollCount++; scrollLastMode = 'in:' + r; }
    return r;
  };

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
    if (isTextInputEl(el)) {
      openInputBridge(el);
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

  // ---------- 输入框判定与填写（v1.9：支持 input / textarea / contenteditable / role=textbox / iframe） ----------
  function isTextInputEl(el) {
    if (!el || !el.tagName) { return false; }
    var tag = String(el.tagName || '').toUpperCase();
    if (tag === 'TEXTAREA') { return !el.disabled && !el.readOnly; }
    if (tag === 'INPUT') {
      var tp = (el.getAttribute('type') || 'text').toLowerCase();
      if (tp === 'checkbox' || tp === 'radio' || tp === 'submit' || tp === 'button' || tp === 'reset' ||
          tp === 'range' || tp === 'file' || tp === 'hidden' || tp === 'image') { return false; }
      return !el.disabled && !el.readOnly;
    }
    try { if (el.isContentEditable) { return true; } } catch (e) {}
    var role = '';
    try { role = String(el.getAttribute('role') || '').toLowerCase(); } catch (e2) {}
    if (role === 'textbox' || role === 'searchbox' || role === 'combobox') {
      // 有些站点把真实 input 藏在假输入框里面
      return true;
    }
    return false;
  }

  function inputValueOf(el) {
    if (!el) { return ''; }
    try {
      var tag = String(el.tagName || '').toUpperCase();
      if (tag === 'INPUT' || tag === 'TEXTAREA') { return String(el.value || ''); }
      return String(el.innerText !== undefined && el.innerText !== null ? el.innerText : (el.textContent || ''));
    } catch (e) { return ''; }
  }

  function placeholderOf(el) {
    if (!el || !el.getAttribute) { return ''; }
    try {
      var s = el.getAttribute('placeholder') || el.getAttribute('aria-label') || el.getAttribute('data-placeholder') ||
        el.getAttribute('name') || el.getAttribute('title') || '';
      return String(s).substring(0, 60);
    } catch (e) { return ''; }
  }

  function openInputBridge(el) {
    lastInput = el;
    native('web:input|' + encodeURIComponent(inputValueOf(el)) + '|' + encodeURIComponent(placeholderOf(el)));
  }

  function winOf(el) {
    try { return (el && el.ownerDocument && el.ownerDocument.defaultView) || window; } catch (e) { return window; }
  }

  function fireEnterKey(el) {
    try {
      var win = winOf(el);
      var doc = el.ownerDocument || document;
      var kd = new win.KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true });
      var kp = new win.KeyboardEvent('keypress', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, charCode: 13, bubbles: true, cancelable: true });
      el.dispatchEvent(kd);
      if (!kd.defaultPrevented) { el.dispatchEvent(kp); }
      var ku = new win.KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true });
      el.dispatchEvent(ku);
    } catch (e) {
      try {
        var w2 = winOf(el);
        var ev = (el.ownerDocument || document).createEvent('KeyboardEvent');
        ev.initKeyboardEvent('keydown', true, true, w2, 'Enter', 0);
        el.dispatchEvent(ev);
      } catch (e2) {}
    }
  }

  function dispatchInputEvents(el, text) {
    try {
      var win = winOf(el);
      var ev;
      try {
        ev = new win.InputEvent('input', { bubbles: true, cancelable: false, inputType: 'insertText', data: text });
      } catch (e0) {
        ev = new win.Event('input', { bubbles: true });
      }
      el.dispatchEvent(ev);
      el.dispatchEvent(new win.Event('change', { bubbles: true }));
    } catch (e1) {}
  }

  function setNativeValue(el, text) {
    var tag = String(el.tagName || '').toUpperCase();
    var win = winOf(el);
    var proto = tag === 'TEXTAREA' ? win.HTMLTextAreaElement.prototype : win.HTMLInputElement.prototype;
    var desc = Object.getOwnPropertyDescriptor(proto, 'value');
    if (desc && desc.set) { desc.set.call(el, text); } else { el.value = text; }
  }

  /** 把文字填进指定输入框并派发事件；submit=true 时触发提交 */
  function applyToInput(el, text, submit) {
    if (!el) { return '0'; }
    var val = (text === null || text === undefined) ? '' : String(text);
    var tag = String(el.tagName || '').toUpperCase();
    var isCE = false;
    try { isCE = !!el.isContentEditable; } catch (e) {}
    // 假输入框（role=textbox 的 div）：优先找里面真实可编辑元素
    if (tag !== 'INPUT' && tag !== 'TEXTAREA' && !isCE) {
      try {
        var inner = el.querySelector && el.querySelector('input:not([type=hidden]),textarea,[contenteditable="true"],[contenteditable=""]');
        if (inner) {
          el = inner;
          tag = String(el.tagName || '').toUpperCase();
          try { isCE = !!el.isContentEditable; } catch (e2) {}
        }
      } catch (e3) {}
    }
    suppressFocus = true;
    try { el.focus(); } catch (e) {}
    suppressFocus = false;
    if (tag === 'INPUT' || tag === 'TEXTAREA') {
      try { setNativeValue(el, val); } catch (e4) { try { el.value = val; } catch (e5) {} }
      try { if (el.setSelectionRange) { el.setSelectionRange(val.length, val.length); } } catch (e6) {}
      dispatchInputEvents(el, val);
    } else if (isCE) {
      var doc = el.ownerDocument || document;
      var inserted = false;
      try {
        var win = winOf(el);
        var range = doc.createRange();
        range.selectNodeContents(el);
        var sel = win.getSelection ? win.getSelection() : null;
        if (sel) { sel.removeAllRanges(); sel.addRange(range); }
        if (val !== '') {
          try { inserted = !!doc.execCommand('insertText', false, val); } catch (e7) { inserted = false; }
          if (!inserted || String(el.textContent || '').replace(/\u200b/g, '') !== val) {
            if (!inserted) { try { el.textContent = val; } catch (e8) {} }
          }
        } else {
          try { doc.execCommand('delete', false, null); } catch (e9) {}
          if (String(el.textContent || '') !== '') { try { el.textContent = ''; } catch (e10) {} }
        }
      } catch (e11) {
        try { el.textContent = val; } catch (e12) {}
      }
      dispatchInputEvents(el, val);
    } else {
      return '0';
    }
    if (submit) {
      var done = false;
      try {
        if (el.form && typeof el.form.requestSubmit === 'function') {
          el.form.requestSubmit();
          done = true;
        }
      } catch (e13) {}
      if (!done) {
        fireEnterKey(el);
        try { if (el.form && typeof el.form.submit === 'function') { el.form.submit(); } } catch (e14) {}
      }
    }
    return '1';
  }

  Q.applyInput = function (text, submit) {
    var el = lastInput;
    if (!el || !inDoc(el, el.ownerDocument || document)) { return '0'; }
    return applyToInput(el, text, !!submit);
  };

  /** 手机遥控 / 外部输入：填进最近点过的输入框；没有的话找当前聚焦的或页面第一个可见输入框 */
  Q.applyText = function (text, submit) {
    var el = lastInput;
    if (el && inDoc(el, el.ownerDocument || document)) { return applyToInput(el, text, !!submit); }
    var docs = allDocs(), i;
    for (i = 0; i < docs.length; i++) {
      var ae = null;
      try { ae = docs[i].activeElement; } catch (e0) {}
      if (ae && isTextInputEl(ae) && isVisibleEl(ae)) { return applyToInput(ae, text, !!submit); }
    }
    var cands = allQuery('input, textarea, [contenteditable="true"], [contenteditable=""], [role="textbox"], [role="searchbox"]');
    for (i = 0; i < cands.length; i++) {
      if (isTextInputEl(cands[i]) && isVisibleEl(cands[i])) { return applyToInput(cands[i], text, !!submit); }
    }
    return '0';
  };

  // ---------- 输入框点击桥接（虚拟鼠标点击输入框时弹出宿主输入框） ----------
  /** 在指定文档里找出坐标下面的文本输入框（支持同源 iframe 递归） */
  function pickInputInDoc(doc, x, y, depth) {
    var el = null;
    try {
      if (doc.elementsFromPoint) {
        var stack = doc.elementsFromPoint(x, y);
        for (var k = 0; k < stack.length; k++) {
          var c = stack[k];
          if (c && c.getAttribute && c.getAttribute('data-qctv')) { continue; }
          el = c;
          break;
        }
      }
      if (!el) { el = doc.elementFromPoint(x, y); }
    } catch (e) { el = null; }
    if (!el) { return null; }
    var tag0 = String(el.tagName || '').toUpperCase();
    if (tag0 === 'IFRAME' || tag0 === 'FRAME') {
      if (depth < 2) {
        try {
          var idoc = el.contentDocument;
          if (idoc) {
            var ir = el.getBoundingClientRect();
            var sub = pickInputInDoc(idoc, x - ir.left, y - ir.top, depth + 1);
            if (sub) { return sub; }
          }
        } catch (eIf) {}
      }
      return null;
    }
    var node = el, guard = 0;
    while (node && node !== doc.body && node !== doc.documentElement && guard < 30) {
      if (isTextInputEl(node)) { return node; }
      node = node.parentElement;
      guard++;
    }
    return null;
  }

  function pickInputAt(x, y) {
    return pickInputInDoc(document, x, y, 0);
  }

  /** 宿主虚拟鼠标点击前先问这里是不是输入框：是就直接弹出青橙TV的输入对话框，返回 '1' */
  Q.tapProbe = function (x, y) {
    var el = pickInputAt(x, y);
    if (!el) { return '0'; }
    openInputBridge(el);
    return '1';
  };

  // 只有“刚刚真的发生了触摸”才认为是用户点击了输入框；页面自动聚焦、从顶栏返回网页区时 WebView 恢复焦点
  // 都不应该弹出输入框。
  Q.armClick = function () { armAt = new Date().getTime(); return '1'; };

  function onFocusIn(e) {
    if (suppressFocus) { return; }
    var armed = cursorMode && (new Date().getTime() - armAt < 1200);
    if (!active && !armed) { return; }
    var el = e.target;
    if (!el || !isTextInputEl(el)) { return; }
    lastInput = el;
    try {
      var w = winOf(el);
      w.setTimeout(function () { try { el.blur(); } catch (e2) {} }, 0);
    } catch (e3) {}
    openInputBridge(el);
  }

  // ---------- 视频（v1.9：主文档 + 同源 iframe；播不了时自动交给内置播放器兜底） ----------
  function activeVideoAlive() {
    try { return !!activeVideo && inDoc(activeVideo, activeVideo.ownerDocument || document); } catch (e) { return false; }
  }

  function findVideo() {
    if (activeVideoAlive()) { return activeVideo; }
    var vs = allQuery('video');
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

  function videoSrcOf(v) {
    if (!v) { return ''; }
    try {
      var s = String(v.currentSrc || v.src || '');
      if (s) { return s; }
      var srcs = v.querySelectorAll ? v.querySelectorAll('source') : [];
      for (var i = 0; i < srcs.length; i++) { if (srcs[i].src) { return String(srcs[i].src); } }
    } catch (e) {}
    return '';
  }

  function videoAreaOf(v) {
    try { var r = v.getBoundingClientRect(); return r.width * r.height; } catch (e) { return 0; }
  }

  var lastVideoFailSrc = '';
  var lastVideoFailAt = 0;
  var nativeAskedAt = 0;
  var nativeFallbackCount = 0;

  /** 网页内核播放失败：把视频直链交给内置播放器；只有 blob: 地址时让宿主用捕获到的 m3u8/mp4 直链兜底 */
  function reportVideoFail(v, reason) {
    try {
      if (isDocFullscreen()) { return; }
      var area = videoAreaOf(v);
      if (area < 36000) { return; } // 忽略小广告/预览小窗
      var now = new Date().getTime();
      var src = videoSrcOf(v);
      if (src && src === lastVideoFailSrc && now - lastVideoFailAt < 8000) { return; }
      lastVideoFailSrc = src;
      lastVideoFailAt = now;
      var title = '';
      try { title = String(document.title || '').substring(0, 60); } catch (e0) {}
      if (src && /^https?:/i.test(src)) {
        nativeFallbackCount++;
        notifyToast('网页内核不支持该视频，已用内置播放器打开');
        native('web:player|' + encodeURIComponent(src) + '|' + encodeURIComponent(title));
      } else if (now - nativeAskedAt > 6000) {
        nativeAskedAt = now;
        nativeFallbackCount++;
        notifyToast('网页播放器不兼容，正在尝试内置播放器…');
        native('web:neednative|1');
      }
    } catch (e) {}
  }

  function onMediaError(e) {
    var t = e && e.target;
    if (!t) { return; }
    var tag = String(t.tagName || '').toUpperCase();
    if (tag !== 'VIDEO') { return; }
    var code = 0;
    try { code = t.error ? t.error.code : 0; } catch (e0) {}
    if (code === 2) { return; } // 网络错误交给 playVideo 重试
    reportVideoFail(t, 'err' + code);
  }

  /** 返回当前视频的可直接播放直链（非 blob）；找不到返回 '' */
  Q.videoSrc = function () {
    var v = activeVideoAlive() ? activeVideo : findVideo();
    var s = videoSrcOf(v);
    if (s && /^https?:/i.test(s)) { return s; }
    var vs = allQuery('video');
    for (var i = 0; i < vs.length; i++) {
      var s2 = videoSrcOf(vs[i]);
      if (s2 && /^https?:/i.test(s2)) { return s2; }
    }
    return '';
  };

  /** 主动用内置播放器播放当前视频（手机“内置播放器”按钮 / 菜单） */
  Q.playNative = function () {
    var s = Q.videoSrc();
    if (s) {
      native('web:player|' + encodeURIComponent(s) + '|' + encodeURIComponent(String(document.title || '').substring(0, 60)));
    } else {
      native('web:neednative|1');
    }
    return '1';
  };

  function reportMedia(force) {
    if (reportTimer) { window.clearTimeout(reportTimer); reportTimer = null; }
    var v = activeVideoAlive() ? activeVideo : findVideo();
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
            if (name === 'NotSupportedError') {
              // 格式不支持：直接交给内置播放器兜底，不弹失败提示
              try { reportVideoFail(v, 'notsup'); } catch (e9) {}
              return;
            }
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

  // ---------- 视频播放结束自动连播下一个（通用播放器 + 主流视频平台适配） ----------
  var autoNextOn = true;
  var autoNextTimer = null;
  var autoNextBusyUntil = 0;
  var autoNextCount = 0;
  var autoNextFailCount = 0;
  var autoNextLastMode = '';
  var autoNextLastAt = 0;
  var autoNextPending = null;
  var autoNextResumeTimer = null;
  var autoNextResumed = '';
  var scrollCount = 0;
  var scrollLastMode = '';

  function hostIs(re) {
    try { return re.test(String(location.hostname || '').toLowerCase()); } catch (e) { return false; }
  }

  function absUrl(href) {
    try { return new URL(href, location.href).href; } catch (e) { return String(href || ''); }
  }

  function elDisabled(el) {
    if (!el) { return true; }
    try {
      if (el.disabled) { return true; }
      if (el.getAttribute && (el.getAttribute('aria-disabled') === 'true' || el.getAttribute('data-disabled') === 'true')) { return true; }
      var cls = String(el.className || '');
      if (/(^|\s)(disabled|is-disabled|btn-disabled)(\s|$)/i.test(cls)) { return true; }
    } catch (e) {}
    return false;
  }

  function elUsable(el, allowTransparent) {
    if (!el || elDisabled(el)) { return false; }
    if (!el.getBoundingClientRect) { return false; }
    if (el.getAttribute && el.getAttribute('data-qctv')) { return false; }
    var tag = String(el.tagName || '').toUpperCase();
    if (tag === 'HTML' || tag === 'BODY' || tag === 'SCRIPT' || tag === 'STYLE') { return false; }
    if (el.getAttribute && el.getAttribute('aria-hidden') === 'true') { return false; }
    var r;
    try { r = el.getBoundingClientRect(); } catch (e1) { return false; }
    if (r.width < 3 || r.height < 3) { return false; }
    var s;
    try { s = window.getComputedStyle(el); } catch (e2) { s = null; }
    if (s) {
      if (s.display === 'none' || s.visibility === 'hidden' || s.visibility === 'collapse') { return false; }
      var op = parseFloat(s.opacity);
      if (!isNaN(op) && op < 0.05 && !allowTransparent) { return false; }
      if (s.pointerEvents === 'none' && !allowTransparent) { return false; }
    }
    return true;
  }

  function closestTag(el, tagNames, maxUp) {
    var n = el, guard = 0;
    var set = {};
    for (var i = 0; i < tagNames.length; i++) { set[tagNames[i]] = true; }
    while (n && n !== document.body && n !== document.documentElement && guard <= (maxUp || 6)) {
      if (set[String(n.tagName || '').toUpperCase()]) { return n; }
      n = n.parentElement;
      guard++;
    }
    return null;
  }

  function nearestClickable(el) {
    return closestTag(el, ['A', 'BUTTON', 'INPUT', 'SUMMARY'], 5) || el;
  }

  function clickElement(el) {
    if (!el) { return false; }
    var tag = String(el.tagName || '').toUpperCase();
    try {
      if (tag === 'A' && el.getAttribute && el.getAttribute('target') === '_blank') {
        el.setAttribute('target', '_self');
      }
    } catch (e0) {}
    try {
      if (tag === 'A' || tag === 'BUTTON' || tag === 'INPUT' || tag === 'SUMMARY') {
        el.click();
        return true;
      }
    } catch (e1) {}
    var r;
    try { r = el.getBoundingClientRect(); } catch (e2) {}
    var x = r ? Math.round(r.left + r.width / 2) : 0;
    var y = r ? Math.round(r.top + r.height / 2) : 0;
    fireMouse(el, 'mouseover', x, y, true);
    fireMouse(el, 'mousemove', x, y, true);
    fireMouse(el, 'mousedown', x, y, true);
    fireMouse(el, 'mouseup', x, y, true);
    fireMouse(el, 'click', x, y, true);
    return true;
  }

  function markAutoNextNav() {
    try { window.sessionStorage.setItem('qctvAutoNext', String(new Date().getTime())); } catch (e) {}
  }

  function findFirstUsable(selectors, allowTransparent) {
    for (var i = 0; i < selectors.length; i++) {
      var nodes;
      try { nodes = document.querySelectorAll(selectors[i]); } catch (e) { continue; }
      for (var j = 0; j < nodes.length && j < 8; j++) {
        if (elUsable(nodes[j], allowTransparent)) { return nodes[j]; }
      }
    }
    return null;
  }

  function videoRect() {
    var v = findVideo();
    if (!v) { return null; }
    try { return v.getBoundingClientRect(); } catch (e) { return null; }
  }

  function rectDistanceToVideo(r) {
    var vr = videoRect();
    if (!vr || !r) { return 600; }
    var dx = 0, dy = 0;
    if (r.right < vr.left) { dx = vr.left - r.right; }
    else if (r.left > vr.right) { dx = r.left - vr.right; }
    if (r.bottom < vr.top) { dy = vr.top - r.bottom; }
    else if (r.top > vr.bottom) { dy = r.top - vr.bottom; }
    return Math.sqrt(dx * dx + dy * dy);
  }

  function playerAncestors() {
    var v = findVideo();
    var list = [];
    var n = v;
    var guard = 0;
    while (n && n !== document.body && guard < 6) {
      list.push(n);
      n = n.parentElement;
      guard++;
      if (list.length >= 5) { break; }
    }
    return list;
  }

  function nearPlayer(el) {
    var list = playerAncestors();
    var n = el;
    var guard = 0;
    while (n && n !== document.body && guard < 8) {
      for (var i = 0; i < list.length; i++) {
        if (n === list[i]) { return true; }
      }
      n = n.parentElement;
      guard++;
    }
    return false;
  }

  // 央视网节目单：li.cur 的下一兄弟 li 中的 .text a（与央视官方播放器 nextUl 逻辑一致）
  // 桌面版模板的播放列表在 #bofang（第一列）/ #jingcai（第二列）/ #scrollbar0N 月份面板里，
  // H5 版才是 #playlist_sj；#tabNav02 的月份标签也是 li.cur，不能泛匹配 li.cur。
  var CCTV_PLAYLIST_SELECTORS = [
    '#bofang li.cur',
    '#playlist_sj li.cur',
    '#playlist_sj2 li.cur',
    '[id*="playlist"] li.cur',
    '[class*="playlist"] li.cur',
    '[class*="videolist"] li.cur',
    '.md_liebiao li.cur',
    '[id^="scrollbar"] li.cur',
    '#jingcai li.cur'
  ];

  function isRealHref(el) {
    if (!el) { return false; }
    var tag = String(el.tagName || '').toUpperCase();
    if (tag !== 'A') { return true; }
    var raw = '';
    try { raw = String(el.getAttribute('href') || '').trim(); } catch (e) {}
    if (!raw) { return false; }
    if (raw.charAt(0) === '#' || /^javascript:/i.test(raw)) { return false; }
    return true;
  }

  function nextInCctvList(item, requireUsable) {
    var sib = item ? item.nextElementSibling : null;
    var guard = 0;
    while (sib && guard < 4) {
      var a = null;
      try { a = sib.querySelector('.text a[href], a[href], button, [role="button"]'); } catch (e1) {}
      if (a && isRealHref(a) && (!requireUsable || elUsable(a, true))) { return a; }
      sib = sib.nextElementSibling;
      guard++;
    }
    return null;
  }

  function findCctvNext() {
    for (var s = 0; s < CCTV_PLAYLIST_SELECTORS.length; s++) {
      var curList;
      try { curList = document.querySelectorAll(CCTV_PLAYLIST_SELECTORS[s]); } catch (e0) { curList = []; }
      for (var i = 0; i < curList.length; i++) {
        var cur = curList[i];
        try {
          if (!elUsable(cur, true)) { continue; }
          var nxt = nextInCctvList(cur, true);
          if (nxt) { return nxt; }
        } catch (e2) {}
      }
    }
    // 模板二「往期节目」等列表不给当前项加 cur：按当前页面地址反查当前条目，再取它的下一项
    var hrefNow = '';
    try { hrefNow = absUrl(String(location.href || '')).split('#')[0]; } catch (e3) { hrefNow = ''; }
    if (!hrefNow) { return null; }
    var items;
    try {
      items = document.querySelectorAll('#bofang li, #jingcai li, [id^="scrollbar"] li, #playlist_sj li, #playlist_sj2 li, .md_liebiao li, [class*="videolist"] li, [class*="playlist"] li');
    } catch (e4) { items = []; }
    var max = Math.min(items.length, 500);
    for (var k = 0; k < max; k++) {
      var li = items[k];
      var a0 = null;
      try { a0 = li.querySelector('.text a[href], a[href]'); } catch (e5) { a0 = null; }
      if (!a0 || !isRealHref(a0)) { continue; }
      var h = '';
      try { h = absUrl(String(a0.getAttribute('href') || '')).split('#')[0]; } catch (e6) { h = ''; }
      if (h !== hrefNow) { continue; }
      var nxt2 = nextInCctvList(li, false);
      if (nxt2) { return nxt2; }
    }
    return null;
  }

  var PLATFORM_NEXT_SELECTORS = [
    '.ytp-next-button',
    '.bpx-player-ctrl-next',
    '.bilibili-player-video-btn-next',
    '.squirtle-video-next',
    '.xgplayer-playswitch-next',
    '.xgplayer-controls .xgplayer-playswitch-next',
    '.txp_btn_next',
    '.txpcontrol_next',
    '.iqp-btn-next',
    '.qy-player-next',
    '.ykp-next',
    '.h5player-next',
    '.mgtv-btn-next',
    '.prism-next-button',
    '[data-testid="next-button"]',
    '[data-testid="next-episode"]',
    '[data-testid="next-video"]',
    '[data-e2e="arrow-right"]',
    '[data-e2e="video-next"]',
    '[class*="next-episode"]',
    '[class*="nextEpisode"]',
    '[class*="next-video"]',
    '[class*="nextVideo"]',
    '[class*="next-btn"]',
    '[class*="nextBtn"]',
    '[class*="btn-next"]',
    '.player-next',
    '[aria-label*="下一集"]',
    '[title*="下一集"]',
    '[aria-label*="下一期"]',
    '[title*="下一期"]',
    '[aria-label*="下一个"]',
    '[title*="下一个"]'
  ];

  var NEXT_BAD_RE = /(上一|前一|previous|prev\b|自动连播|自动播放|连播|循环|重播|回放|重新播放|从头|弹幕|倍速|清晰度|下一集预告|预告|花絮|片花|精彩片段|广告|关闭|取消|返回|首页|上一页|下一页|next\s*page|first|last)/i;
  var NEXT_STRONG_RE = /(下一集|下一期|下一话|下一回|下一部|下一个视频|下一视频|下一首|下一曲|下集|next\s*episode|next\s*video|next\s*up|watch\s*next|play\s*next)/i;
  var NEXT_WEAK_RE = /^(下一|下一条|next|next\s*»|next\s*>)$/i;

  function labelOf(el) {
    var parts = [];
    try { parts.push(el.getAttribute('aria-label') || ''); } catch (e1) {}
    try { parts.push(el.getAttribute('title') || ''); } catch (e2) {}
    try { parts.push(el.getAttribute('data-title') || ''); } catch (e3) {}
    var txt = '';
    try { txt = String(el.textContent || '').replace(/\s+/g, ' ').trim(); } catch (e4) {}
    if (txt.length > 0 && txt.length <= 40) { parts.push(txt); }
    return parts.join(' ').trim();
  }

  function findLabelNext() {
    var nodes;
    try {
      nodes = document.querySelectorAll('button, a, [role="button"], [role="link"], [aria-label], [title], [class*="next"], [id*="next"], [data-testid*="next"], [data-e2e*="next"]');
    } catch (e) { return null; }
    var cands = [];
    var max = Math.min(nodes.length, 900);
    for (var i = 0; i < max; i++) {
      var el = nodes[i];
      if (!el || (el.getAttribute && (el.getAttribute('data-qctv') || el.getAttribute('aria-hidden') === 'true'))) { continue; }
      var label = labelOf(el);
      var cls = String(el.className || '') + ' ' + String(el.id || '') + ' ' +
        String(el.getAttribute ? (el.getAttribute('data-testid') || el.getAttribute('data-e2e') || '') : '');
      var clsNext = /(next[-_]?(episode|video|btn|button|item|play)|btn[-_]?next|nextBtn|next-video|nextEpisode)/i.test(cls);
      if (!label && !clsNext) { continue; }
      if (label && NEXT_BAD_RE.test(label)) { continue; }
      if (/下一页|next\s*page/i.test(label)) { continue; }
      var strong = label && NEXT_STRONG_RE.test(label);
      var weak = label && NEXT_WEAK_RE.test(label);
      if (!strong && !weak && !clsNext) { continue; }
      if (!elUsable(el, !!clsNext)) { continue; }
      var score = 0;
      if (strong) { score += 14; }
      if (weak) { score += 6; }
      if (clsNext) { score += 5; }
      if (nearPlayer(el)) { score += 10; }
      var r;
      try { r = el.getBoundingClientRect(); } catch (e3) { continue; }
      var d = rectDistanceToVideo(r);
      if (d < 260) { score += 7; }
      else if (d < 520) { score += 3; }
      var tag = String(el.tagName || '').toUpperCase();
      if (tag === 'BUTTON' || tag === 'A') { score += 2; }
      if (r.bottom > 0 && r.top < window.innerHeight && r.right > 0 && r.left < window.innerWidth) { score += 3; }
      cands.push({ el: el, score: score });
    }
    if (!cands.length) { return null; }
    cands.sort(function (a, b) { return b.score - a.score; });
    if (cands[0].score < 10) { return null; }
    return cands[0].el;
  }

  var CN_DIGIT = { '零': 0, '一': 1, '二': 2, '两': 2, '三': 3, '四': 4, '五': 5, '六': 6, '七': 7, '八': 8, '九': 9 };
  function cnToNum(s) {
    if (!s) { return 0; }
    if (/^\d+$/.test(s)) { return parseInt(s, 10); }
    var total = 0, num = 0;
    for (var i = 0; i < s.length; i++) {
      var ch = s.charAt(i);
      if (ch === '百') { total += (num || 1) * 100; num = 0; }
      else if (ch === '十') { total += (num || 1) * 10; num = 0; }
      else if (CN_DIGIT[ch] !== undefined) { num = CN_DIGIT[ch]; }
      else { return 0; }
    }
    return total + num;
  }

  function parseEpisodeNumber(text) {
    var t = String(text || '').replace(/\s+/g, ' ');
    if (!t) { return 0; }
    var m = t.match(/第\s*([0-9]{1,4}|[零一二两三四五六七八九十百]{1,6})\s*[集期话回部]/);
    if (m) {
      var n1 = cnToNum(m[1]);
      if (n1 > 0) { return n1; }
    }
    m = t.match(/(?:EP|Episode|Ep\.?|No\.?)\s*[-_.]?\s*(\d{1,4})/i);
    if (m) { return parseInt(m[1], 10); }
    return 0;
  }

  function pageTitleText() {
    var parts = [];
    try { parts.push(document.title || ''); } catch (e1) {}
    var hs;
    try { hs = document.querySelectorAll('h1, h2, h3, [class*="video-title"], [class*="videoTitle"], [class*="program-title"]'); } catch (e2) { hs = []; }
    for (var i = 0; i < hs.length && i < 12; i++) {
      var tx = String(hs[i].textContent || '').replace(/\s+/g, ' ').trim();
      if (tx && tx.length <= 120) { parts.push(tx); }
    }
    return parts.join(' ');
  }

  function findCurrentItemNext() {
    var curNodes;
    try {
      curNodes = document.querySelectorAll('li.cur, li.current, li.active, li.playing, li.selected, [role="option"][aria-selected="true"], [aria-current="true"], [aria-current="page"]');
    } catch (e) { return null; }
    var best = null, bestScore = 0;
    var max = Math.min(curNodes.length, 40);
    for (var i = 0; i < max; i++) {
      var cur = curNodes[i];
      if (!cur) { continue; }
      var item = cur;
      var tag = String(item.tagName || '').toUpperCase();
      if (tag !== 'LI' && tag !== 'OPTION') {
        var li = closestTag(cur, ['LI', 'OPTION'], 3);
        if (!li) { continue; }
        item = li;
      }
      var parent = item.parentElement;
      if (!parent) { continue; }
      var siblings = parent.children;
      if (!siblings || siblings.length < 2) { continue; }
      var next = item.nextElementSibling;
      var guard = 0;
      var nextClick = null;
      while (next && guard < 4) {
        try {
          var a = next.querySelector('a[href], button, [role="button"], [role="option"]');
          if (a && elUsable(a, false)) { nextClick = nearestClickable(a); break; }
          if (elUsable(next, false) && /^(A|BUTTON|LI|DIV)$/i.test(String(next.tagName || ''))) {
            if (next.tagName === 'LI' && !next.querySelector('a,button,[role="button"]')) {
              // li with click listener: allow only if it has onclick/role or short text
              if ((next.getAttribute('onclick') || next.getAttribute('role')) && elUsable(next, false)) { nextClick = next; break; }
            } else { nextClick = nearestClickable(next); break; }
          }
        } catch (e1) {}
        next = next.nextElementSibling;
        guard++;
      }
      if (!nextClick) { continue; }
      var nextTxt = labelOf(nextClick) || String(next.textContent || '').replace(/\s+/g, ' ').trim();
      if (nextTxt && NEXT_BAD_RE.test(nextTxt)) { continue; }
      var pCls = String(parent.className || '') + ' ' + String(parent.id || '') + ' ' +
        String((parent.parentElement && (parent.parentElement.className || '')) || '');
      if (/(tabnav|tab-nav|tabs|pagination|pager|breadcrumb|navbar|menu)/i.test(pCls) &&
          !/(playlist|episode|series|program|videolist|选集|剧集|节目单)/i.test(pCls)) { continue; }
      var score = 0;
      if (/(playlist|episode|series|program|选集|剧集|节目单|list)/i.test(pCls)) { score += 12; }
      var curTxt = String(item.textContent || '').replace(/\s+/g, ' ').trim();
      var epLike = 0;
      var sibCount = Math.min(siblings.length, 40);
      for (var k = 0; k < sibCount; k++) {
        if (parseEpisodeNumber(String(siblings[k].textContent || '')) > 0) { epLike++; }
      }
      if (epLike >= 2) { score += 12; }
      if (parseEpisodeNumber(curTxt) > 0) { score += 4; }
      if (parseEpisodeNumber(nextTxt) > 0) { score += 4; }
      var rr;
      try { rr = item.getBoundingClientRect(); } catch (e2) { rr = null; }
      if (rr) {
        var d = rectDistanceToVideo(rr);
        if (d < 300) { score += 7; }
        else if (d < 650) { score += 3; }
      }
      if (score >= 12 && score > bestScore) { bestScore = score; best = nextClick; }
    }
    return best;
  }

  function findEpisodeNumberNext() {
    var curEp = parseEpisodeNumber(pageTitleText());
    if (!curEp) {
      var cur = findFirstUsable(['li.cur', 'li.current', 'li.active', 'li.playing', '[aria-current="true"]'], false);
      if (cur) { curEp = parseEpisodeNumber(String(cur.textContent || '')); }
    }
    if (!curEp || curEp < 1) { return null; }
    var target = curEp + 1;
    var nodes;
    try { nodes = document.querySelectorAll('a, button, [role="button"], li, [class*="episode"] div, [class*="playlist"] div'); } catch (e) { return null; }
    var best = null, bestScore = 0;
    var max = Math.min(nodes.length, 900);
    for (var i = 0; i < max; i++) {
      var el = nodes[i];
      if (!el) { continue; }
      var tag = String(el.tagName || '').toUpperCase();
      var txt = labelOf(el);
      if (!txt) {
        try { txt = String(el.textContent || '').replace(/\s+/g, ' ').trim(); } catch (e1) { txt = ''; }
      }
      if (!txt || txt.length > 90) { continue; }
      if (NEXT_BAD_RE.test(txt)) { continue; }
      var ep = parseEpisodeNumber(txt);
      if (ep !== target) { continue; }
      var clickEl = tag === 'LI' ? (nearestClickable(el.querySelector('a[href], button, [role="button"]') || el)) : nearestClickable(el);
      if (!clickEl || !elUsable(clickEl, false)) { continue; }
      var r;
      try { r = clickEl.getBoundingClientRect(); } catch (e2) { continue; }
      var score = 0;
      var d = rectDistanceToVideo(r);
      if (d < 300) { score += 8; }
      else if (d < 700) { score += 4; }
      if (tag === 'A' || tag === 'BUTTON') { score += 3; }
      if (elUsable(clickEl, false)) { score += 3; }
      if (score > bestScore) { bestScore = score; best = clickEl; }
    }
    if (best && bestScore >= 6) { return best; }
    return null;
  }

  function isFeedSite() {
    return hostIs(/(^|\.)(douyin\.com|iesdouyin\.com|tiktok\.com|kuaishou\.com|gifshow\.com|xiaohongshu\.com|weibo\.com|weibo\.cn)$/);
  }

  function sendArrowDown() {
    var target = document.activeElement || document.body || document.documentElement;
    if (!target) { return false; }
    try {
      var ev;
      if (typeof window.KeyboardEvent === 'function') {
        ev = new KeyboardEvent('keydown', { key: 'ArrowDown', code: 'ArrowDown', keyCode: 40, which: 40, bubbles: true, cancelable: true, view: window });
      } else {
        ev = document.createEvent('KeyboardEvent');
        ev.initKeyboardEvent('keydown', true, true, window, 'ArrowDown', 0);
      }
      try { Object.defineProperty(ev, 'keyCode', { get: function () { return 40; } }); } catch (e0) {}
      try { Object.defineProperty(ev, 'which', { get: function () { return 40; } }); } catch (e1) {}
      target.dispatchEvent(ev);
      try { (document.body || document.documentElement).dispatchEvent(ev); } catch (e2) {}
      return true;
    } catch (e3) { return false; }
  }

  function findNextAction() {
    var host = '';
    try { host = String(location.hostname || '').toLowerCase(); } catch (e) {}
    var cctv = host === 'cctv.com' || /\.cctv\.com$/.test(host) || host === 'cctv.cn' || /\.cctv\.cn$/.test(host) ||
      host === 'cctv.com.cn' || /\.cctv\.com\.cn$/.test(host) || host === 'cntv.cn' || /\.cntv\.cn$/.test(host);
    if (cctv) {
      var ce = findCctvNext();
      if (ce) { return { el: ce, mode: 'cctv-list' }; }
    }
    var pe = findFirstUsable(PLATFORM_NEXT_SELECTORS, true);
    if (pe) { return { el: pe, mode: 'platform' }; }
    var listEl = findCurrentItemNext();
    if (listEl) { return { el: listEl, mode: 'playlist' }; }
    var epEl = findEpisodeNumberNext();
    if (epEl) { return { el: epEl, mode: 'episode-num' }; }
    var labEl = findLabelNext();
    if (labEl) { return { el: labEl, mode: 'label' }; }
    if (isFeedSite()) { return { feed: true, mode: 'feed-arrow' }; }
    return null;
  }

  function autoNextStillValid(p) {
    if (!autoNextOn || !p) { return false; }
    try {
      if (location.href !== p.url) { return false; }
    } catch (e0) { return false; }
    try {
      if (p.video && document.contains(p.video)) {
        var nowSrc = String(p.video.currentSrc || p.video.src || '');
        if (nowSrc !== p.src) { return false; }
        if (!p.video.paused) { return false; }
      } else if (p.video) {
        return false;
      }
      var vs = document.querySelectorAll('video');
      for (var i = 0; i < vs.length; i++) {
        var v = vs[i];
        if (!v.paused && !v.ended && v.readyState > 1) { return false; }
      }
    } catch (e1) { return false; }
    return true;
  }

  function trySilentPlay(v) {
    if (!v) { return; }
    try {
      var pr = v.play();
      if (pr && typeof pr.catch === 'function') { pr.catch(function () {}); }
    } catch (e) {}
  }

  function findPlayButtonNearPlayer() {
    var sels = [
      '.ytp-large-play-button', '.bpx-player-ctrl-play', '.bilibili-player-video-btn-start',
      '.vjs-big-play-button', '.xgplayer-start', '.prism-big-play-btn',
      '.iqp-btn-play', '.txp_play_btn', '.ykp-btn-play', '.mgtv-play-btn',
      '.play-button', '.play-btn', '[class*="big-play"]', '[aria-label*="播放"]'
    ];
    for (var i = 0; i < sels.length; i++) {
      var nodes;
      try { nodes = document.querySelectorAll(sels[i]); } catch (e) { continue; }
      for (var j = 0; j < nodes.length && j < 6; j++) {
        var el = nodes[j];
        if (!elUsable(el, true)) { continue; }
        var r;
        try { r = el.getBoundingClientRect(); } catch (e1) { continue; }
        if (nearPlayer(el) || rectDistanceToVideo(r) < 320) { return el; }
      }
    }
    return null;
  }

  /** 借一次“真实用户手势”：放一个隐形按钮并聚焦，宿主派发真实 Enter 点击它 → 在用户手势里强制开播。
   *  解决“自动跳到下一集后，站点播放器必须点一下播放按钮才播”的问题（v1.1.7）。 */
  function armPlayGesture() {
    try {
      var old = document.getElementById('qctvPlayArm');
      if (old && old.parentNode) { old.parentNode.removeChild(old); }
      var b = document.createElement('button');
      b.id = 'qctvPlayArm';
      b.type = 'button';
      b.textContent = 'play';
      b.setAttribute('aria-hidden', 'true');
      b.style.cssText = 'position:fixed;left:0;top:0;width:6px;height:6px;opacity:0.01;padding:0;margin:0;border:0;background:#000;z-index:2147483647;';
      b.onclick = function () {
        try { if (b.parentNode) { b.parentNode.removeChild(b); } } catch (e) {}
        forcePlayAll();
      };
      (document.body || document.documentElement).appendChild(b);
      try { b.focus(); } catch (e0) {}
      native('web:armplay|1');
      window.setTimeout(function () {
        try { if (b.parentNode) { b.parentNode.removeChild(b); } } catch (e) {}
      }, 1600);
    } catch (e) {}
  }

  function forcePlayAll() {
    var v = activeVideoAlive() ? activeVideo : findVideo();
    if (!v) { return; }
    trySilentPlay(v);
    var btn = findPlayButtonNearPlayer();
    if (btn) { try { clickElement(btn); } catch (e0) {} }
    trySilentPlay(v);
  }

  var AUTO_RESUME_MS = 45000;

  function waitAutoPlayAfterNext() {
    if (autoNextResumeTimer) { window.clearTimeout(autoNextResumeTimer); autoNextResumeTimer = null; }
    var start = new Date().getTime();
    var lastBtnClickAt = 0;
    var lastArmAt = 0;
    function tick() {
      autoNextResumeTimer = null;
      var now = new Date().getTime();
      if (now - start > AUTO_RESUME_MS) { return; }
      var v = activeVideoAlive() ? activeVideo : findVideo();
      if (v && !v.paused && !v.ended && v.readyState > 1) {
        autoNextResumed = '1';
        autoNextLastMode = autoNextLastMode + '+auto';
        try { window.sessionStorage.removeItem('qctvAutoNext'); } catch (e0) {}
        return; // 已经自动播起来了
      }
      if (!v) {
        // 新页面还在加载播放器，继续等
        autoNextResumeTimer = window.setTimeout(tick, 450);
        return;
      }
      var rs = 0, ended = false, loop = false;
      try { rs = v.readyState || 0; ended = !!v.ended; loop = !!v.loop; } catch (e1) {}
      if (!ended && !loop) {
        // ① 静默 play()：宿主已关闭“需要用户手势”，多数站点直接成功
        trySilentPlay(v);
        // ② 点播放按钮 / 点视频画面（很多自定义播放器监听点击切换播放）
        if (now - lastBtnClickAt > 800) {
          lastBtnClickAt = now;
          var btn = findPlayButtonNearPlayer();
          if (btn) {
            try { clickElement(btn); } catch (e2) {}
          } else if (rs >= 1) {
            try {
              if (v.paused && !ended) {
                var r = v.getBoundingClientRect();
                fireMouse(v, 'mousedown', r.left + r.width / 2, r.top + r.height / 2, true);
                fireMouse(v, 'mouseup', r.left + r.width / 2, r.top + r.height / 2, true);
                fireMouse(v, 'click', r.left + r.width / 2, r.top + r.height / 2, true);
                try { v.click(); } catch (e3) {}
              }
            } catch (e4) {}
          }
          trySilentPlay(v);
        }
        // ③ 还是没播：借真实用户手势再强制开播一次
        var stillPaused = true;
        try { stillPaused = v.paused && !v.ended; } catch (e5) {}
        if (stillPaused && now - lastArmAt > 2200) {
          lastArmAt = now;
          armPlayGesture();
        }
      }
      autoNextResumeTimer = window.setTimeout(tick, 450);
    }
    tick();
  }

  /** 宿主在新页面 onPageFinished 时调用：自动连播跳到新页面后自动开播（跨域名也有效） */
  Q.resumeAutoplay = function () {
    if (!autoNextOn) { return '0'; }
    autoNextResumed = '1';
    window.setTimeout(function () { waitAutoPlayAfterNext(); }, 150);
    return '1';
  };

  function startAutoNextResumeIfNeeded() {
    var ts = 0;
    try {
      var raw = window.sessionStorage.getItem('qctvAutoNext');
      if (raw) { ts = parseInt(raw, 10) || 0; }
    } catch (e) { ts = 0; }
    var now = new Date().getTime();
    if (ts > 0 && now - ts >= -2000 && now - ts < 30000) {
      autoNextResumed = '1';
      window.setTimeout(function () { waitAutoPlayAfterNext(); }, 300);
    }
  }

  function runAutoNextAttempt(p) {
    autoNextTimer = null;
    if (!p || autoNextPending !== p) { return; }
    if (!autoNextStillValid(p)) { autoNextPending = null; return; }
    var now = new Date().getTime();
    if (now < autoNextBusyUntil) { return; }
    var action = findNextAction();
    if (action) {
      autoNextPending = null;
      autoNextBusyUntil = now + 6000;
      markAutoNextNav();
      var ok = false;
      if (action.feed) { ok = sendArrowDown(); }
      else if (action.el && action.el.tagName) { ok = clickElement(action.el); }
      else if (action.el && action.el.nodeType) {
        // 文本级跳转（例如直接拿到 href 链接）
        try { ok = clickElement(nearestClickable(action.el)); } catch (e0) { ok = false; }
      }
      if (ok) {
        autoNextCount++;
        autoNextLastMode = action.mode || 'click';
        autoNextLastAt = now;
        notifyToast('已自动播放下一个');
        // 通知宿主“刚点了下一集”：如果会跳转到新页面，宿主在新页面加载后调用 QCTV.resumeAutoplay()
        try { native('web:autonext|1'); } catch (eN) {}
        window.setTimeout(waitAutoPlayAfterNext, 600);
        try {
          window.setTimeout(function () {
            try { window.sessionStorage.removeItem('qctvAutoNext'); } catch (e1) {}
          }, 30000);
        } catch (e2) {}
      }
      return;
    }
    p.attempts++;
    if (p.attempts < 3) {
      autoNextTimer = window.setTimeout(function () { runAutoNextAttempt(p); }, 1400);
    } else {
      autoNextFailCount++;
      autoNextLastMode = 'none';
      autoNextLastAt = now;
      autoNextPending = null;
    }
  }

  function handleEndedVideo(v) {
    if (!autoNextOn) { return; }
    var now = new Date().getTime();
    if (now < autoNextBusyUntil) { return; }
    if (!v || v.loop) { return; }
    if (autoNextPending && autoNextPending.url === location.href) { return; }
    autoNextPending = {
      url: location.href,
      at: now,
      attempts: 0,
      video: v,
      src: String(v.currentSrc || v.src || '')
    };
    if (autoNextTimer) { window.clearTimeout(autoNextTimer); }
    var p = autoNextPending;
    autoNextTimer = window.setTimeout(function () { runAutoNextAttempt(p); }, 1600);
  }

  /** 手动立刻触发一次自动连播（调试/手机遥控 diag 命令用） */
  Q.autoNextNow = function () {
    var action = findNextAction();
    if (!action) { autoNextLastMode = 'none'; autoNextLastAt = new Date().getTime(); return 'none'; }
    markAutoNextNav();
    var ok = false;
    if (action.feed) { ok = sendArrowDown(); }
    else if (action.el) { ok = clickElement(action.el); }
    if (ok) {
      autoNextCount++;
      autoNextLastMode = action.mode || 'click';
      autoNextLastAt = new Date().getTime();
      autoNextBusyUntil = autoNextLastAt + 6000;
      notifyToast('已自动播放下一个');
      return action.mode || 'ok';
    }
    return 'none';
  };

  /** 开关自动连播（'0' / 0 / false 关闭） */
  Q.setAutoNext = function (on) {
    autoNextOn = !(on === 0 || on === '0' || on === false || on === 'false');
    if (!autoNextOn) {
      if (autoNextTimer) { window.clearTimeout(autoNextTimer); autoNextTimer = null; }
      autoNextPending = null;
    }
    return autoNextOn ? '1' : '0';
  };

  // ---------- 网页 <select> 下拉菜单：用大屏友好的自定义菜单替代系统原生下拉（v1.1.9） ----------
  // 系统原生下拉是独立弹窗，电视虚拟鼠标（叠在 Activity 窗口里）够不到它；这里在网页内画一个
  // 固定居中的大列表，虚拟鼠标/手机触控板/方向键都能点到。
  var selectOverlay = null;
  function closeSelectMenu() {
    if (selectOverlay && selectOverlay.parentNode) {
      try { selectOverlay.parentNode.removeChild(selectOverlay); } catch (e) {}
    }
    selectOverlay = null;
  }
  function openSelectMenu(sel) {
    closeSelectMenu();
    var opts = [];
    try {
      for (var i = 0; i < sel.options.length; i++) {
        var o = sel.options[i];
        if (!o || o.disabled) continue;
        opts.push({ idx: i, label: String(o.label || o.textContent || o.text || '').replace(/\s+/g, ' ').replace(/^\s+|\s+$/g, '') });
      }
    } catch (e0) {}
    if (!opts.length) return;
    var root = document.createElement('div');
    root.id = 'qctv-select-overlay';
    root.setAttribute('style', 'position:fixed;left:0;top:0;right:0;bottom:0;z-index:2147483647;background:rgba(0,0,0,0.66);display:flex;align-items:center;justify-content:center;font-family:"PingFang SC","Microsoft YaHei",sans-serif;');
    var panel = document.createElement('div');
    panel.setAttribute('style', 'width:min(76vw,660px);max-height:80vh;display:flex;flex-direction:column;background:#0d242a;border:2px solid #2a6672;border-radius:16px;overflow:hidden;box-shadow:0 16px 48px rgba(0,0,0,0.6);');
    var head = document.createElement('div');
    head.textContent = '请选择';
    head.setAttribute('style', 'padding:16px 22px;font-size:24px;font-weight:bold;color:#ff8a3d;border-bottom:1px solid #1b4a54;flex:none;');
    panel.appendChild(head);
    var list = document.createElement('div');
    list.setAttribute('style', 'overflow-y:auto;flex:1;-webkit-overflow-scrolling:touch;');
    for (var k = 0; k < opts.length; k++) {
      (function (op) {
        var row = document.createElement('div');
        var isSel = op.idx === sel.selectedIndex;
        row.textContent = (isSel ? '● ' : '　') + (op.label || '（空）');
        row.setAttribute('style', 'padding:16px 22px;font-size:23px;line-height:1.35;color:' + (isSel ? '#ff8a3d' : '#eaf6f4') + ';font-weight:' + (isSel ? 'bold' : 'normal') + ';border-bottom:1px solid #15373e;cursor:pointer;word-break:break-all;');
        row.addEventListener('click', function (ev) {
          ev.preventDefault();
          ev.stopPropagation();
          try {
            sel.selectedIndex = op.idx;
            sel.dispatchEvent(new Event('input', { bubbles: true }));
            sel.dispatchEvent(new Event('change', { bubbles: true }));
          } catch (e1) {}
          closeSelectMenu();
        });
        list.appendChild(row);
      })(opts[k]);
    }
    panel.appendChild(list);
    var foot = document.createElement('div');
    foot.textContent = '取消';
    foot.setAttribute('style', 'padding:15px 22px;text-align:center;font-size:22px;color:#9fc4c4;background:#0a1e23;border-top:1px solid #1b4a54;flex:none;cursor:pointer;');
    foot.addEventListener('click', function (ev) {
      ev.preventDefault();
      ev.stopPropagation();
      closeSelectMenu();
    });
    panel.appendChild(foot);
    root.appendChild(panel);
    (document.body || document.documentElement).appendChild(root);
    // 注意：不要在遮罩上做“点空白关闭”——触屏点 select 后浏览器还会补发一次 click，
    // 正好会落在刚出现的遮罩上，菜单会瞬间被关掉。取消请点底部「取消」按钮。
    selectOverlay = root;
  }
  function onSelectIntercept(e) {
    var t = e && e.target;
    var sel = null;
    while (t && t !== document) {
      try {
        if (t.tagName && String(t.tagName).toUpperCase() === 'SELECT') { sel = t; break; }
      } catch (x) {}
      t = t.parentNode;
    }
    if (!sel) return;
    e.preventDefault();
    e.stopPropagation();
    if (e.type === 'mousedown' || e.type === 'touchstart') {
      try { e.stopImmediatePropagation(); } catch (x2) {}
      openSelectMenu(sel);
    }
  }

  // ---------- 各文档（主文档 + 同源 iframe）统一绑定事件（v1.9） ----------
  var boundDocs = [];
  function onVideoEvent(e, type) {
    var t = e && e.target;
    if (!t || String(t.tagName || '').toUpperCase() !== 'VIDEO') { return; }
    if (type === 'play') {
      activeVideo = t;
      scheduleReport();
    } else if (type === 'pause') {
      scheduleReport();
    } else if (type === 'ended') {
      scheduleReport();
      try { handleEndedVideo(t); } catch (e0) {}
    }
  }
  function bindDoc(doc) {
    if (!doc || boundDocs.indexOf(doc) >= 0) { return; }
    boundDocs.push(doc);
    try {
      doc.addEventListener('touchstart', function () { armAt = new Date().getTime(); }, true);
      doc.addEventListener('mousedown', function () { armAt = new Date().getTime(); }, true);
      try {
        doc.addEventListener('touchstart', onSelectIntercept, true);
        doc.addEventListener('mousedown', onSelectIntercept, true);
        doc.addEventListener('click', onSelectIntercept, true);
      } catch (eSel) {}
      doc.addEventListener('focusin', onFocusIn, true);
      doc.addEventListener('error', onMediaError, true);
      doc.addEventListener('play', function (e) { onVideoEvent(e, 'play'); }, true);
      doc.addEventListener('pause', function (e) { onVideoEvent(e, 'pause'); }, true);
      doc.addEventListener('ended', function (e) { onVideoEvent(e, 'ended'); }, true);
      doc.addEventListener('loadedmetadata', function () { scheduleReport(); }, true);
      var w = null;
      try { w = doc.defaultView; } catch (e1) {}
      if (w && w !== window && !w.__qctvBound) {
        w.__qctvBound = true;
        try { w.addEventListener('fullscreenchange', function () { scheduleReport(); }); } catch (e2) {}
        try { w.addEventListener('webkitfullscreenchange', function () { scheduleReport(); }); } catch (e3) {}
      }
    } catch (e4) {}
  }
  function scanDocs() {
    var docs = allDocs();
    for (var i = 0; i < docs.length; i++) { bindDoc(docs[i]); }
  }
  scanDocs();
  bindDoc(document);

  document.addEventListener('fullscreenchange', function () { scheduleReport(); });
  document.addEventListener('webkitfullscreenchange', function () { scheduleReport(); });

  window.addEventListener('scroll', function () {
    if (active && !cursorMode && cur && document.contains(cur)) { drawRing(cur); }
  }, true);
  window.addEventListener('resize', function () {
    if (active && !cursorMode && cur && document.contains(cur)) { drawRing(cur); }
  });

  window.setInterval(function () { if (!document.hidden) { reportMedia(false); } }, 3000);
  window.setInterval(function () { if (!document.hidden) { try { scanDocs(); } catch (e) {} } }, 1500);
  document.addEventListener('visibilitychange', function () {
    if (!document.hidden) { try { reportMedia(false); } catch (e) {} }
  });
  window.setTimeout(function () { reportMedia(true); }, 500);
  try { startAutoNextResumeIfNeeded(); } catch (eStart) {}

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
    if (e.target && (e.target.id === 'qctvFsArm' || e.target.id === 'qctvPlayArm')) { return; } // 全屏/自动开播铺垫按钮：交给浏览器原生 Enter 激活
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
    var o = { ver: '1.9', cur: cursorMode ? '1' : '0' };
    try {
      o.an = autoNextOn ? '1' : '0';
      o.anc = autoNextCount;
      o.anf = autoNextFailCount;
      o.anm = autoNextLastMode;
      o.anr = autoNextResumed;
      o.nf = nativeFallbackCount;
      o.docs = allDocs().length;
      o.sc = scrollCount;
      o.scm = scrollLastMode;
      var probe = document.createElement('video');
      o.hls = probe.canPlayType('application/vnd.apple.mpegurl') || '';
      o.mse = (window.MediaSource && MediaSource.isTypeSupported && MediaSource.isTypeSupported('video/mp4; codecs="avc1.42E01E, mp4a.40.2"')) ? '1' : '0';
      o.ua = String(navigator.userAgent || '').substring(0, 100);
      var vs = allQuery('video');
      o.n = vs.length;
      var v = activeVideoAlive() ? activeVideo : findVideo();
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

  Q.version = '1.9';
})();