package com.boai.baktv.data.local

/** 手机/电脑上传页的内联 HTML（无外部资源，移动端适配）。 */
object UploadPage {

    fun html(token: String): String = """
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>BAKTV 歌曲上传</title>
<style>
  :root { color-scheme: dark; }
  * { box-sizing: border-box; }
  body { margin: 0; padding: 24px; font-family: system-ui, -apple-system, "PingFang SC", "Microsoft YaHei", sans-serif; background: #0b0d14; color: #f5f5fa; }
  h1 { margin: 0 0 8px; font-size: 22px; color: #ff3d81; }
  h2 { margin: 28px 0 10px; font-size: 18px; color: #22d3ee; }
  p { color: #b8bed0; font-size: 14px; line-height: 1.6; }
  form { background: #161925; border: 1px solid #2a3040; border-radius: 14px; padding: 18px; }
  label { display: block; margin: 12px 0 6px; font-size: 14px; color: #d8dce8; }
  input[type=file], input[type=text] { width: 100%; padding: 10px; background: #0f121b; color: #f5f5fa; border: 1px solid #2a3040; border-radius: 8px; }
  button { margin-top: 16px; width: 100%; padding: 12px; border: 0; border-radius: 10px; background: linear-gradient(90deg, #ff3d81, #7c3aed); color: white; font-size: 16px; font-weight: 600; }
  progress { width: 100%; height: 10px; margin-top: 12px; accent-color: #22d3ee; }
  #status { margin-top: 10px; font-size: 14px; color: #ffd166; min-height: 20px; }
  ul { list-style: none; padding: 0; margin: 0; }
  li { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 12px; margin-bottom: 8px; background: #161925; border-radius: 10px; border: 1px solid #2a3040; }
  li .meta { overflow: hidden; }
  li .title { font-size: 15px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  li .artist { font-size: 12px; color: #b8bed0; }
  li button { width: auto; margin: 0; padding: 6px 10px; font-size: 13px; background: #2a3040; }
</style>
</head>
<body>
  <h1>BAKTV 歌曲上传</h1>
  <p>上传音频或 MV；文件名建议「歌手 - 歌名」。可多选媒体（逐个上传）；单选时可同时上传 LRC 歌词（支持 UTF-8/GBK）。没有歌词时会尝试自动匹配。</p>
  <form id="form">
    <label>媒体文件（可多选：mp3 / m4a / ogg / wav / flac / mp4 / mkv 等）</label>
    <input type="file" id="media" accept=".mp3,.m4a,.aac,.ogg,.opus,.wav,.flac,.mp4,.mkv,.webm,.mov" multiple required>
    <label>歌词文件（可选，.lrc）</label>
    <input type="file" id="lrc" accept=".lrc">
    <label>歌名（可选）</label>
    <input type="text" id="title" placeholder="留空则从文件名/元数据读取">
    <label>歌手（可选）</label>
    <input type="text" id="artist" placeholder="留空则从文件名/元数据读取">
    <button type="submit">上传到电视</button>
    <progress id="progress" max="100" value="0"></progress>
    <div id="status"></div>
  </form>
  <h2>已上传</h2>
  <ul id="list"></ul>
  <script>
    const TOKEN = '$token';
    const BASE = '/u/' + TOKEN;
    const form = document.getElementById('form');
    const statusEl = document.getElementById('status');
    const progress = document.getElementById('progress');
    const listEl = document.getElementById('list');

    async function readFileBase64(file) {
      const bytes = new Uint8Array(await file.arrayBuffer());
      let binary = '';
      for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
      return btoa(binary);
    }

    function uploadOne(file, title, artist, lrcBase64, lrcName) {
      return new Promise(function (resolve, reject) {
        const data = new FormData();
        data.append('media', file);
        data.append('mediaName', file.name);
        data.append('title', title);
        data.append('artist', artist);
        // meta 是纯 ASCII 的 URL 编码 UTF-8；歌词以 base64 放在 meta 里
        const meta = 'mediaName=' + encodeURIComponent(file.name) +
          '&title=' + encodeURIComponent(title) +
          '&artist=' + encodeURIComponent(artist) +
          '&lrcName=' + encodeURIComponent(lrcName || '') +
          '&lrcBase64=' + encodeURIComponent(lrcBase64 || '');
        data.append('meta', meta);

        const xhr = new XMLHttpRequest();
        xhr.open('POST', BASE + '/upload');
        xhr.upload.onprogress = function (e) {
          if (e.lengthComputable) progress.value = Math.round(e.loaded * 100 / e.total);
        };
        xhr.onload = function () {
          if (xhr.status === 200) resolve(xhr.responseText);
          else reject(new Error(xhr.responseText));
        };
        xhr.onerror = function () { reject(new Error('网络错误，请确认手机与电视在同一 Wi-Fi')); };
        xhr.send(data);
      });
    }

    form.addEventListener('submit', async function (event) {
      event.preventDefault();
      const files = Array.from(document.getElementById('media').files);
      if (!files.length) { statusEl.textContent = '请选择媒体文件'; return; }
      const single = files.length === 1;
      const lrc = document.getElementById('lrc').files[0];
      const titleInput = document.getElementById('title');
      const artistInput = document.getElementById('artist');
      const title = single ? titleInput.value : '';
      const artist = single ? artistInput.value : '';
      const lrcName = single && lrc ? lrc.name : '';
      let lrcBase64 = '';
      if (single && lrc) {
        lrcBase64 = await readFileBase64(lrc);
      }

      try {
        for (let i = 0; i < files.length; i++) {
          statusEl.textContent = '上传中 ' + (i + 1) + '/' + files.length + '…';
          progress.value = 0;
          await uploadOne(files[i], title, artist, lrcBase64, lrcName);
        }
        statusEl.textContent = '上传完成（' + files.length + '）';
        form.reset();
        progress.value = 0;
        loadList();
      } catch (error) {
        statusEl.textContent = '上传失败：' + (error && error.message ? error.message : error);
      }
    });

    function loadList() {
      fetch(BASE + '/list').then(function (r) { return r.json(); }).then(function (data) {
        listEl.innerHTML = '';
        const songs = data.songs || [];
        if (!songs.length) {
          const empty = document.createElement('li');
          empty.textContent = '还没有上传歌曲';
          listEl.appendChild(empty);
          return;
        }
        songs.forEach(function (song) {
          const li = document.createElement('li');
          const meta = document.createElement('div');
          meta.className = 'meta';
          const title = document.createElement('div');
          title.className = 'title';
          title.textContent = song.title;
          const artist = document.createElement('div');
          artist.className = 'artist';
          artist.textContent = song.artist + ' · ' + song.kind;
          meta.appendChild(title);
          meta.appendChild(artist);
          const button = document.createElement('button');
          button.textContent = '删除';
          button.onclick = function () { removeSong(song.id); };
          li.appendChild(meta);
          li.appendChild(button);
          listEl.appendChild(li);
        });
      }).catch(function () {
        listEl.innerHTML = '<li>列表加载失败</li>';
      });
    }

    function removeSong(id) {
      fetch(BASE + '/delete', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: 'id=' + encodeURIComponent(id)
      }).then(function () { loadList(); });
    }

    loadList();
  </script>
</body>
</html>
""".trimIndent()
}
