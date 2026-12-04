/* Windows: мост страницы к программе. На телефоне его даёт Android (window.Android), тут — WebView2 (chrome.webview). */
(() => {
  if (location.hostname !== "app.local" || !window.chrome || !chrome.webview) return;
  const N = chrome.webview.hostObjects.sync.native;
  const S = v => (v == null ? "" : String(v));
  const A = {};
  ["getSynced", "syncNow", "openBilim", "disconnectBilim", "gateInfo", "gateCheck", "chatNotifyState", "pushState",
    "chatNotifySettings", "takeLaunch", "appVersion", "updateNow", "getDrawing", "pickBg", "getTheme"].forEach(k => (A[k] = () => N[k]()));
  A.gateRegister = n => N.gateRegister(S(n));
  A.club = (p, b, cb) => N.club(S(p), S(b), S(cb));
  A.chatNotify = on => N.chatNotify(!!on);
  A.chatSeen = id => N.chatSeen(S(id));
  A.pickMedia = t => N.pickMedia(S(t));
  A.openBrowser = u => N.openBrowser(S(u));
  A.checkUpdate = m => N.checkUpdate(!!m);
  A.updateLater = v => N.updateLater(S(v));
  A.openReleases = p => N.openReleases(S(p));
  A.saveDrawing = d => N.saveDrawing(S(d));
  A.setTheme = j => N.setTheme(S(j));
  A.haptic = () => {};

  /* голосовые: пишем микрофон прямо в странице (audio/webm), программа только загружает на сервер */
  let stream = null, rec = null, chunks = [], t0 = 0, an = null, buf = null;
  A.voiceStart = () => {
    if (!stream) {
      navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true } }).then(s => {
        stream = s;
        try {
          const ac = new AudioContext(), src = ac.createMediaStreamSource(s);
          an = ac.createAnalyser(); an.fftSize = 512; src.connect(an); buf = new Uint8Array(an.fftSize);
        } catch (e) {}
        window.onMicPerm && onMicPerm(true);
      }).catch(() => window.onMicPerm && onMicPerm(false));
      return "perm";
    }
    try {
      chunks = [];
      const mt = MediaRecorder.isTypeSupported("audio/webm;codecs=opus") ? "audio/webm;codecs=opus" : "audio/webm";
      rec = new MediaRecorder(stream, { mimeType: mt, audioBitsPerSecond: 32000 });
      rec.ondataavailable = e => { if (e.data && e.data.size) chunks.push(e.data); };
      rec.start(500);
      t0 = Date.now();
      return "ok";
    } catch (e) { return "err"; }
  };
  A.voiceLevel = () => {
    if (!an) return 0;
    an.getByteTimeDomainData(buf);
    let m = 0;
    for (const v of buf) m = Math.max(m, Math.abs(v - 128));
    return m * 250;
  };
  A.voiceStop = (send, tag) => {
    const r = rec;
    rec = null;
    if (!r) return;
    const dur = Date.now() - t0;
    r.onstop = () => {
      if (!send) return;
      const fr = new FileReader();
      fr.onload = () => {
        const s = String(fr.result);
        N.uploadData(S(tag), "voice", "audio/webm", s.slice(s.indexOf(",") + 1), 0, 0, dur);
      };
      fr.readAsDataURL(new Blob(chunks, { type: "audio/webm" }));
    };
    try { r.stop(); } catch (e) {}
  };

  /* «Назад»: Esc и боковая кнопка мыши */
  document.addEventListener("keydown", e => { if (e.key === "Escape" && window.onBack && onBack()) e.preventDefault(); }, true);
  window.addEventListener("mouseup", e => { if (e.button === 3 && window.onBack) { e.preventDefault(); onBack(); } });
  document.documentElement.classList.add("win");
  window.Android = A;
})();
