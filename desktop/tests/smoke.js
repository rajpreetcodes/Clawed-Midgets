(async()=>{
  const pause=ms=>new Promise(r=>setTimeout(r,ms));
  const check=(x,m)=>{if(!x)throw Error(m)};
  try {
    for(let i=0; i<35&&!window.ready; i++)await pause(100);
    check(window.ready,'Boot: '+document.body.innerText.slice(0,300));
    check(current().doc.blocks[0].value===3,'Starter failed');
    const original=current().id;
    document.querySelector('[data-step="1"]').click();
    check(current().doc.blocks[0].value===4,'Preview increment');
    document.querySelector('[data-step="-1"]').click();
    check(current().doc.blocks[0].value===3,'Preview decrement');
    document.querySelector('[data-do="new"]').click();
    check(!current().doc,'New chat inherited preview');
    $('input').value='Make a lilac water tracker with a goal of 12';
    $('input').dispatchEvent(new Event('input'));
    $('send').click();
    check(current().doc.blocks[0].goal===12 && current().doc.theme==='lilac','Send prompt');
    await send('Add a task: Phone');
    check(current().doc.blocks[1].label==='Phone','Follow up');
    $('codeTab').click();
    check(JSON.parse($('source').value).blocks.length===2,'JSON view');
    $('source').value='{"version":3}';
    document.querySelector('[data-do="apply"]').click();
    await pause(80);
    check(current().doc.blocks.length===2,'Invalid replaced preview');
    await persist();
    const backup=await host('load');
    check(backup.state.chats.length===2,'Saved history');
    const server=TEST_ENDPOINT;
    const metadata=await host('settings',{provider:{mode:'api',name:'Custom endpoint',endpoint:server||'https://example.invalid/v1/chat/completions',key:'fixture-only',model:'fixture'}});
    check(metadata.hasKey&&!metadata.key,'Key storage');
    check((await host('load')).provider.hasKey,'Key persistence');
    if(server){
      provider=metadata;
      await send('Change the goal to 17');
      check(current().doc.blocks[0].goal===17,'Connected edit: '+JSON.stringify(current().messages.at(-1)));
      check(current().messages.at(-1).steps.some(s=>s==='POST '+server),'Real command log');
      await send('Explain the change');
      check(current().messages.at(-1).reply==='You changed the goal.'&&current().doc.blocks[0].goal===17,'Conversation context');
      await send('Simulate invalid data');
      check(current().messages.at(-1).error&&current().doc.blocks[0].goal===17,'Rejected invalid AI output');
      await send('Simulate rate limit');
      check(current().messages.at(-1).error.includes('429')&&current().doc.blocks[0].goal===17,'Handle provider error');
    }
    provider=await host('settings',{provider:{mode:'offline',name:'Offline',endpoint:'',key:'',model:''}});
    check(!(await host('load')).provider.hasKey,'Disconnect');
    state.chats=state.chats.filter(c=>c.id===original);
    select(original);
    check(current().doc.blocks[0].goal===8,'Switch chats');
    $('toast').classList.remove('show');
    await pause(350);
    window.testResult='passed';
  }catch(e){window.testResult=String(e)+' '+e.stack}
})();
