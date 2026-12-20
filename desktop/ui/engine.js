'use strict';

const themes = { paper:'#fff9ed', mint:'#a9edda', lilac:'#d9ccff', peach:'#ffd4b4', midnight:'#302040' };
const sizes = { small:1, medium:2, large:4 };
const presets = [
  ['Offline','offline','',''],
  ['OpenCode CLI','cli','',''],
  ['OpenAI','api','https://api.openai.com/v1/chat/completions','gpt-5.4-mini'],
  ['OpenRouter','api','https://openrouter.ai/api/v1/chat/completions','openrouter/auto'],
  ['Gemini','api','https://generativelanguage.googleapis.com/v1beta/openai/chat/completions','gemini-3.5-flash-lite'],
  ['Anthropic','api','https://api.anthropic.com/v1/chat/completions','claude-sonnet-4-6'],
  ['OpenCode Console','api','https://opencode.ai/inference/openai/v1/chat/completions','kimi-k3'],
  ['Custom endpoint','api','',''],
  ['ChatGPT / copy prompt','manual','','']
];
const starters = {
  water:['Water tracker','Make a mint water tracker with a goal of 8 glasses. I already drank 3.'],
  checklist:['Before I leave','Make a peach checklist for the things I need before leaving home.'],
  scoreboard:['Pickleball score','Make a midnight scoreboard. First to 11 wins.'],
  countdown:['New Year countdown','Count down to the new year in lilac.'],
  overview:['Study desk','Create a study dashboard with a chart, a counter and a checklist.']
};

function validate(d) {
  const text = (x,n) => typeof x==='string' && x.trim() && [...x].length<=n && x.isWellFormed();
  const exact = (o,list) => o && typeof o==='object' && !Array.isArray(o)
    && Object.keys(o).length===list.length && list.every(k=>Object.hasOwn(o,k));
  const num = n => Number.isInteger(n) && n>=0 && n<=999999;
  const date = s => typeof s==='string' && /^\d{4}-\d\d-\d\d$/.test(s) && !s.startsWith('0000')
    && !isNaN(Date.parse(s)) && new Date(s).toISOString().slice(0,10)===s;
  const fields=['version','theme','title','blocks'];
  if(typeof d?.celebrate==='boolean') fields.push('celebrate');
  if(!exact(d,fields) || d.version!==1 || !text(d.title,48)
    || !Object.hasOwn(themes,d.theme) || typeof d.theme!=='string' || !Array.isArray(d.blocks)
    || d.blocks.length<1 || d.blocks.length>8 || new TextEncoder().encode(JSON.stringify(d)).length>16384)
    throw Error('Expected a v1 widget with a title, theme and 1–8 blocks, under 16 KiB.');
  let feed = false;
  for (const [i,b] of d.blocks.entries()) {
    const is = (...fields)=>exact(b,['type','label',...fields]);
    const valid = text(b?.label,64) && (
      (b.type==='text' && is('text') && text(b.text,240)) ||
      (b.type==='counter' && is('goal','value') && num(b.value) && num(b.goal) && b.goal>0) ||
      (b.type==='check' && is('checked') && typeof b.checked==='boolean') ||
      (b.type==='chart' && is('values') && Array.isArray(b.values) && b.values.length>=2 && b.values.length<=24 && b.values.every(num)) ||
      (b.type==='countdown' && is('date') && date(b.date)) ||
      (b.type==='feed' && !feed && is())
    );
    if(!valid) throw Error('Block '+(i+1)+' has unsupported fields or values. Use the shared v1 format.');
    if(b.type==='feed') feed = true;
  }
  return d;
}

function parseReply(raw) {
  const s=raw.trim().replace(/^\x60{3}(?:json)?\s*([\s\S]*?)\s*\x60{3}$/i,'$1');
  let parsed;
  try { parsed=JSON.parse(s); }
  catch {
    if(s && !/^[{[\x60]/.test(s)) return {reply:s.slice(0,4000),widget:null};
    throw Error('The response was not valid JSON. Try again or paste a complete document.');
  }
  if(typeof parsed?.reply==='string' && parsed.reply.trim())
    return {reply:parsed.reply.slice(0,4000),widget:parsed.widget==null?null:validate(parsed.widget)};
  return {reply:'Your widget is ready. Try the controls in Preview.',widget:validate(parsed)};
}

function localDate() {
  const d=new Date();
  return new Date(+d - d.getTimezoneOffset()*60000).toISOString().slice(0,10);
}

function instruction(base,chat,input,manual) {
  const history=chat.messages.slice(-5).map(m=>({user:m.request,assistant:m.reply}));
  const data={date:localDate(),history,current:chat.doc,request:input};
  if(manual) return base+'\nCurrent design and request:\n'+JSON.stringify(data);
  return {
    system:base+'\nDesktop chat contract: The JSON-only widget instructions above apply to the widget field. '+
      'Respond with {"reply":"brief answer","widget":null} for questions and conversation. '+
      'For a design or revision replace null with the complete v1 object. Briefly mention one useful choice you made and why, without repeating the request. '+
      'Do not run tools. The user message contains the original request, history and current document. Follow the latest request.',
    prompt:JSON.stringify(data)
  };
}

function completion(doc) {
  if(!doc || doc.celebrate===false) return [];
  const finished=doc.blocks.flatMap((b,i)=>b.type==='counter' && b.value>=b.goal? [i]:[]);
  const tasks=doc.blocks.filter(b=>b.type==='check');
  if(tasks.length && tasks.every(b=>b.checked)) finished.push('checklist');
  return finished;
}

function motionChoice(input) {
  if(/\b(no|without|disable|stop|turn off|remove|don't|do not)\s+(?:the |any |victory |goal )*(?:animations?|motion|confetti|celebrat\w*)\b|\bquiet mode\b/i.test(input)) return false;
  if(/\b(?:enable|restore|turn on|add) (?:the |goal )*(?:animations?|confetti|celebrations?)\b/i.test(input)) return true;
  return undefined;
}

function designDefaults(doc,previous,input) {
  const choice=motionChoice(input);
  if(choice===false || (choice===undefined && previous?.celebrate===false && doc.celebrate!==true)) doc.celebrate=false;
  if(choice===true || doc.celebrate===true) delete doc.celebrate;
  return doc;
}

// A small deterministic editor keeps the app useful before a provider is connected.
function offline(input,current,examples,step,starter) {
  const q=input.toLowerCase(), copy=structuredClone;
  let key=starter, d=current?copy(current):null;
  if(!key && (!d || /^(?:make|create|build|switch to|start)\b/.test(q))) {
    key=/water|hydrat|glasses/.test(q)?'water':/score|pickleball/.test(q)?'scoreboard':
      /study|dashboard|chart/.test(q)?'overview':/countdown|count down/.test(q)?'countdown':
      /checklist|tasks|to.do|list/.test(q)?'checklist':null;
    // "Make my water tracker dark" is an edit. Only replace an existing design on request.
    if(d && !/^(?:(?:make|create|build|start) (?:me )?(?:a |an |new )|switch to )/.test(q)) key=null;
  }
  let changed=false;
  if(key) {
    step('load '+key+'.json');
    d=copy(examples[key]);
    if(key==='water') { d.title='Water tracker'; d.blocks[0].label='Glasses today'; }
    if(key==='countdown') {
      const year=new Date().getFullYear()+1;
      d.blocks=[{type:'countdown',label:'Days until '+year,date:year+'-01-01'}];
      if(!/new year/.test(q) && !/\b\d{4}-\d\d-\d\d\b/.test(q))
        return {reply:'Which date should I count down to? Use YYYY-MM-DD.',needs:'date',widget:null};
    }
    if(key==='checklist') {
      const items=input.match(/\b(?:checklist|tasks|list)\s*:\s*([\s\S]+)/i)?.[1]
        ?.split(/[,\n;]+/).map(s=>s.trim()).filter(Boolean);
      if(items?.length) {
        d.title='Checklist';
        d.blocks=items.map(label=>({type:'check',label,checked:false}));
        step('create '+items.length+' checklist items');
      }
    }
    if(key==='overview' && !starter) {
      d.blocks=d.blocks.filter(b=>b.type==='counter' || b.type==='check');
      d.blocks[0].value=0;
      if(q.includes('chart')) {
        const series=q.match(/\b\d+(?:\s*,\s*\d+)+\b/)?.[0];
        if(!series) return {reply:'How many minutes did you study per session? Send the numbers separated by commas.',needs:'series',widget:null};
        d.blocks.push({type:'chart',label:'Study time (minutes)',values:series.split(',').map(Number)});
      }
    }
    changed=true;
  }
  if(d) {
    if(motionChoice(input)!==undefined) {
      designDefaults(d,current,input);
      step(d.celebrate===false?'disable celebrations':'enable celebrations');
      changed=true;
    }
    const theme=q.match(/\b(mint|peach|paper|lilac|midnight|purple|dark|green|light)\b/)?.[1];
    if(theme) {
      const next=({purple:'lilac',dark:'midnight',green:'mint',light:'paper'})[theme]||theme;
      if(next!==d.theme) step('set theme '+next);
      d.theme=next; changed=true;
    }
    const title=input.match(/^(?:rename(?: it)?(?: to)?|title|call it)\s+(.+)$/i)?.[1];
    if(title) { step('set title'); d.title=title; changed=true; }
    const count=d.blocks.find(b=>b.type==='counter');
    const goal=q.match(/(?:goal|target|first)(?: of| to| is| at)?\s*(\d+)/)?.[1] ||
      q.replace(/(?:drank|had|logged|log)\s+\d+\s*glasses?/g,'').match(/(\d+)\s*glasses/)?.[1];
    if(count && goal) {
      if(+goal!==count.goal) step('set goal '+goal);
      const match=d.blocks.length===2 && d.blocks.every(b=>b.type==='counter') &&
        (/^First to \d+$/.test(d.title) || /\bfirst to\b/.test(q));
      if(match) {
        d.blocks[1].goal=+goal;
        if(/^First to \d+$/.test(d.title)) d.title='First to '+goal;
      }
      count.goal=+goal; changed=true;
    }
    const value=q.match(/(?:drank|had|logged|value(?: to)?|count to)\s+(\d+)/)?.[1];
    if(count && (value || /^(?:please )?(?:reset|start over)\b/.test(q))) {
      count.value=+(value||0); step('set count '+count.value); changed=true;
    }
    const check=input.match(/^add (?:a )?(?:checkbox|task|checklist item|checklist)(?: for| called|:)?\s*(.*)/i);
    if(check && !key) {
      d.blocks.push({type:'check',label:check[1]||'Daily reminder',checked:false});
      step('add check'); changed=true;
    }
    const note=input.match(/^add (?:a )?note[: ]+(.+)$/i);
    if(note) { d.blocks.push({type:'text',label:'Note',text:note[1],}); step('add text'); changed=true; }
    if(/^remove last block/.test(q) && d.blocks.length>1) { d.blocks.pop(); step('remove last block'); changed=true; }
    const date=q.match(/\b\d{4}-\d\d-\d\d\b/)?.[0];
    const countdown=d.blocks.find(b=>b.type==='countdown');
    if(date && countdown && !note && !title) {
      countdown.date=date;
      if(key==='countdown') {
        d.title=input.match(/count\s*down (?:to|for) (.+?) (?:on |for )?\d{4}-/i)?.[1] || 'Countdown';
        countdown.label='Time remaining';
      } else if(/^Days until \d+$/.test(countdown.label)) {
        countdown.label='Time remaining';
        if(d.title==='New year') d.title='Countdown';
      }
      step('set date '+date); changed=true;
    }
  }
  if(!changed) return {reply:'Offline mode handles starters and simple edits like “Make a water tracker”, “Set goal to 10” or “Add a task: Stretch”. Connect an AI provider for free-form requests.',widget:null};
  const water=key==='water'&&d.blocks[0].value;
  return {widget:d,reply:key==='water'?'Your tracker starts at '+water+' of '+d.blocks[0].goal+' glasses. Use + to log a glass and − to undo a tap.'+(d.celebrate===false?'':' A small celebration marks your goal.'):
    key?'Your '+d.title+' widget is ready. Try it in the preview or tell me what to change.':
    'Updated '+d.title+'. You can restore the previous version from this chat.'};
}
