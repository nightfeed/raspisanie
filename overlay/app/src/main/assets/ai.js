/* Ассистент: локальная модель на телефоне (LiteRT-LM), чат в стиле Claude */
(()=>{
document.body.insertAdjacentHTML("beforeend",`<div id="ai" class="ai" hidden>
  <div class="ai-hd">
    <button class="ai-ib" data-x="close" aria-label="Назад"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 18l-6-6 6-6"/></svg></button>
    <button class="ai-tt" data-x="models"><b>Ассистент</b><span id="aisub">на телефоне</span></button>
    <button class="ai-ib" data-x="new" aria-label="Новый чат"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M12 20h9"/><path d="M16.5 3.5a2.1 2.1 0 013 3L7 19l-4 1 1-4z"/></svg></button>
  </div>
  <div class="ai-sc" id="aisc"><div class="ai-ms" id="aims"></div></div>
  <div class="ai-cp">
    <div class="ai-box">
      <textarea id="aiin" rows="1" placeholder="Спроси что угодно"></textarea>
      <div class="ai-row">
        <button class="ai-eff" id="aieff"><span id="aieffl">Средний</span><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M6 9l6 6 6-6"/></svg></button>
        <button class="ai-send" id="aisend" disabled aria-label="Отправить"></button>
      </div>
    </div>
    <div class="ai-note">Работает без интернета, прямо на телефоне. Может ошибаться.</div>
  </div>
</div>
<div class="ai-shb" id="aishb"></div>
<div class="ai-sh" id="aish"></div>`);
const $a=id=>document.getElementById(id);
const AIB=window.Android&&typeof window.Android.aiState==="function"?window.Android:null;
const SPARK=`<svg class="ai-sp" viewBox="0 0 24 24" fill="currentColor"><path d="M12 1.5c.5 0 .9.4 1 .9l.6 6.1 4.2-4.4c.4-.4 1-.4 1.4 0s.4 1 0 1.4l-4.4 4.2 6.1.6c.5.1.9.5.9 1s-.4.9-.9 1l-6.1.6 4.4 4.2c.4.4.4 1 0 1.4s-1 .4-1.4 0l-4.2-4.4-.6 6.1c-.1.5-.5.9-1 .9s-.9-.4-1-.9l-.6-6.1-4.2 4.4c-.4.4-1 .4-1.4 0s-.4-1 0-1.4l4.4-4.2-6.1-.6c-.5-.1-.9-.5-.9-1s.4-.9.9-1l6.1-.6-4.4-4.2c-.4-.4-.4-1 0-1.4s1-.4 1.4 0l4.2 4.4.6-6.1c.1-.5.5-.9 1-.9z"/></svg>`;
const I_UP=`<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M12 19V5"/><path d="M5 12l7-7 7 7"/></svg>`;
const I_STOP=`<svg viewBox="0 0 24 24" fill="currentColor"><rect x="6" y="6" width="12" height="12" rx="2.5"/></svg>`;
const I_COPY=`<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="12" height="12" rx="2.5"/><path d="M5 15V5a2 2 0 012-2h10"/></svg>`;
const I_CHEV=`<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6"/></svg>`;
const I_CK=`<svg class="ai-ck" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>`;
const EFF={low:["Быстро","Отвечает сразу, без размышлений"],mid:["Средний","Немного подумает перед ответом"],high:["Высокий","Думает дольше — для сложных задач"]};
const AI={turn:-1,open:false,msgs:[],gen:false,cur:null,need:true,st:null,eff:"mid",dl:null,loading:false,sheet:""};
try{const e=localStorage.getItem("aiEff");if(EFF[e])AI.eff=e}catch(e){}
const h=s=>String(s).replace(/[&<>"]/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;"}[c]));
const mb=n=>n>=1e9?(n/1e9).toFixed(2).replace(/\.?0+$/,"")+" ГБ":Math.round(n/1e6)+" МБ";

/* ---------- Markdown (то, что пишут маленькие модели) ---------- */
function inl(t){return t.replace(/`([^`\n]+)`/g,"<code>$1</code>").replace(/\*\*([^*\n]+)\*\*/g,"<strong>$1</strong>").replace(/(^|[^*\w])\*([^*\n]+)\*(?!\w)/g,"$1<em>$2</em>")}
function md(src){
  const parts=h(src).split(/```/);let out="";
  parts.forEach((p,i)=>{
    if(i%2){out+="<pre><code>"+p.replace(/^[\w+-]*\n/,"")+"</code></pre>";return}
    let list="",para=[];
    const flush=()=>{if(para.length){out+="<p>"+inl(para.join("<br>"))+"</p>";para=[]}};
    const endList=()=>{if(list){out+="</"+list+">";list=""}};
    for(const ln of p.split("\n")){
      const t=ln.trim();let m;
      if(!t){flush();endList();continue}
      if(m=t.match(/^(#{1,4})\s+(.*)/)){flush();endList();out+="<h3>"+inl(m[2])+"</h3>";continue}
      if(m=t.match(/^[-*•]\s+(.*)/)){flush();if(list!=="ul"){endList();out+="<ul>";list="ul"}out+="<li>"+inl(m[1])+"</li>";continue}
      if(m=t.match(/^\d+[.)]\s+(.*)/)){flush();if(list!=="ol"){endList();out+="<ol>";list="ol"}out+="<li>"+inl(m[1])+"</li>";continue}
      endList();para.push(t);
    }
    flush();endList();
  });
  return out;
}

/* ---------- системная подсказка: дата и уроки ---------- */
function lessonsTxt(d){
  try{const r=lessonsFor(d);if(!r.list.length)return"уроков нет";
    return r.list.map((l,i)=>`${i+1}) ${l.start}–${l.end} ${l.subject}${l.room?", каб. "+l.room:""}`).join("; ")}catch(e){return"неизвестно"}
}
const WDn=["Воскресенье","Понедельник","Вторник","Среда","Четверг","Пятница","Суббота"],MONn=["января","февраля","марта","апреля","мая","июня","июля","августа","сентября","октября","ноября","декабря"];
const tst=t=>{try{toast(t)}catch(e){}};
function sysPrompt(){
  const d=new Date(),t=new Date(d);t.setDate(t.getDate()+1);const p=n=>String(n).padStart(2,"0");
  return "Ты — Ассистент в школьном приложении «Расписание уроков» 8 «Д» класса (Казахстан). Помогаешь ученику с учёбой: объясняешь темы простыми словами, решаешь задачи с пояснением шагов, помогаешь с текстами, планами и расписанием. "+
  "Отвечай на языке вопроса (обычно по-русски), понятно и по делу, без воды. Оформляй ответ Markdown: короткие абзацы, списки, **жирный** для главного. Если не уверен в факте — так и скажи, не выдумывай. "+
  "Собеседник — подросток: не пиши взрослый, опасный или оскорбительный контент.\n"+
  `Сейчас: ${WDn[d.getDay()]}, ${d.getDate()} ${MONn[d.getMonth()]} ${d.getFullYear()}, ${p(d.getHours())}:${p(d.getMinutes())}.\n`+
  `Уроки сегодня: ${lessonsTxt(d)}.\nУроки завтра (${WDn[t.getDay()]}): ${lessonsTxt(t)}.`;
}

/* ---------- состояние модели ---------- */
function st(){try{AI.st=JSON.parse(AIB.aiState())}catch(e){AI.st=null}return AI.st}
function selModel(){const s=AI.st;return s&&s.models&&s.models.find(m=>m.id===s.sel)}
function haveAny(){const s=AI.st;return!!(s&&s.models&&s.models.some(m=>m.have))}
function sub(){
  const el=$a("aisub"),m=selModel();
  if(!AIB){el.textContent="только в Android-приложении";return}
  if(AI.dl){el.textContent=`скачиваю ${Math.floor(AI.dl.got/Math.max(1,AI.dl.total)*100)}%`;return}
  if(AI.loading){el.textContent="загружаю модель…";return}
  el.textContent=m?(m.have?`${m.name} · ${AI.st.loaded===m.id&&AI.st.backend?AI.st.backend+" · ":""}на телефоне ▾`:"модель не скачана ▾"):"";
}

/* ---------- отрисовка ---------- */
function splitRaw(m){
  let raw=m.raw,th=m.th,ans=raw;
  const a=raw.indexOf("<think>");
  if(a>=0){const b=raw.indexOf("</think>",a);
    if(b<0){th+=raw.slice(a+7);ans=raw.slice(0,a)}else{th+=raw.slice(a+7,b);ans=raw.slice(0,a)+raw.slice(b+8)}}
  return{th:th.trim(),ans:ans.replace(/^\s+/,"")};
}
function aHtml(m,i){
  const {th,ans}=splitRaw(m);const live=!m.done;
  if(th&&!m.tA&&ans)m.tA=Date.now();
  let x="";
  if(th){const thinking=live&&!ans;const sec=Math.max(1,Math.round(((m.tA||Date.now())-(m.t0||Date.now()))/1000));
    x+=`<div class="ai-th${m.op?" op":""}"><button class="ai-thh" data-th="${i}"><span class="${thinking?"ai-shim":""}">${thinking?"Думаю…":`Думал ${sec} с`}</span>${I_CHEV}</button><div class="ai-thb">${h(th)}</div></div>`}
  if(ans)x+=md(ans);
  if(live&&!ans&&!th)x+=`<span>${SPARK.replace('class="ai-sp"','class="ai-sp go"')}</span>`;
  else if(live)x+=`<div style="margin-top:8px">${SPARK.replace('class="ai-sp"','class="ai-sp go"')}</div>`;
  if(m.err)x+=`<div class="ai-err">${h(m.err)}</div>`;
  if(m.done&&ans)x+=`<div class="ai-act"><button data-cp="${i}" aria-label="Копировать">${I_COPY}</button></div>`;
  return x;
}
function hello(){
  const s=AI.st,mods=(s&&s.models)||[];
  let x=`<div class="ai-hi">${SPARK}<h2>Чем могу помочь?</h2>`;
  if(!AIB){return x+`<p>Ассистент работает в Android-приложении: модель скачивается на телефон и отвечает без интернета.</p></div>`}
  if(!haveAny()){
    const m=mods.find(z=>z.id===s.sel)||mods[0];
    x+=`<p>Сначала скачай модель — дальше всё работает прямо на телефоне, без интернета.</p><div class="ai-card">`;
    if(AI.dl){const pc=Math.floor(AI.dl.got/Math.max(1,AI.dl.total)*100);
      x+=`<b>Скачиваю ${h((mods.find(z=>z.id===AI.dl.id)||{}).name||"")}…</b><div class="ai-bar"><i style="width:${pc}%"></i></div><small>${mb(AI.dl.got)} из ${mb(AI.dl.total)} · ${pc}%</small><div class="ai-btns"><button class="ai-btn gh" data-x="dlstop">Остановить</button></div>`}
    else{x+=mods.map(z=>`<div class="ai-opt" style="padding:8px 0"><div><b>${h(z.name)} · ${mb(z.size)}</b><small>${h(z.desc)}</small></div><button class="ai-btn" data-dl="${z.id}">${z.part?"Продолжить":"Скачать"}</button></div>`).join("")+`<small style="margin-top:8px">Лучше по Wi-Fi. Вопросы никуда не отправляются.</small>`}
    return x+`</div></div>`;
  }
  const sug=["Объясни теорему Пифагора","Какие у меня завтра уроки?","Помоги составить план сочинения","Проверь ошибки в тексте"];
  return x+`<p>Модель работает прямо на телефоне</p><div class="ai-chips">${sug.map(t=>`<button class="ai-chip" data-sg="${h(t)}">${h(t)}</button>`).join("")}</div></div>`;
}
function render(){
  const box=$a("aims");
  if(!AI.msgs.length){box.innerHTML=hello();sub();btn();return}
  box.innerHTML=AI.msgs.map((m,i)=>m.r==="u"?`<div class="ai-u">${h(m.text)}</div>`:`<div class="ai-a" id="aim${i}">${aHtml(m,i)}</div>`).join("");
  sub();btn();
}
let rq=0;
function renderCur(){if(rq)return;rq=requestAnimationFrame(()=>{rq=0;const i=AI.msgs.length-1,el=$a("aim"+i);
  const sc=$a("aisc"),near=sc.scrollHeight-sc.scrollTop-sc.clientHeight<80;
  if(el&&AI.msgs[i])el.innerHTML=aHtml(AI.msgs[i],i);else render();
  if(near)sc.scrollTop=sc.scrollHeight})}
function btn(){
  const b=$a("aisend"),v=$a("aiin").value.trim();
  if(AI.gen){b.disabled=false;b.innerHTML=I_STOP;b.setAttribute("aria-label","Стоп");return}
  b.innerHTML=I_UP;b.setAttribute("aria-label","Отправить");b.disabled=!v;
  $a("aieffl").textContent=EFF[AI.eff][0];
}
function grow(){const t=$a("aiin");t.style.height="auto";t.style.height=Math.min(160,t.scrollHeight)+"px";btn()}

/* ---------- отправка ---------- */
function send(text){
  text=(text||"").trim();if(!text||AI.gen)return;
  if(!AIB){tst("Ассистент работает в Android-приложении");return}
  st();if(!haveAny()){render();tst("Сначала скачай модель");return}
  if(AI.need){AIB.aiNew(sysPrompt());AI.need=false}
  AI.msgs.push({r:"u",text});
  AI.cur={r:"a",raw:"",th:"",t0:Date.now(),done:false};AI.msgs.push(AI.cur);
  AI.gen=true;AI.turn=-2;$a("aiin").value="";grow();render();
  const sc=$a("aisc");sc.scrollTop=sc.scrollHeight;
  AIB.aiSend(text,AI.eff);
}
function stop(){if(AI.gen&&AIB)AIB.aiStop()}

window.aiEvt=e=>{
  if(e.t==="start"){AI.turn=e.n;return}
  if(e.n!==undefined&&e.n!==AI.turn)return; /* хвост остановленного ответа */
  const c=AI.cur;
  switch(e.t){
    case"dl":AI.dl={id:e.id,got:e.got,total:e.total};if(AI.open){if(AI.sheet==="models")sheetModels();if(!AI.msgs.length)render();else sub()}break;
    case"dlend":AI.dl=null;st();if(e.ok){tst("Модель скачана");if(AIB)AIB.aiWarm()}else if(e.err&&e.err!=="stopped")tst("Не скачалось: "+e.err);
      if(AI.open){if(AI.sheet==="models")sheetModels();render()}break;
    case"state":st();if(AI.open){if(AI.sheet==="models")sheetModels();render()}break;
    case"loading":AI.loading=true;sub();break;
    case"loaded":AI.loading=false;st();sub();break;
    case"tok":if(c&&!c.done){if(e.think&&!c.tT)c.tT=Date.now();c.raw+=e.text||"";c.th+=e.think||"";renderCur()}break;
    case"err":AI.loading=false;if(c&&!c.done)c.err=e.msg;else tst(e.msg);if(c)renderCur();break;
    case"done":AI.gen=false;AI.loading=false;if(c){c.done=true;if(!c.tA&&splitRaw(c).th)c.tA=Date.now();if(!c.raw&&!c.th&&!c.err)c.err="Ответ остановлен"}AI.cur=null;render();st();sub();break;
  }
};

/* ---------- нижние листы: уровень размышлений и модели ---------- */
function openSheet(kind){AI.sheet=kind;if(kind==="eff")sheetEff();else sheetModels();$a("aishb").classList.add("on");$a("aish").classList.add("on")}
function closeSheet(){AI.sheet="";$a("aishb").classList.remove("on");$a("aish").classList.remove("on")}
function sheetEff(){
  $a("aish").innerHTML=`<div class="gr"></div><h3>Сколько думать</h3>`+Object.keys(EFF).map(k=>`<button class="ai-opt" data-ef="${k}"><div><b>${EFF[k][0]}</b><small>${EFF[k][1]}</small></div>${AI.eff===k?I_CK:'<span style="width:20px"></span>'}</button>`).join("");
}
function sheetModels(){
  const s=st()||{models:[]};
  let x=`<div class="gr"></div><h3>Модель</h3>`;
  for(const m of s.models){
    const dl=AI.dl&&AI.dl.id===m.id,pc=dl?Math.floor(AI.dl.got/Math.max(1,AI.dl.total)*100):0;
    x+=`<div class="ai-mdl"><div class="top"><b>${h(m.name)}</b>${s.sel===m.id&&m.have?"<em>выбрана</em>":""}</div><small>${h(m.desc)} · ${mb(m.size)}</small>`;
    if(dl)x+=`<div class="ai-bar"><i style="width:${pc}%"></i></div><small>${mb(AI.dl.got)} из ${mb(AI.dl.total)}</small><div class="ai-btns"><button class="ai-btn gh" data-x="dlstop">Остановить</button></div>`;
    else if(m.have)x+=`<div class="ai-btns">${s.sel!==m.id?`<button class="ai-btn" data-sel="${m.id}">Выбрать</button>`:""}<button class="ai-btn dz" data-del="${m.id}">Удалить</button></div>`;
    else x+=`<div class="ai-btns"><button class="ai-btn" data-dl="${m.id}"${AI.dl?" disabled":""}>${m.part?`Продолжить (${Math.floor(m.part/m.size*100)}%)`:"Скачать"}</button></div>`;
    x+=`</div>`;
  }
  x+=`<p class="ft">Модель хранится только на этом телефоне, вопросы никуда не отправляются. Свободно: ${mb(s.free||0)}.${s.backend?" Сейчас считает: "+(s.backend==="GPU"?"видеокарта":"процессор")+".":""}</p>`;
  $a("aish").innerHTML=x;
}
$a("aishb").onclick=closeSheet;
$a("aish").onclick=e=>{
  const t=e.target.closest("button");if(!t)return;
  if(t.dataset.ef){AI.eff=t.dataset.ef;try{localStorage.setItem("aiEff",AI.eff)}catch(x){}btn();closeSheet();return}
  if(t.dataset.dl){AIB.aiDownload(t.dataset.dl);AI.dl={id:t.dataset.dl,got:0,total:1};sheetModels();return}
  if(t.dataset.sel){AIB.aiSelect(t.dataset.sel);AI.need=true;AI.msgs=[];sheetModels();render();return}
  if(t.dataset.del){if(confirmDel(t))AIB.aiDelete(t.dataset.del);return}
  if(t.dataset.x==="dlstop"){AIB.aiCancelDownload();return}
};
function confirmDel(t){if(t.dataset.sure)return true;t.dataset.sure="1";t.textContent="Точно удалить?";setTimeout(()=>{if(t.isConnected){delete t.dataset.sure;t.textContent="Удалить"}},3000);return false}

/* ---------- кнопки чата ---------- */
$a("ai").onclick=e=>{
  const t=e.target.closest("button");if(!t)return;const x=t.dataset;
  if(x.x==="close"){aiClose();return}
  if(x.x==="new"){stop();AI.turn=-1;AI.msgs=[];AI.cur=null;AI.gen=false;AI.need=true;render();$a("aiin").focus();return}
  if(x.x==="models"){if(AIB)openSheet("models");return}
  if(x.x==="dlstop"){AIB.aiCancelDownload();return}
  if(x.dl){AIB.aiDownload(x.dl);AI.dl={id:x.dl,got:0,total:1};render();return}
  if(x.sg){send(x.sg);return}
  if(x.th){const m=AI.msgs[+x.th];if(m){m.op=!m.op;t.parentNode.classList.toggle("op",m.op)}return}
  if(x.cp){const m=AI.msgs[+x.cp];if(m){(()=>{const ta=document.createElement("textarea");ta.value=splitRaw(m).ans;document.body.appendChild(ta);ta.select();try{document.execCommand("copy")}catch(e){}ta.remove()})();tst("Скопировано")}return}
};
$a("aieff").onclick=()=>openSheet("eff");
$a("aisend").onclick=()=>{if(AI.gen)stop();else send($a("aiin").value)};
$a("aiin").addEventListener("input",grow);

window.aiOpen=()=>{
  if(AIB){st();if(AI.st&&AI.st.dl)AI.dl=AI.st.dl;if(haveAny()&&AI.st.loaded!==AI.st.sel)AIB.aiWarm()}
  AI.open=true;$a("ai").hidden=false;render();
};
function aiClose(){closeSheet();AI.open=false;$a("ai").hidden=true;try{document.activeElement.blur()}catch(e){}}
window.aiBack=()=>{if(AI.sheet){closeSheet();return true}if(AI.open){aiClose();return true}return false};
{const pb=window.onBack;window.onBack=()=>window.aiBack()||(pb?pb():false)}
})();
