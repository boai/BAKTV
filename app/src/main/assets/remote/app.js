(function () {
  var BASE = location.pathname.charAt(location.pathname.length - 1) === "/" ? location.pathname : location.pathname + "/";
  var state = null, results = [], filter = "all", tab = "pick", searchTimer = null, busy = false, loadSeq = 0, nasFolderParent = null, nasFolderCurrent = "", nasFolderList = [];
  var SOURCE = { NAS: "NAS", LOCAL: "本机", ONLINE: "在线", BUILTIN: "内置" };
  function el(id) { return document.getElementById(id); }
  function esc(v) {
    return String(v == null ? "" : v).replace(/[&<>"']/g, function (c) {
      return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c];
    });
  }
  function fmt(ms) {
    ms = Math.max(0, ms | 0);
    var s = Math.floor(ms / 1000), m = Math.floor(s / 60);
    return (m < 10 ? "0" : "") + m + ":" + ((s % 60) < 10 ? "0" : "") + (s % 60);
  }
  function toast(msg) {
    var t = el("toast");
    t.textContent = msg;
    t.classList.add("show");
    clearTimeout(t._timer);
    t._timer = setTimeout(function () { t.classList.remove("show"); }, 1800);
  }
  function api(path, body) {
    var opts = { headers: { Accept: "application/json" } };
    if (body !== undefined) {
      opts.method = "POST";
      opts.headers["Content-Type"] = "application/json";
      opts.body = JSON.stringify(body);
    }
    return fetch(BASE + path, opts).then(function (r) {
      return r.json().then(function (j) {
        if (!r.ok || j.ok === false) throw new Error(j.error || ("HTTP " + r.status));
        return j;
      });
    });
  }
  function sourceBadge(s) { return '<span class="badge">' + (SOURCE[s] || s) + "</span>"; }

  function renderNow() {
    if (!state) return;
    var now = state.now || {}, song = now.song;
    var hasSong = !!song;
    el("nowTitle").textContent = hasSong ? song.title : "等待点歌";
    el("nowArtist").innerHTML = hasSong
      ? esc(song.artist) + sourceBadge(song.source)
      : "在下面搜索并点歌，电视会立即播放";
    var pct = now.durationMs > 0 ? Math.min(100, now.positionMs / now.durationMs * 100) : 0;
    el("progress").style.width = pct + "%";
    el("pos").textContent = fmt(now.positionMs || 0);
    el("dur").textContent = fmt(now.durationMs || 0);
    el("btnToggle").textContent = now.status === "PLAYING" ? "暂停" : (now.status === "PAUSED" ? "继续" : "播放");
    el("btnToggle").disabled = !hasSong;
    el("btnRestart").disabled = !hasSong;
    el("btnNext").disabled = !hasSong && !(state.counts && state.counts.queue);
    var multi = (now.audioTracks || []).length > 1;
    el("btnMelody").disabled = !hasSong;
    el("btnMelody").textContent = multi
      ? ("音轨 " + ((now.audioTrackIndex || 0) + 1) + "/" + now.audioTracks.length)
      : (now.melodyEnabled ? "切到伴唱" : "切到原唱");
    el("connState").textContent = state.counts ? "已连接电视" : "连接中…";
    el("connCount").textContent = state.counts ? ("曲库 " + state.counts.all + " 首 · 已点 " + state.counts.queue + " 首") : "";
    el("queueBadge").textContent = state.counts && state.counts.queue ? "(" + state.counts.queue + ")" : "";
    renderQueue();
    renderNasStatus();
  }

  function renderQueue() {
    if (!state) return;
    var list = el("queueList"), q = state.queue || [];
    if (!q.length) {
      list.innerHTML = '<div class="empty">还没有点歌。<br>在「点歌」里搜索，点「点歌」加入。</div>';
      return;
    }
    var html = "";
    q.forEach(function (item, i) {
      var s = item.song;
      html += '<div class="qrow">' +
        '<div class="qnum">' + (i + 1) + "</div>" +
        '<div class="qmeta"><div class="title">' + esc(s.title) + '</div><div class="sub">' + esc(s.artist) + " · " + (SOURCE[s.source] || s.source) + "</div></div>" +
        '<div class="qops">' +
          '<button type="button" data-q="top" data-id="' + item.entryId + '">顶</button>' +
          '<button type="button" data-q="up" data-id="' + item.entryId + '">↑</button>' +
          '<button type="button" data-q="down" data-id="' + item.entryId + '">↓</button>' +
          '<button type="button" data-q="remove" data-id="' + item.entryId + '">删</button>' +
        "</div></div>";
    });
    list.innerHTML = html;
  }

  function localTime(iso) {
    if (!iso) return "";
    var d = new Date(iso);
    if (isNaN(d.getTime())) return String(iso).substring(0, 16).replace("T", " ");
    function p(v) { return (v < 10 ? "0" : "") + v; }
    return d.getFullYear() + "-" + p(d.getMonth() + 1) + "-" + p(d.getDate()) + " " + p(d.getHours()) + ":" + p(d.getMinutes());
  }

  function renderNasStatus() {
    if (!state) return;
    var n = state.nas || {};
    var text;
    if (n.scanning) {
      text = "正在扫描… 已遍历 <b>" + (n.directories || 0) + "</b> 个目录，发现 <b>" + (n.found || 0) + "</b> 首";
    } else if (n.error) {
      text = "扫描失败：<b>" + esc(n.error) + "</b>";
    } else if (n.found) {
      text = "NAS 曲库 <b>" + n.found + "</b> 首" + (n.scannedAt ? " · 上次扫描 " + esc(localTime(n.scannedAt)) : "");
    } else {
      text = "未配置 NAS。填局域网 NAS 地址并点「浏览文件夹」选择目录后保存即可扫描。";
    }
    el("nasStatus").innerHTML = text;
    var c = state.catalog || {};
    el("catalogStatus").innerHTML = c.updating
      ? "正在更新在线目录…"
      : (c.error ? ("更新失败：<b>" + esc(c.error) + "</b>") : ("开放曲库 <b>" + (c.count || 0) + "</b> 首"));
    var im = state.import || {};
    if (im.downloading) { el("importStatus").innerHTML = "正在导入：<b>" + esc(im.message || "下载中") + "</b>"; }
    else if (im.error) { el("importStatus").innerHTML = "<b>" + esc(im.error) + "</b>"; }
    else if (im.message) { el("importStatus").innerHTML = esc(im.message); }
  }

  function renderResults() {
    var list = el("results");
    if (!results.length) {
      list.innerHTML = '<div class="empty">没有找到歌曲。<br>试试更短的歌名、歌手，或切换筛选。</div>';
      return;
    }
    var queued = {};
    ((state && state.queue) || []).forEach(function (item) {
      var id = item.song && item.song.id;
      if (id) queued[id] = (queued[id] || 0) + 1;
    });
    var html = "";
    results.forEach(function (s) {
      var n = queued[s.id] || 0;
      var label = n > 0 ? (n > 1 ? "已点 ×" + n : "已点 ✓") : "点歌";
      html += '<div class="row">' +
        '<div class="code">' + esc(s.code) + "</div>" +
        '<div class="meta"><div class="title">' + esc(s.title) + '</div><div class="sub">' + esc(s.artist) + " · " + (SOURCE[s.source] || s.source) + (s.durationSec ? " · " + fmt(s.durationSec * 1000) : "") + "</div></div>" +
        '<button class="' + (n > 0 ? "play" : "add") + '" type="button" data-add="' + s.id + '">' + label + "</button>" +
        "</div>";
    });
    list.innerHTML = html;
  }

  function load() {
    var q = el("q").value.trim();
    var seq = ++loadSeq;
    var note = el("onlineStatus");
    var path = (filter === "all" || q) ? "api/search?q=" + encodeURIComponent(q) : "api/library?filter=" + encodeURIComponent(filter);
    if (filter !== "all" && !q) path = "api/library?filter=" + encodeURIComponent(filter);
    api(path).then(function (r) {
      if (seq !== loadSeq) return;
      results = r.songs || [];
      if (filter !== "all" && q) {
        results = results.filter(function (s) { return String(s.source).toLowerCase() === filter; });
      }
      renderResults();
      var allowOnline = q && (filter === "all" || filter === "online");
      if (!allowOnline) { note.textContent = ""; return; }
      note.textContent = "正在在线搜索 KTV 曲库…";
      api("api/online-search?q=" + encodeURIComponent(q)).then(function (o) {
        if (seq !== loadSeq) return;
        var seen = {};
        results.forEach(function (s) { seen[s.id] = true; });
        (o.songs || []).forEach(function (s) {
          if (!seen[s.id]) { seen[s.id] = true; results.push(s); }
        });
        if (filter !== "all") {
          results = results.filter(function (s) { return String(s.source).toLowerCase() === filter; });
        }
        renderResults();
        if (o.error) {
          note.innerHTML = '<span style="color:#ffb84d">' + esc(o.error) + "</span>";
        } else if (o.songs && o.songs.length) {
          note.textContent = "在线找到 " + o.songs.length + " 首" + (o.keyword ? "（" + o.keyword + "）" : "");
        } else {
          note.textContent = "在线未找到结果，可换个歌名或拼音再试";
        }
      }).catch(function (e) {
        if (seq !== loadSeq) return;
        note.innerHTML = '<span style="color:#ffb84d">在线搜索失败：' + esc(e.message) + "</span>";
      });
    }).catch(function (e) {
      if (seq !== loadSeq) return;
      note.textContent = "";
      toast(e.message);
    });
  }

  function refresh() {
    api("api/state").then(function (s) {
      state = s;
      renderNow();
      if (results.length) renderResults();
    }).catch(function () { el("connState").textContent = "连接断开"; });
  }

  function action(name, value) {
    if (busy) return;
    busy = true;
    api("api/player", { action: name, value: value }).then(refresh)
      .catch(function (e) { toast(e.message); })
      .finally(function () { busy = false; });
  }

  el("btnToggle").onclick = function () { action("toggle"); };
  el("btnNext").onclick = function () { action("next"); };
  el("btnRestart").onclick = function () { action("restart"); };
  el("btnMelody").onclick = function () { action("melody"); };
  el("btnClearQueue").onclick = function () {
    if (confirm("清空已点队列？")) api("api/queue/action", { action: "clear" }).then(refresh);
  };
  el("btnClear").onclick = function () { el("q").value = ""; load(); };
  el("q").oninput = function () { clearTimeout(searchTimer); searchTimer = setTimeout(load, 260); };
  el("q").onkeydown = function (e) {
    if (e.key === "Enter") { clearTimeout(searchTimer); load(); el("q").blur(); }
  };

  document.querySelectorAll(".tabs button").forEach(function (btn) {
    btn.onclick = function () {
      tab = btn.getAttribute("data-tab");
      document.querySelectorAll(".tabs button").forEach(function (b) { b.classList.toggle("active", b === btn); });
      el("tab-pick").hidden = tab !== "pick";
      el("tab-queue").hidden = tab !== "queue";
      el("tab-nas").hidden = tab !== "nas";
    };
  });

  document.querySelectorAll("#chips button").forEach(function (btn) {
    btn.onclick = function () {
      filter = btn.getAttribute("data-filter");
      document.querySelectorAll("#chips button").forEach(function (b) { b.classList.toggle("active", b === btn); });
      load();
    };
  });

  el("results").addEventListener("click", function (e) {
    var btn = e.target.closest("button[data-add]");
    if (!btn) return;
    var id = btn.getAttribute("data-add");
    btn.disabled = true;
    btn.textContent = "已点 ✓";
    api("api/queue", { songId: id })
      .then(function () { toast("已点歌，电视马上安排"); setTimeout(refresh, 250); })
      .catch(function (err) { toast(err.message); btn.textContent = "点歌"; })
      .finally(function () { btn.disabled = false; });
  });

  el("queueList").addEventListener("click", function (e) {
    var btn = e.target.closest("button[data-q]");
    if (!btn) return;
    api("api/queue/action", { action: btn.getAttribute("data-q"), entryId: btn.getAttribute("data-id") })
      .then(refresh).catch(function (err) { toast(err.message); });
  });

  function renderNasFolders() {
    el("nasFolderStatus").textContent = "当前文件夹：" + nasFolderCurrent;
    el("nasUpFolder").hidden = !nasFolderParent;
    var list = el("nasFolderList");
    var html = "";
    if (nasFolderList.length) {
      nasFolderList.forEach(function (f) {
        html += '<div class="row">' +
          '<div class="meta"><div class="title">📁 ' + esc(f.name) + '</div><div class="sub">' + esc(f.path) + "</div></div>" +
          '<button class="play" type="button" data-nas-path="' + esc(f.path) + '">打开</button>' +
          "</div>";
      });
    } else {
      html = '<div class="empty">这个文件夹下没有子文件夹，可以点「选这个文件夹」或「上一级」。</div>';
    }
    list.innerHTML = html;
  }

  function browseNas(folderPath) {
    var address = el("nasHost").value.trim();
    if (!address) { toast("请输入 NAS 局域网地址"); return; }
    el("nasFolderBox").hidden = false;
    el("nasFolderStatus").textContent = "正在读取文件夹…";
    el("nasFolderList").innerHTML = "";
    nasFolderList = [];
    api("api/nas/folders", {
      address: address,
      username: el("nasUser").value,
      password: el("nasPass").value,
      folder: folderPath || el("nasFolder").value.trim() || "/",
    }).then(function (r) {
      nasFolderCurrent = r.current || "/";
      nasFolderParent = r.parent || null;
      nasFolderList = r.folders || [];
      el("nasFolder").value = nasFolderCurrent;
      renderNasFolders();
    }).catch(function (e) {
      el("nasFolderStatus").textContent = e.message;
      el("nasFolderList").innerHTML = "";
    });
  }

  el("btnBrowseNas").onclick = function () { browseNas(el("nasFolder").value.trim() || "/"); };
  el("nasUpFolder").onclick = function () { if (nasFolderParent) browseNas(nasFolderParent); };
  el("nasUseFolder").onclick = function () {
    if (nasFolderCurrent) el("nasFolder").value = nasFolderCurrent;
    el("nasFolderBox").hidden = true;
    toast("已选择文件夹，点「保存并扫描」生效");
  };
  el("nasCloseFolder").onclick = function () { el("nasFolderBox").hidden = true; };
  el("nasFolderList").addEventListener("click", function (e) {
    var btn = e.target.closest("button[data-nas-path]");
    if (!btn) return;
    browseNas(btn.getAttribute("data-nas-path"));
  });

  el("btnSaveNas").onclick = function () {
    var address = el("nasHost").value.trim();
    var folder = el("nasFolder").value.trim();
    if (!address) { toast("请输入 NAS 局域网地址"); return; }
    if (!folder) { toast("请先点「浏览文件夹」选择 NAS 文件夹"); return; }
    el("btnSaveNas").disabled = true;
    api("api/nas", { address: address, folder: folder, username: el("nasUser").value, password: el("nasPass").value, autoScan: true })
      .then(function (r) { toast(r.message || "已保存"); refresh(); })
      .catch(function (err) { toast(err.message); })
      .finally(function () { el("btnSaveNas").disabled = false; });
  };

  el("btnScan").onclick = function () {
    api("api/nas/scan", {}).then(function (r) { toast(r.message || "开始扫描"); refresh(); })
      .catch(function (e) { toast(e.message); });
  };

  el("btnCatalog").onclick = function () {
    api("api/catalog/refresh", {}).then(function () { toast("正在检查更新"); refresh(); })
      .catch(function (e) { toast(e.message); });
  };

  el("btnImport").onclick = function () {
    var url = el("importUrl").value.trim();
    if (!/^https?:\/\//.test(url)) { toast("请输入 http/https 直链"); return; }
    el("btnImport").disabled = true;
    api("api/import", { url: url, title: el("importTitle").value, artist: el("importArtist").value })
      .then(function (r) { toast(r.message || "开始下载"); el("importUrl").value = ""; refresh(); })
      .catch(function (e) { toast(e.message); })
      .finally(function () { el("btnImport").disabled = false; });
  };

  refresh();
  load();
  setInterval(refresh, 2000);
  document.addEventListener("visibilitychange", function () { if (!document.hidden) refresh(); });
})();
