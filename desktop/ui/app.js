'use strict';

const $=id=>document.getElementById(id);
const esc=s=>String(s??'').replace(/[&<>"']/g,k=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'})[k]);
const paths={
  plus:'M5 12h14M12 5v14',minus:'M5 12h14',close:'M6 6l12 12M6 18L18 6',
  sidebar:'M5 4h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V6q0-2 2-2M9 4v16',
  preview:'M5 4h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V6q0-2 2-2M15 4v16',
  compose:'M13 4H5Q3 4 3 6v13q0 2 2 2h13q2 0 2-2v-8M17 4l3 3M9 12L18 3q1-1 2 0l1 1q1 1 0 2l-9 9-4 1z',
  pencil:'M16 5l3 3M4 20l1-5L17 3q1-1 2 0l2 2q1 1 0 2L9 19z',
  search:'M10.5 3a7.5 7.5 0 1 0 .001 15A7.5 7.5 0 0 0 10.5 3M16 16l5 5',
  chat:'M20.5 11.5c0 5-4 8.5-9 8.5-1.6 0-3.1-.4-4.5-1L3 20l1.2-4.3A8.5 8.5 0 0 1 3 11.5C3 6.5 7 3 12 3s8.5 3.5 8.5 8.5Z',
  import:'M4 14v4q0 2 2 2h12q2 0 2-2v-4M12 15V3m-5 5 5-5 5 5',
  settings:'M10 3h4l.6 2.4 2 .9 2.1-1.2 2.1 3.4-1.6 1.8v3.1l1.6 1.9-2.1 3.5-2.2-1.1-2 .9L14 21h-4l-.5-2.4-2.2-.9-2 1.1L3 15.3l1.7-1.9v-3.1L3 8.5l2.3-3.4 2.1 1.2 2-.9zM15.2 12a3.2 3.2 0 1 1-6.4 0 3.2 3.2 0 1 1 6.4 0',
  more:'M5 12h.1M12 12h.1M19 12h.1',down:'m6 9 6 6 6-6',up:'M12 20V4m-7 7 7-7 7 7',
  download:'M4 15v3q0 2 2 2h12q2 0 2-2v-3M12 3v12m-5-5 5 5 5-5',
  eye:'M2 12Q12 -3 22 12Q12 27 2 12ZM15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0',
  code:'m7 7-5 5 5 5m10-10 5 5-5 5M14 4l-4 16',check:'m4 12 5 5 11-11',
  terminal:'m4 5 7 7-7 7m9-1h7',stop:'M6 6h12v12H6z',
  copy:'M9 9h11v12H9zM5 15H3V3h12v2',refresh:'M21 11a9 9 0 1 0-2 7M21 4v7h-7',
  layers:'m2 8 10-5 10 5-10 5zM2 12l10 5 10-5M2 16l10 5 10-5',
  spark:'M10 3c0 6-2 8-8 8 6 0 8 3 8 9 0-6 2-9 8-9-6 0-8-2-8-8ZM18 2v6m-3-3h6M19 15v6m-3-3h6',
  phone:'M8 2h8q2 0 2 2v16q0 2-2 2H8q-2 0-2-2V4q0-2 2-2M11 18h2',
  droplet:'M12 2C10 6 5 10 5 14a7 7 0 0 0 14 0c0-4-5-8-7-12ZM8 14q0 3 3 3',
  list:'M9 6h11M9 12h11M9 18h11M4 6h.1M4 12h.1M4 18h.1',
  calendar:'M4 6h16v15H4zM4 10h16M8 3v5M16 3v5',
  score:'M3 6h18v13H3zM12 6v13M7 11v3M16 11v3',chart:'M4 19V9M10 19V4M16 19v-6M22 19V7',
  trash:'M3 6h18M9 6V3h6v3M6 6l1 15h10l1-15M10 10v7M14 10v7',
  cpu:'M5 5h14v14H5zM9 9h6v6H9zM9 2v3M15 2v3M9 19v3M15 19v3M2 9h3M2 15h3M19 9h3M19 15h3'
};
function icon(name,n=18) {
  return '<svg width="'+n+'" height="'+n+'" viewBox="0 0 24 24" stroke="currentColor" fill="'+(name==='stop'?'currentColor':'none')+'" stroke-width="'+(name==='more'?3.4:1.8)+'" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="'+paths[name]+'"/></svg>';
}
const avatar='<img src="Clawed-Midgets.png" class="avatar" alt="">';
document.querySelectorAll('[data-icon]').forEach(el=>el.insertAdjacentHTML('afterbegin',icon(el.dataset.icon)));
const requests=new Map();
let serial=0;
function host(action,body={},log) {
  const id=++serial;
  const promise=new Promise((resolve,reject)=>{
    requests.set(id,{resolve,reject,log});
    window.chrome.webview.postMessage({action,id,...body});
  });
  promise.id=id;
  return promise;
}
window.chrome.webview.addEventListener('message',({data})=>{
  const waiter=requests.get(data.id);
  if(!waiter) return;
  if(data.activity) return waiter.log?.(data.activity);
  requests.delete(data.id);
  if(data.ok) waiter.resolve(data.result);
  else waiter.reject(Error(data.error));
});

let state, examples, instructions, provider, activeJob, tab='preview', toastTimeout;
const current=()=>state.chats.find(c=>c.id===state.selected);
function toast(message) {
  $('toast').textContent=message;
  $('toast').classList.add('show');
  clearTimeout(toastTimeout);
  toastTimeout=setTimeout(()=>$('toast').classList.remove('show'),4000);
}
function persist(){ return host('save',{state}).catch(e=>toast(e.message)); }
function fresh(title='New chat',starter=null) {
  const chat={id:crypto.randomUUID(),title,starter,doc:null,messages:[],draft:'',time:Date.now()};
  state.chats.unshift(chat);
  state.selected=chat.id;
  return chat;
}
function select(id) {
  state.selected=id; tab='preview';
  $('workspace').classList.remove('sideOverlay');
  draw(); persist();
}
function begin() {
  $('search').value='';
  const blank=state.chats.find(c=>!c.messages.length && !c.draft && !c.doc);
  select((blank||fresh()).id);
  $('input').focus();
}
function sidebar(){
  const q=$('search').value.toLowerCase().trim();
  let content='';
  const found=state.chats.filter(c=>c.title.toLowerCase().includes(q)||c.messages.some(m=>m.request.toLowerCase().includes(q)));
  function item(c) {
    return '<div class="chatrow '+(c===current()?'chosen':'')+'"><button data-do="select" data-id="'+c.id+'">'+icon('chat',17)+'<span>'+esc(c.title)+'</span></button><button title="Chat options" class="dots" data-do="more" data-id="'+c.id+'">'+icon('more')+'</button></div>';
  }
  const today=new Date().toDateString();
  for (const [label,filter] of [['Today',true],['Earlier',false]]) {
    const items=found.filter(c=>(new Date(c.time).toDateString()===today)===filter).sort((a,b)=>b.time-a.time);
    if(items.length) content+='<h3>'+label+'</h3>'+items.map(item).join('');
  }
  const startIcons=['droplet','list','score','calendar','chart'];
  const choices=Object.entries(starters).map(([key,[title]],i)=>title.toLowerCase().includes(q)&&!state.chats.some(c=>c.starter===key)?
    '<button class="starter" data-do="start" data-key="'+key+'">'+icon(startIcons[i],17)+esc(title)+'</button>':'').join('');
  if(choices) content+='<h3>Starter widgets</h3>'+choices;
  $('chats').innerHTML=content||'<p class="quiet">No chats found.</p>';
}
function draw() {
  const c=current();
  $('title').textContent=c.title;
  $('input').value=c.draft;
  $('workspace').classList.toggle('hiddenPanel',state.hide);
  $('workspace').classList.toggle('hiddenSide',state.fold);
  sidebar(); conversation(); preview(); composer();
}
function operations(m) {
  if(!m.steps.length) return '';
  const status=m.error?'Failed':m.pending?'Working…':m.steps.length+' operations';
  return '<details class="trace '+(m.error?'error':'')+'" '+(m.pending||m.open?'open':'')+'><summary>'+icon('terminal',16)+
    '<b>'+status+'</b>'+icon('down',15)+'</summary><div class="commands">'+m.steps.map((line,i)=>{
      const last=i===m.steps.length-1;
      return '<div>'+(last&&m.pending?'<i class="spinner"></i>':icon(last&&m.error?'close':'check',14))+'<code>'+esc(line)+'</code></div>';
    }).join('')+'</div></details>';
}
function conversation() {
  const c=current();
  const pending=activeJob?.chat===c;
  const items=pending?[...c.messages,activeJob.turn]:c.messages;
  const empty='<section class="welcome">'+avatar+'<h1>What should we build?</h1><p>Describe a widget or choose a starter.</p><div>'+
    Object.entries(starters).slice(0,4).map(([key,[label]])=>'<button data-do="start" data-key="'+key+'">'+esc(label)+'</button>').join('')+'</div></section>';
  $('messages').innerHTML=!items.length?empty:'<div class="thread">'+items.map((m,i)=>{
    const flag=m.manual?'External chat':m.engine;
    return '<article><div class="user">'+esc(m.request)+'</div><div class="assistant">'+avatar+'<div class="answer">'+
      '<div class="byline"><strong>Clawed Midgets</strong><span>'+esc(flag)+'</span></div>'+
      operations(m)+'<div class="answerText '+(m.error?'error':'')+'">'+esc(m.error||m.reply)+'</div>'+
      (m.version?'<button class="version" data-do="restore" data-n="'+i+'" title="View or restore version">'+
      '<span class="versionicon" style="background:'+themes[m.version.theme]+';color:'+(m.version.theme==='midnight'?'white':'#292735')+'">'+icon('layers',19)+'</span><span><b>'+esc(m.version.title)+'</b><small>Version '+m.number+'</small></span>'+icon('eye',17)+'</button>':'')+
      (m.pending?'':'<div class="turntools"><button data-do="copyReply" data-n="'+i+'" title="Copy response">'+icon('copy',15)+'</button>'+
       (m.imported?'':'<button data-do="retry" data-n="'+i+'" title="Reuse prompt">'+icon('refresh',15)+'</button>')+'</div>')+
      '</div></div></article>';
  }).join('')+'</div>';
  $('messages').scrollTop=$('messages').scrollHeight;
}
function composer() {
  const c=current(), busy=activeJob?.chat===c;
  const a=$('input');
  a.style.height='auto';
  a.style.height=Math.min(165,Math.max(52,a.scrollHeight))+'px';
  $('send').innerHTML=icon(busy?'stop':'up',21);
  $('send').disabled=!busy&&(!a.value.trim()||!!activeJob);
  $('send').title=busy?'Stop':'Send message';
  $('provider').innerHTML=icon(provider.mode==='offline'?'cpu':'spark',16)+esc(provider.name)+icon('down',14);
  $('hint').textContent=provider.mode==='manual'?'Send copies a prompt for your assistant. Import its JSON reply.':
    provider.mode==='offline'?'Offline mode · Choose a provider for AI chat':'Enter to send · Shift + Enter for a new line';
  const count=c.doc?.blocks.find(b=>b.type==='counter');
  const prompts=c.doc?[...(count?['Set goal to '+(count.goal===10?8:10)]:[]),c.doc.theme==='lilac'?'Make it mint':'Make it lilac',
    c.doc.celebrate===false?'Enable celebrations':completion(c.doc).length?'Disable celebrations':'Add a checklist']:[];
  $('suggestions').innerHTML=prompts.map(p=>'<button data-do="suggest">'+p+'</button>').join('');
}
function addVersion(c,m,doc) {
  validate(doc);
  m.version=structuredClone(doc);
  m.number=c.messages.filter(t=>t.version).length+1;
  c.doc=structuredClone(doc);
  if(c.title==='New chat') c.title=doc.title;
}
function commit(c,m) {
  c.messages.push(m); c.time=Date.now();
  if(c.title==='New chat') c.title=m.request.slice(0,44);
  if(c===current()) draw(); else sidebar();
  persist();
}
async function send(input,starter=null) {
  if(activeJob||!input.trim()) return;
  const c=current(), mode=starter?'offline':provider.mode;
  const turn={request:input.trim(),reply:'',steps:[],engine:starter?'Starter':provider.name,open:true};
  const job={chat:c,turn:{...turn,pending:true}};
  activeJob=job; c.draft=''; $('input').value='';
  const step=line=>{turn.steps.push(line);if(current()===c)conversation();};
  composer();
  try{
    let result;
    if(mode==='offline') {
      if(!starter)step('parse local edit');
      const last=c.messages.at(-1);
      let request=input;
      if(!starter && last?.needs==='date' && /^\d{4}-\d\d-\d\d$/.test(input.trim()))
        request=last.request+' on '+input.trim();
      if(!starter && last?.needs==='series' && /^\d+(?:\s*,\s*\d+)+$/.test(input.trim()))
        request=last.request+' '+input.trim();
      result=offline(request,c.doc,examples,step,starter);
      if(result.needs)turn.needs=result.needs;
    } else if(mode==='manual'){
      step('copy widget instructions');
      await host('copy',{text:instruction(instructions,c,input,true)});
      turn.manual=true;
      result={reply:'Prompt copied. Paste it into ChatGPT or another assistant, then use Import widget to paste the JSON reply here.',widget:null};
    } else {
      step('apply widget design guidance');
      const call=host('generate',instruction(instructions,c,input,false),step);
      job.id=call.id;
      const raw=await call;
      step('parse assistant reply');
      result=parseReply(raw);
    }
    if(result.widget) {
      designDefaults(result.widget,c.doc,input);
      step('validate widget v1');
      if(result.widget.celebrate!==false){
        const types=result.widget.blocks.map(b=>b.type);
        if(types.includes('counter'))step('enable goal feedback');
        if(types.includes('check'))step('enable checklist completion');
      }
      addVersion(c,turn,result.widget);
      step('render preview');
      tab='preview'; state.hide=false;
    }
    turn.reply=result.reply;
  } catch(e){turn.error=e.message;}
  finally{activeJob=null;commit(c,turn);composer();}
}
function starterChat(key){
  if(activeJob) return toast('Wait for the current request to finish.');
  let c=current();
  if(c?.messages.length||c?.draft||!c)c=fresh();
  c.title=starters[key][0]; c.starter=key;
  $('workspace').classList.remove('sideOverlay');
  send(starters[key][1],key);
}

function blockMarkup(b,i) {
  const label='<span class="blocklabel">'+esc(b.label)+'</span>';
  const button=(name,change,aria)=>'<button title="'+aria+'" data-do="touch" data-n="'+i+'" data-step="'+change+'">'+icon(name,18)+'</button>';
  if(b.type==='counter')return '<div class="counter"><div>'+label+'<div class="value">'+b.value+' <span>/ '+b.goal+'</span></div></div>'+
    '<div class="pair">'+button('minus',-1,'Decrease')+button('plus',1,'Increase')+'</div></div><div class="progress"><div style="width:'+Math.min(100,b.value/b.goal*100)+'%"></div></div>';
  if(b.type==='check')return '<button data-do="touch" data-step="1" data-n="'+i+'" class="check '+(b.checked?'done':'')+'"><i>'+(b.checked?icon('check',13):'')+'</i>'+esc(b.label)+'</button>';
  if(b.type==='countdown'){
    const days=Math.round((Date.parse(b.date)-Date.parse(localDate()))/86400000);
    return label+'<b class="days">'+(days?Math.abs(days)+(Math.abs(days)>1?' days':' day')+(days<0?' ago':' left'):'Today')+'</b>';
  }
  if(b.type==='chart')return label+'<div class="bars">'+b.values.map(v=>'<i title="'+v+'" style="height:'+Math.max(6,100*v/Math.max(1,...b.values))+'%"></i>').join('')+'</div>';
  return label+'<div class="widgettext">'+(b.type==='text'?esc(b.text):'Connect a feed on your phone')+'</div>';
}
function celebrate(before,doc){
  const won=completion(doc).find(id=>!before.includes(id));
  if(won===undefined)return;
  const card=document.querySelector('.widget');
  if(!card)return;
  $('milestone').textContent=won==='checklist'?'All tasks complete':doc.blocks[won].label+' goal reached';
  if(matchMedia('(prefers-reduced-motion: reduce)').matches)return;
  const burst=document.createElement('div');
  burst.className='burst';
  burst.setAttribute('aria-hidden','true');
  const palette=['#7540ca','#ffb81c','#ed5495','#007b72','#fffdf2'];
  for(let i=0;i<24;i++){
    const chip=document.createElement('i');
    const angle=i/24*2*Math.PI;
    const radius=0.62+(i%4)*.12;
    chip.style.cssText='--dx:'+Math.round(Math.cos(angle)*card.clientWidth*.55*radius)+'px;--dy:'+
      Math.round(Math.sin(angle)*card.clientHeight*.56*radius)+'px;--spin:'+(i*59%500+180)+'deg;background:'+palette[i%5]+';animation-delay:'+(i%5)*23+'ms';
    burst.append(chip);
  }
  card.append(burst);
  setTimeout(()=>burst.remove(),1150);
}
function device(doc) {
  const android=state.platform==='Android';
  const size=state.size;
  const limit=android?{small:1,medium:2,large:4}[size]:sizes[size];
  let card='<div class="emptyCard">'+icon('layers',22)+'<b>Widget preview</b><span>Your design will appear here</span></div>';
  if(doc){
    const blocks=doc.blocks.slice(0,limit);
    const done=completion(doc);
    const success=done.some(id=>id!=='checklist')?'Goal reached':done.length?
      (doc.blocks.some(b=>b.type==='counter')?'List done':'All done'):'';
    card='<div class="widget '+size+(doc.theme==='midnight'?' night':'')+'" style="background:'+themes[doc.theme]+'"><div class="wtitle">'+
      '<strong>'+esc(doc.title)+'</strong>'+(success?'<span class="achievement" title="'+success+'">'+icon('check',13)+'<span>'+success+'</span></span>':'')+(doc.blocks.length>limit?'<small>+'+(doc.blocks.length-limit)+'</small>':'')+'</div>'+
      blocks.map((b,i)=>'<div class="block">'+blockMarkup(b,i)+'</div>').join('')+'</div>';
  }
  const tint=android?'android':'apple';
  return '<div class="phone '+tint+'"><div class="glass">'+
    '<svg class="wallpaper" viewBox="0 0 300 620" preserveAspectRatio="xMidYMid slice" aria-hidden="true"><defs>'+
    '<linearGradient id="wall" x2=".3" y2="1"><stop stop-color="#b6c4ff"/><stop offset=".45" stop-color="#dfcefa"/><stop offset=".8" stop-color="#ffccb9"/></linearGradient>'+
    '<linearGradient id="fold" x1="0" y1="1" x2=".8" y2="0"><stop stop-color="#6744ab"/><stop offset=".43" stop-color="#a68aea"/><stop offset=".72" stop-color="#edb6e6"/><stop offset="1" stop-color="#ffdfc6"/></linearGradient>'+
    '<linearGradient id="petal" x2=".75" y2=".6"><stop stop-color="#f9b1cf"/><stop offset=".6" stop-color="#fbd7ca"/><stop offset=".85" stop-color="#d398dc"/><stop offset="1" stop-color="#9274d1"/></linearGradient>'+
    '<linearGradient id="swirl" x1=".9" y1=".1" x2=".3" y2=".9"><stop stop-color="#f9d4e7"/><stop offset=".24" stop-color="#c6afee"/><stop offset=".52" stop-color="#a08be4"/><stop offset="1" stop-color="#6253a4"/></linearGradient></defs>'+
    '<rect width="300" height="620" fill="url(#wall)"/><path d="M-40 210Q100 246 173 385T340 435V660H-40Z" fill="url(#petal)"/>'+
    '<path d="M325 130C175 276 265 343 82 418Q-60 478-36 655H330Z" fill="url(#fold)"/>'+
    '<path d="M321 265C305 450 15 357 -15 633H320Z" fill="url(#swirl)"/>'+
    '<path d="M320 372C242 526 61 465 2 643H320Z" fill="url(#fold)" opacity=".78"/></svg>'+
    '<div class="phonebar"><b id="clock">'+timeNow()+'</b><i></i><svg viewBox="0 0 46 12" width="45" height="12"><path fill="currentColor" d="M0 10V7h2v3zm3 0V5h2v5zm3 0V3h2v7zm3 0V1h2v9zM14 4Q20-1 26 4l-6 6z"/><rect x="30" y="2" width="14" height="8" rx="2" stroke="currentColor" fill="none"/><rect x="31.5" y="3.5" width="10.5" height="5" rx="1" fill="currentColor"/></svg></div>'+
    '<div class="homeWidget">'+card+(doc&&!android?'<span class="appLabel">Clawed Midgets</span>':'')+'</div>'+
    '<div class="pager"><i></i><i></i><i></i></div>'+
    '<div class="dock" aria-hidden="true"><span>'+icon('chat',20)+'</span><span>'+icon('calendar',20)+'</span><span>'+icon('search',20)+'</span><img src="Clawed-Midgets.png" alt=""></div>'+
    '<div class="gesture"></div></div></div>';
}
function timeNow(){return new Date().toLocaleTimeString('en-US',{hour:'numeric',minute:'2-digit',hour12:true}).split(' ')[0];}
setInterval(()=>{if($('clock'))$('clock').textContent=timeNow();},30000);
function preview(){
  const doc=current().doc;
  $('export').disabled=!doc;
  $('previewTab').classList.toggle('active',tab==='preview');
  $('codeTab').classList.toggle('active',tab==='code');
  if(tab==='code'){
    $('canvas').innerHTML='<section class="source"><div><strong>widget.json</strong><button data-do="copyDoc">'+icon('copy',16)+'Copy</button></div><textarea aria-label="Widget JSON" id="source" spellcheck="false"></textarea><button class="primary" data-do="apply">Apply JSON</button></section>';
    $('source').value=doc?JSON.stringify(doc,null,2):'';
    return;
  }
  $('canvas').innerHTML='<div class="deviceBar">'+['Android','iOS'].map(p=>'<button class="'+(state.platform===p?'on':'')+'" data-do="platform">'+p+'</button>').join('')+'</div>'+
    '<div class="stage" id="stage">'+device(doc)+'</div>'+
    '<div class="sizebar">'+Object.keys(sizes).map((s,i)=>'<button data-do="size" data-key="'+s+'" class="'+(state.size===s?'on':'')+'"><i class="sz'+i+'"></i>'+s+'</button>').join('')+'</div>';
  scale();
}
function scale(){
  const el=$('stage');
  if(el)el.style.setProperty('--fit', Math.min(1.16,(el.clientWidth-24)/300,(el.clientHeight-4)/602));
}
new ResizeObserver(scale).observe($('canvas'));

function dialog(title,body) {
  $('dialog').innerHTML='<div class="modalhead"><h2>'+esc(title)+'</h2><button data-do="dismiss" title="Close">'+icon('close')+'</button></div>'+body+'<div id="dialogError" role="alert"></div>';
  if(!$('dialog').open) $('dialog').showModal();
}
function settings(){
  dialog('AI provider','<form id="settings"><label>Connection<select id="preset">'+presets.map(([name],i)=>'<option value="'+i+'" '+(name===provider.name?'selected':'')+'>'+esc(name)+'</option>').join('')+'</select></label>'+
    '<div id="api"><label>Full Chat Completions URL<input type="url" id="endpoint" placeholder="https://example.org/v1/chat/completions"></label>'+
    '<label>Model ID<input id="model" placeholder="provider/model" maxlength="200"></label><label>API key<input id="key" type="password" autocomplete="off" maxlength="4096"></label></div>'+
    '<p class="quiet" id="help"></p><button type="submit" class="primary">Save connection</button></form>');
  const refresh=()=>{
    const [name,mode,url,model]=presets[$('preset').value];
    const kept=provider.name===name;
    $('api').hidden=mode!=='api';
    $('endpoint').value=kept?provider.endpoint:url;
    $('model').value=kept?provider.model:model;
    $('key').value='';
    $('key').placeholder=kept&&provider.hasKey?'Blank keeps saved key':'Optional for keyless endpoints';
    $('help').textContent={
      offline:'Use built-in templates and simple edits without a model. Saving this choice clears the saved API key.',
      manual:'Copy a prompt into ChatGPT or another assistant, then paste its JSON here. Chat subscriptions and API billing are separate.',
      cli:'Uses the local OpenCode CLI and its selected model. Runs opencode run --format json --pure in a temporary folder. Your provider may charge for usage.',
      api:'Your request, five recent turns and current widget go to this endpoint. Windows protects the saved key for this user. Switching providers replaces it. Localhost can use HTTP.'
    }[mode];
  };
  refresh(); $('preset').onchange=refresh;
  $('endpoint').oninput=()=>{$('key').value='';$('key').placeholder='Enter key for this endpoint';};
  $('settings').onsubmit=async e=>{
    e.preventDefault();
    const [name,mode]=presets[$('preset').value],endpoint=$('endpoint').value.trim(),key=$('key').value.trim();
    try{
      provider=await host('settings',{provider:{name,mode,endpoint,model:$('model').value.trim(),key},
        retain:mode==='api'&&provider.hasKey&&!key&&provider.endpoint===endpoint&&provider.name===name});
      $('dialog').close();composer();toast('Using '+provider.name);
    }catch(e){$('dialogError').textContent=e.message;}
  };
}
function loadDoc(doc,desc) {
  if(activeJob) throw Error('Wait until the active request finishes.');
  const c=current(),m={request:desc,reply:'Preview updated. The previous versions are saved in this chat.',engine:'Local',imported:true,steps:['validate widget v1','render preview']};
  addVersion(c,m,doc);
  state.hide=false;tab='preview';commit(c,m);
}
function importBox(){
  dialog('Import a widget','<p class="quiet">Load a Clawed Midgets file or paste the JSON from your assistant.</p>'+
    '<button data-do="choose" class="secondary">'+icon('import',16)+'Choose JSON file</button><textarea id="paste" placeholder="Paste widget JSON here" maxlength="32768" spellcheck="false"></textarea>'+
    '<button class="primary" data-do="apply">Preview widget</button>');
}
async function transfer(platform,mode='qr') {
  const doc=validate(current().doc);
  const android=platform==='Android';
  const tab=(key,label)=>'<button data-do="transfer" data-key="'+key+'" aria-pressed="'+(key===platform)+'">'+label+'</button>';
  const change=(key,label)=>'<button data-do="transfer" data-key="'+platform+'" data-mode="'+key+'">'+label+'</button>';
  const finish=android?'Tap <b>Save &amp; pin</b>, then confirm on your Home Screen.':
    'Tap <b>Save</b>. Hold the Home Screen and choose <b>Edit → Add Widget → Clawed Midgets</b>.';
  const panel=(content,steps,actions)=> {
    dialog('Send to phone','<section class="transfer"><div class="transferTop"><strong>'+esc(doc.title)+'</strong><div>'+
      tab('Android','Android')+tab('iOS','iPhone')+'</div></div><div class="transferBody">'+content+
      '<ol>'+steps.map(s=>'<li><span>'+s+'</span></li>').join('')+'</ol></div><div class="transferFoot">'+actions+'</div></section>');
  };
  const file=(big=false)=>panel('<div class="fileCard">'+icon('download',32)+'<b>widget.json</b>'+
    (big?'<span>This design is too large for a single QR code.</span>':'')+
    '<button data-do="export" class="primary">Save file</button></div>',
    ['Save the widget file on this computer.', 'Move it to '+(android?'your phone’s Downloads folder':'the Files app on your iPhone')+' with a cable, cloud drive or message to yourself.',
     'Open Clawed Midgets and tap <b>Import file</b>. Choose <b>widget.json</b>. '+finish],
    (big?'':change('qr','Show QR code'))+change('setup',android?'Get Android app':'iPhone setup'));
  if(mode==='file')return file();
  const setup=mode==='setup';
  if(setup && !android) {
    panel('<div class="fileCard">'+icon('phone',34)+'<b>iOS 17 or later</b><span>Requires a signed build</span></div>',
      ['There is no App Store or TestFlight download yet.','Install the iPhone app using Xcode on a Mac. The setup guide is in the project README.',
       'Once installed, come back to the widget QR code and scan it inside the app.'],
      change('qr','Back to widget')+'<button data-do="iosGuide">Copy setup link</button>');
    return;
  }
  const qr='<div class="scanCard"><img id="transferQR" alt="'+(setup?'Android installer':'Widget')+' QR code">'+
    '<span>'+(setup?'Android 12+ · GitHub APK':'Offline · Anyone who scans gets a copy')+'</span></div>';
  panel(qr,setup?
    ['Open your phone’s <b>Camera</b> and scan this code.','Download and install the Clawed Midgets APK from GitHub.','Return to the widget code and scan it inside <b>Clawed Midgets</b>.']:
    ['Open <b>Clawed Midgets</b> on your '+(android?'Android phone':'iPhone')+'.','Tap <b>Scan QR</b> and point the camera at this code.',finish],
    setup?change('qr','Back to widget'):change('file',icon('download',16)+'Use a file instead')+change('setup',android?'Get Android app':'iPhone setup'));
  const image=$('transferQR');
  const source=await (setup?host('installQR'):host('widgetQR',{json:JSON.stringify(doc)}));
  if(!image.isConnected || !$('dialog').open)return;
  if(!source)return file(true);
  image.src=source;
}
function chatMenu(c,rename=false) {
  dialog('Chat options','<form id="rename"><label>Chat name<input maxlength="70" required id="name"></label><div class="line"><button data-do="remove" type="button" class="danger">'+icon('trash',16)+'Delete chat</button><button class="primary">Save</button></div></form>');
  $('name').value=c.title;
  if(rename)$('name').select();
  $('rename').onsubmit=e=>{e.preventDefault();if($('name').value.trim()){c.title=$('name').value.trim();$('dialog').close();draw();persist();}};
  $('dialog').querySelector('.danger').dataset.id=c.id;
}
function confirmDelete(c) {
  if(activeJob?.chat===c)return toast('Stop the active request before deleting this chat.');
  dialog('Delete this chat?','<p class="quiet">This removes “'+esc(c.title)+'” and all its saved versions from this computer.</p><div class="line"><button data-do="dismiss">Cancel</button><button id="confirm" class="danger">Delete chat</button></div>');
  $('confirm').onclick=()=>{
    state.chats=state.chats.filter(x=>x!==c);
    if(!state.chats.length)fresh();
    if(!current())state.selected=state.chats[0].id;
    $('dialog').close();draw();persist();
  };
}

async function act(b) {
  const {do:action,id,n,key}=b.dataset,c=current(),other=state.chats.find(t=>t.id===id)||c;
  switch(action){
    case 'dismiss':$('dialog').close();return;
    case 'new':return begin();
    case 'start':return starterChat(key);
    case 'select':return select(id);
    case 'rename':case 'more':return chatMenu(other,action==='rename');
    case 'remove':return confirmDelete(other);
    case 'settings':return settings();
    case 'side':
      if(innerWidth<1060){$('workspace').classList.toggle('sideOverlay');return;}
      state.fold=!state.fold;break;
    case 'toggle':
      if(innerWidth<870){$('workspace').classList.toggle('rightOverlay');return;}
      state.hide=!state.hide;break;
    case 'suggest':return send(b.textContent);
    case 'view':tab='preview';return preview();
    case 'code':tab='code';return preview();
    case 'platform':state.platform=b.textContent;preview();return persist();
    case 'size':state.size=key;preview();return persist();
    case 'touch':{
      if(activeJob?.chat===c) return toast('Wait for the reply before testing controls.');
      const before=completion(c.doc);
      const row=c.doc.blocks[n];
      if(row.type==='counter')row.value=Math.min(999999,Math.max(0,row.value+Number(b.dataset.step)));
      if(row.type==='check')row.checked=!row.checked;
      $('milestone').textContent='';
      preview();composer();celebrate(before,c.doc);return persist();
    }
    case 'copyDoc':await host('copy',{text:$('source').value});return toast('JSON copied');
    case 'copyReply':await host('copy',{text:c.messages[n].reply||c.messages[n].error});return toast('Copied');
    case 'retry':c.draft=c.messages[n].request;composer();$('input').focus();return;
    case 'restore':{
      const m=c.messages[n];
      if(JSON.stringify(m.version)===JSON.stringify(c.doc)){
        state.hide=false;tab='preview';draw();persist();return;
      }
      dialog('Restore version '+m.number+'?', '<p class="quiet">Replace the preview with this saved design and its progress. This creates another version.</p><button class="primary" id="confirm">Restore version</button>');
      $('confirm').onclick=()=>{if(activeJob)return toast('Wait for generation to finish.');loadDoc(m.version,'Restore version '+m.number);$('dialog').close();};return;
    }
    case 'transfer':return transfer(key||state.platform,b.dataset.mode);
    case 'iosGuide':
      await host('copy',{text:'https://github.com/rajpreetcodes/Clawed-Midgets#iphone-setup'});
      b.textContent='Setup link copied';return;
    case 'export':
      if(await host('export',{json:JSON.stringify(validate(c.doc))}))b.textContent='Saved ✓';
      return;
    case 'import':return importBox();
    case 'choose':$('file').click();return;
    case 'apply':{
      const doc=parseReply(($('dialog').open?$('paste'):$('source')).value).widget;
      if(!doc)throw Error('Paste the complete widget JSON.');
      loadDoc(doc,'Import '+doc.title);
      $('dialog').close();return;
    }
  }
  draw();persist();
}
$('file').onchange=async()=>{
  const f=$('file').files[0];if(!f)return;
  if(f.size>16384)$('dialogError').textContent='The file must be 16 KiB or smaller.';
  else $('paste').value=await f.text();
  $('file').value='';
};
document.addEventListener('click',e=>{
  const b=e.target.closest('button[data-do]');
  if(!b)return;
  e.preventDefault();
  act(b).catch(e=>{if($('dialog').open)$('dialogError').textContent=e.message;else toast(e.message);});
});
$('dialog').onclose=()=>{$('dialog').innerHTML='';};
$('search').oninput=sidebar;
let saveTimer;
$('input').oninput=()=>{
  current().draft=$('input').value;composer();clearTimeout(saveTimer);saveTimer=setTimeout(persist,350);
};
$('input').onkeydown=e=>{
  if(e.key==='Enter'&&!e.shiftKey&&!e.isComposing){e.preventDefault();if(!activeJob)$('composer').requestSubmit();}
};
$('composer').onsubmit=e=>{
  e.preventDefault();
  if(activeJob?.chat===current()&&activeJob.id)host('cancel',{target:activeJob.id});
  else send($('input').value);
};
document.addEventListener('keydown',e=>{
  if($('dialog').open)return;
  if(e.key==='Escape') $('workspace').classList.remove('rightOverlay','sideOverlay');
  if(e.ctrlKey&&e.key.toLowerCase()==='k'){
    e.preventDefault();state.fold=false;$('workspace').classList.remove('hiddenSide');
    if(innerWidth<1060)$('workspace').classList.add('sideOverlay');
    $('search').focus();
  }
  if(e.ctrlKey&&e.key.toLowerCase()==='n'){e.preventDefault();begin();}
});
async function boot(){
  const data=await host('load');
  ({examples,instructions,provider}=data);
  state=data.state||{chats:[],platform:'Android',size:'medium',hide:false,fold:false};
  if(!state.chats.length)starterChat('water');else draw();
  window.ready=true;
}
boot().catch(e=>{$('messages').textContent='Could not open the workspace. '+e.message;});
