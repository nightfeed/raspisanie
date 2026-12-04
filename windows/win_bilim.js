/* Windows: мост SyncBridge для bilim_sync.js на страницах BilimClass. */
(() => {
  if (!/(^|\.)bilimclass\.kz$/.test(location.hostname) || !window.chrome || !chrome.webview) return;
  let H;
  try { H = chrome.webview.hostObjects.sync.bc; } catch (e) { return; }
  const S = v => (v == null ? "" : String(v));
  window.SyncBridge = {
    result: j => H.result(S(j)),
    saveJournal: j => H.saveJournal(S(j)),
    lastFull: () => H.lastFull(),
    journalHeaders: () => H.journalHeaders(),
    authLog: l => H.authLog(S(l)),
    needLogin: () => H.needLogin(),
    fail: w => H.fail(S(w)),
  };
})();
