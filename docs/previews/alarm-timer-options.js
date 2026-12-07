const icons={"clock": "<path opacity=\"0.62\" fill-rule=\"nonzero\" d=\"M12 22C17.5228 22 22 17.5228 22 12C22 6.47715 17.5228 2 12 2C6.47715 2 2 6.47715 2 12C2 17.5228 6.47715 22 12 22Z\"/><path opacity=\"1\" fill-rule=\"evenodd\" d=\"M12 7.25C12.4142 7.25 12.75 7.58579 12.75 8V11.6893L15.0303 13.9697C15.3232 14.2626 15.3232 14.7374 15.0303 15.0303C14.7374 15.3232 14.2626 15.3232 13.9697 15.0303L11.4697 12.5303C11.329 12.3897 11.25 12.1989 11.25 12V8C11.25 7.58579 11.5858 7.25 12 7.25Z\"/>", "alarm": "<path opacity=\"0.62\" fill-rule=\"nonzero\" d=\"M12.0008 22C16.837 22 20.7575 18.1162 20.7575 13.3253C20.7575 8.53446 16.837 4.65069 12.0008 4.65069C7.16463 4.65069 3.24414 8.53446 3.24414 13.3253C3.24414 18.1162 7.16463 22 12.0008 22Z\"/><path opacity=\"1\" fill-rule=\"nonzero\" d=\"M11.9988 8.74671C12.4018 8.74671 12.7282 9.07023 12.7283 9.46937V13.026L14.9471 15.2233C15.232 15.5056 15.232 15.9634 14.9471 16.2457C14.6621 16.5278 14.2008 16.5278 13.9158 16.2457L11.4832 13.8366C11.3464 13.701 11.2693 13.5166 11.2693 13.3248V9.46937C11.2695 9.07031 11.596 8.74684 11.9988 8.74671Z\"/><path opacity=\"1\" fill-rule=\"nonzero\" d=\"M7.23516 2.10999C7.57686 1.89853 8.02644 2.00107 8.24004 2.33949C8.45358 2.67795 8.35013 3.12391 8.0086 3.33558L4.11602 5.74574C3.77434 5.95693 3.32465 5.85362 3.11114 5.51527C2.89758 5.17677 3.00097 4.73081 3.34258 4.51917L7.23516 2.10999Z\"/><path opacity=\"1\" fill-rule=\"nonzero\" d=\"M15.7596 2.33949C15.9732 2.00107 16.4228 1.89854 16.7645 2.10999L20.657 4.51917C20.9986 4.73081 21.102 5.17677 20.8885 5.51527C20.675 5.85362 20.2253 5.95693 19.8836 5.74574L15.991 3.33558C15.6495 3.12391 15.546 2.67794 15.7596 2.33949Z\"/>", "timer": "<path opacity=\"1\" fill-rule=\"evenodd\" d=\"M12 2C7.86697 2 5.80046 2 5.19825 3.29918C5.14649 3.41086 5.10282 3.52686 5.06765 3.6461C4.65857 5.0333 6.11981 6.64111 9.0423 9.85674L11 12H13L14.9577 9.85674C17.8802 6.64111 19.3414 5.0333 18.9323 3.6461C18.8972 3.52686 18.8535 3.41086 18.8017 3.29918C18.1995 2 16.133 2 12 2Z\"/><path opacity=\"0.62\" fill-rule=\"nonzero\" d=\"M5.19825 20.7008C5.80046 22 7.86697 22 12 22C16.133 22 18.1995 22 18.8017 20.7008C18.8535 20.5891 18.8972 20.4731 18.9323 20.3539C19.3414 18.9667 17.8802 17.3589 14.9577 14.1433L13 12H11L9.0423 14.1433C6.11981 17.3589 4.65857 18.9667 5.06765 20.3539C5.10282 20.4731 5.14649 20.5891 5.19825 20.7008Z\"/>", "stopwatch": "<path opacity=\"0.62\" fill-rule=\"nonzero\" d=\"M12 22C16.9706 22 21 17.9706 21 13C21 8.02944 16.9706 4 12 4C7.02944 4 3 8.02944 3 13C3 17.9706 7.02944 22 12 22Z\"/><path opacity=\"1\" fill-rule=\"nonzero\" d=\"M12 8.25C12.4142 8.25 12.75 8.58579 12.75 9V13C12.75 13.4142 12.4142 13.75 12 13.75C11.5858 13.75 11.25 13.4142 11.25 13V9C11.25 8.58579 11.5858 8.25 12 8.25Z\"/><path opacity=\"1\" fill-rule=\"nonzero\" d=\"M14 1C14.4142 1 14.75 1.33579 14.75 1.75C14.75 2.16421 14.4142 2.5 14 2.5H10C9.58579 2.5 9.25 2.16421 9.25 1.75C9.25 1.33579 9.58579 1 10 1H14Z\"/>", "next": "<path opacity=\"1\" fill-rule=\"nonzero\" d=\"M12.4044 8.30273L15.8351 11.6296C16.0549 11.8428 16.0549 12.1573 15.8351 12.3704L9.20467 18.8001C8.79094 19.2013 8 18.9581 8 18.4297V12.7071L12.4044 8.30273Z\"/><path opacity=\"0.62\" fill-rule=\"nonzero\" d=\"M8.00012 11.2929L8.00012 5.5703C8.00012 5.04189 8.79106 4.79869 9.20479 5.1999L11.6865 7.60648L8.00012 11.2929Z\"/>", "bell": "<path opacity=\"0.62\" fill-rule=\"nonzero\" d=\"M18.7491 9V9.7041C18.7491 10.5491 18.9903 11.3752 19.4422 12.0782L20.5496 13.8012C21.5612 15.3749 20.789 17.5139 19.0296 18.0116C14.4273 19.3134 9.57274 19.3134 4.97036 18.0116C3.21105 17.5139 2.43882 15.3749 3.45036 13.8012L4.5578 12.0782C5.00972 11.3752 5.25087 10.5491 5.25087 9.7041V9C5.25087 5.13401 8.27256 2 12 2C15.7274 2 18.7491 5.13401 18.7491 9Z\"/><path opacity=\"1\" fill-rule=\"nonzero\" d=\"M7.24316 18.5452C7.8941 20.5504 9.77767 22 11.9998 22C14.222 22 16.1055 20.5504 16.7565 18.5452C13.611 19.1355 10.3886 19.1355 7.24316 18.5452Z\"/>"};
const $=q=>document.querySelector(q),phone=$('#phone'),screenBox=$('#screen'),dlg=$('#dialog');
const esc=v=>String(v??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const svg=k=>'<svg class="svg" viewBox="0 0 24 24" aria-hidden="true">'+icons[k]+'</svg>';
const attr=(act,...args)=>'data-a="'+esc(JSON.stringify([act,...args]))+'"';
function button(html,act,args=[],cls='secondary',extra=''){return '<button '+attr(act,...args)+' class="'+cls+'" '+extra+'>'+html+'</button>'}
const row=(l,r)=>'<div class="row"><div class="grow">'+l+'</div>'+r+'</div>';
const fmt=(d,opts)=>new Intl.DateTimeFormat('en-US',{timeZone:'UTC',...opts}).format(d).replace(/\u202f/g,' ');
const dt=a=>new Date(a.date+'T'+a.time+':00Z'),at=a=>fmt(dt(a),{hour:'numeric',minute:'2-digit'}),day=a=>fmt(dt(a),{weekday:'short',month:'short',day:'numeric'});
const nowDate='2026-12-07T17:09',padded=n=>String(n).padStart(2,'0');
const display=s=>{s=Math.max(0,Math.ceil(s));return (s>=3600?Math.floor(s/3600)+':'+padded(Math.floor(s/60)%60):Math.floor(s/60))+':'+padded(s%60)};
const sampleAlarm=()=>[{date:'2026-12-08',time:'07:00',on:true,id:1},{date:'2026-12-12',time:'09:30',on:true,id:2}];
const alarmStates=[['scheduled','Scheduled · Tue 7 AM'],['empty','No alarms'],['blocked','Exact alarms blocked']];
const timerStates=[['new','Empty entry'],['editing','Edit · 1 h 04 m 30 s'],['invalid','Invalid entry'],['running','One running'],['concurrent','Three concurrent'],['widget','Widget prefill · 5 min']];
const descriptions={type:['Let the time speak first.','A plain reading line gives 7:00 AM the most space. The date stays directly under it. Recommended for a next-morning alarm.'],week:['Put the wake-up in its week.','The selected date sits among its six neighbors. More useful for alarms set several days ahead; costs one extra row.'],rail:['Enter a duration without leaving the queue.','Recommended. Tap a unit and type. New runs collect below the editor; one tap starts a preset. The tradeoff is more scrolling with several runs.'],library:['Pick a familiar timer. Type the unusual one.','Quick start leads. Custom accepts “1h 4m 30s” or “1:04:30”. Active runs get a separate workspace. Better for saved routines; switching workspaces costs a tap.']};
let libraryTab='Presets',direction='type',state='scheduled',dark=false,alarms=[],blocked=false,seq=20,entry,pins,recent,runs,focusId,workspace,meta,editingAlarm=null,error='',openMeta=false;
const isAlarm=()=>['type','week'].includes(direction),rail=()=>direction==='rail';
const mono=()=>performance.now()/1000;
function applyTheme(){document.documentElement.classList.toggle('dark',dark);phone.style.colorScheme=dlg.style.colorScheme=dark?'dark':'light';$('#mode').textContent=dark?'Light preview':'Dark preview'}
function reset(sample){
 state=sample;libraryTab='Presets';error='';openMeta=false;meta='';workspace='new';entry={h:'',m:'',s:'',expr:''};runs=[];focusId=null;
 pins=[{s:180,name:'Tea'}];recent=[{s:1200,name:'Focus'}];alarms=sample==='empty'?[]:sampleAlarm();blocked=sample==='blocked';
 if(sample==='editing'){entry={h:'1',m:'04',s:'30',expr:'1h 4m 30s'};meta='Bread';openMeta=true}
 if(sample==='invalid'){entry.m='75';entry.expr='1:75';error=rail()?'Minutes must be 0–59.':'Seconds must be 0–59 after a colon.'}
 if(sample==='widget'){entry.m='5';entry.expr='5m'}
 if(['running','concurrent'].includes(sample)){runs=[makeRun({s:300,name:'Tea'},'Running',184)];if(sample==='concurrent')runs.push(makeRun({s:1200,name:'Focus'},'Paused',719),makeRun({s:60,name:'Rest'},'Overtime',14));focusId=runs[0].id;workspace='active'}
 $('#state').value=sample;draw(true)
}
function makeRun(p,phase='Running',left=p.s){return {p,id:++seq,phase,total:p.s,left,due:mono()+(phase==='Overtime'?-left:left)}}
function changeOption(v,sample){direction=v;$('#option').value=v;$('#pitch').textContent=descriptions[v][0];$('#note').textContent=descriptions[v][1];$('#mobileNote').textContent=descriptions[v][1];const list=isAlarm()?alarmStates:timerStates;$('#state').innerHTML=list.map(([v,t])=>'<option value="'+v+'">'+t+'</option>').join('');reset(list.some(x=>x[0]===sample)?sample:list[0][0])}
function dock(){const current=isAlarm()?'alarm':'timer';return '<div class="dockrow" aria-label="Design study destinations">'+['clock','alarm','timer','stopwatch'].map(k=>k===current?'<span aria-label="'+k+' selected">'+svg(k)+'</span>':['alarm','timer'].includes(k)?button(svg(k),'switch',[k==='alarm'?'type':'rail'],'dockbtn','aria-label="Open '+k+' options"'):'<i aria-hidden="true">'+svg(k)+'</i>').join('')+'</div>'}
function bigTime(a){const [t,p]=at(a).split(' ');return '<div class="nowtime">'+t+'<em>'+p+'</em></div>'}
function week(a){
 const selected=dt(a),start=new Date(selected);start.setUTCDate(start.getUTCDate()-(start.getUTCDay()+6)%7);
 return '<div class="weekline" aria-label="Week of the selected alarm">'+Array.from({length:7},(_,i)=>{const d=new Date(start);d.setUTCDate(d.getUTCDate()+i);return '<span class="'+(d.valueOf()===selected.valueOf()?'chosen':'')+'">'+fmt(d,{weekday:'short'})+'<b>'+d.getUTCDate()+'</b></span>'}).join('')+'</div>'
}
function alarm(){
 const next=alarms.filter(a=>a.on).sort((a,b)=>dt(a)-dt(b))[0];
 const label='<div class="siglabel">'+svg('bell')+(blocked&&next?'Not scheduled':next?'Next alarm':'Alarm schedule')+'</div>';
 const content=label+(next?bigTime(next)+'<div class="day">'+day(next)+'</div>':'<div class="empty">'+(alarms.length?'No upcoming alarm':'No alarms')+'</div>');
 const hero=direction==='type'?'<div class="typehero">'+content+'</div>':'<div class="weekhero"><div class="weekhead">'+content+'</div>'+(next?week(next):'')+'</div>';
 return '<h2>Alarm</h2>'+hero+button('Add alarm','alarmEdit',[null],'primary full alarm-add')+(blocked?'<div class="notice">'+row('<strong>Exact alarms blocked</strong><span class="sub">On-time delivery is unavailable.</span>',button('Fix','fix',[],'plain'))+'</div>':'')+(alarms.length?'<div class="savelist"><h3>Saved alarms</h3>'+alarms.map(a=>row(button('<b class="digits">'+at(a)+'</b><span class="sub">'+day(a)+'</span>','alarmEdit',[a.id],'plain'),button(a.on?'On':'Off','alarmToggle',[a.id],'smallbtn switch '+(a.on?'':'off'),'role="switch" aria-checked="'+a.on+'" aria-label="Alarm '+at(a)+'"'))).join('')+'</div>':'')
}
function parseExpression(raw){
 const text=raw.trim().toLowerCase();if(!text)return {error:'Enter a duration.'};let s=0;
 if(/^\d+$/.test(text))s=Number(text)*60;
 else if(/^\d{1,3}:\d{1,2}(:\d{1,2})?$/.test(text)){const v=text.split(':').map(Number);if(v.at(-1)>59)return {error:'Seconds must be 0–59 after a colon.'};if(v.length===3&&v[1]>59)return {error:'Minutes must be 0–59 after hours.'};s=v.reduce((n,k)=>60*n+k,0)}
 else{const pieces=[...text.matchAll(/(\d+)\s*([hms])/g)];if(!pieces.length||pieces.map(x=>x[0]).join('').replaceAll(' ','')!==text.replaceAll(' ','')||new Set(pieces.map(x=>x[2])).size!==pieces.length)return {error:'Use 5m, 1m 30s, or 1:30.'};s=pieces.reduce((n,x)=>n+Number(x[1])*({h:3600,m:60,s:1})[x[2]],0)}
 return s<=0?{error:'Enter more than zero.'}:s>359999?{error:'Maximum duration is 99:59:59.'}:{s}
}
function parseEntry(){if(!rail())return parseExpression(entry.expr);
 for(const [k,l,max] of [['h','Hours',99],['m','Minutes',59],['s','Seconds',59]])if(!/^\d*$/.test(entry[k])||Number(entry[k])>max)return {error:l+' must be 0–'+max+'.'};
 const s=Number(entry.h)*3600+Number(entry.m)*60+Number(entry.s);return s?{s}:{error:'Enter a duration above zero.'}
}
const key=p=>p.s+'|'+p.name;
const pinned=p=>pins.some(x=>key(x)===key(p));
function presetFromForm(){const p=parseEntry();return p.error?p:{s:p.s,name:meta.trim()}}
function controls(){return '<div class="editbar">'+button(openMeta?'Hide details':meta?esc(meta):'Name / pin','details',[],'secondary','aria-expanded="'+openMeta+'"')+button('Start','startEntry',[],'primary')+'</div><div id="err" class="err" role="alert">'+esc(error)+'</div>'+(openMeta?'<div class="meta"><label class="sub" for="timerName">Name (optional)</label><input class="input" id="timerName" maxlength="60" value="'+esc(meta)+'">'+button(pinned(presetFromForm())?'Unpin duration':'Pin duration','pinEntry',[],'plain','id="pinEntry"')+'</div>':'')}
function railEntry(){return '<div class="railform"><div class="unitline">'+[['h','Hours'],['m','Minutes'],['s','Seconds']].map(([k,l],i)=>(i?'<i aria-hidden="true">:</i>':'')+'<label class="unitbox"><input autocomplete="off" inputmode="numeric" type="text" maxlength="3" data-unit="'+k+'" placeholder="00" value="'+esc(entry[k])+'" aria-label="'+l+'">'+l+'</label>').join('')+'</div>'+controls()+'</div>'}
function exprEntry(){return '<h3>Custom duration</h3><div class="libraryTop"><label class="caption" for="expr">Duration</label><input id="expr" enterkeyhint="go" type="text" autocomplete="off" spellcheck="false" maxlength="48" placeholder="e.g. 5m 30s" value="'+esc(entry.expr)+'"><div class="syntax">Minutes by default · or h:mm:ss</div></div>'+controls()}
const quick=[1,5,10,30];
function quickStart(){return '<h3>Quick start</h3><div class="'+(rail()?'quickrail':'minuteMenu')+'">'+quick.map(m=>button(rail()?m+'<small>m</small>':m+' min'+svg('next'),'quick',[m],'','aria-label="Start '+m+' minute timer"')).join('')+'</div>'}
function saved(title,arr){return arr.length?(title?'<h3>'+title+'</h3>':'')+arr.map(p=>'<div class="durationrow">'+button('<b>'+esc(p.name||'Timer')+'</b><span class="sub">'+display(p.s)+'</span>','start',[p],'tap','aria-label="Start '+esc(p.name||'timer')+', '+display(p.s)+'"')+button('Start','start',[p],'smallbtn')+button(pinned(p)?'Unpin':'Pin','pin',[p],'plain')+'</div>').join(''):''}
const remaining=r=>r.phase==='Running'?Math.max(0,r.due-mono()):r.phase==='Overtime'?Math.max(0,mono()-r.due):r.left;
const readout=r=>(r.phase==='Overtime'?'+':'')+display(r.phase==='Overtime'?Math.floor(remaining(r)):remaining(r));
function actionShelf(r){const primary={Running:'Pause',Paused:'Resume',Overtime:'Repeat',Ready:'Start'}[r.phase];return '<div class="shelf">'+button(primary,'run',[r.id,primary],'primary')+(r.phase!=='Ready'?button('+1 min','run',[r.id,'extend']):'')+button(r.phase==='Ready'?'Remove':'Reset','run',[r.id,r.phase==='Ready'?'Remove':'Reset'])+'</div>'}
function runCard(r,large=false){return '<div class="'+(large?'runFocus':'run')+'"><div class="bar"><strong>'+esc(r.p.name||'Timer')+'</strong><span class="badge">'+r.phase+'</span></div><div class="'+(large?'nowtime':'digits')+'" data-live="'+r.id+'">'+readout(r)+'</div><span class="sub">'+display(r.total)+' total</span>'+actionShelf(r)+'</div>'}
function libraryRuns(){const f=runs.find(r=>r.id===focusId)||runs[0];return f?runCard(f,true)+runs.filter(r=>r!==f).map(r=>row(button('<b>'+esc(r.p.name||'Timer')+'</b><span class="sub">'+r.phase+'</span>','focus',[r.id],'ticketbtn'),button('<b data-live="'+r.id+'">'+readout(r)+'</b>'+svg('next'),'focus',[r.id],'smallbtn flex','aria-label="Open '+esc(r.p.name||'timer')+'"'))).join(''):'<p class="empty">No timers running</p>'}
function libraryStarts(){const tabs='<label class="sr" for="libraryTab">Quick start group</label><select class="groupSelect" id="libraryTab">'+['Presets','Pinned','Recent'].map(t=>'<option '+(t===libraryTab?'selected':'')+'>'+t+'</option>').join('')+'</select>';
 const entries=libraryTab==='Presets'?quickStart().replace('<h3>Quick start</h3>',''):saved('',libraryTab==='Pinned'?pins:recent)||'<p class="sub">No saved timers</p>';
 return '<div class="bar quickhead"><h3>Quick start</h3>'+tabs+'</div>'+entries}
function timer(){const list=saved('Pinned',pins)+saved('Recent',recent);
 if(rail())return '<h2>Timer</h2>'+railEntry()+(runs.length?'<h3>Timers · '+runs.length+'</h3>'+runs.map(r=>runCard(r)).join(''):'')+quickStart()+list;
 const nav='<div class="workspace">'+['new','active'].map(w=>button(w==='new'?'New timer':'Timers · '+runs.length,'workspace',[w],'','aria-pressed="'+(workspace===w)+'"')).join('')+'</div>';
 return '<h2>Timer</h2>'+nav+(workspace==='active'?libraryRuns():libraryStarts()+exprEntry())
}
function draw(top=false){const y=top?0:screenBox.scrollTop;screenBox.innerHTML=isAlarm()?alarm():timer();screenBox.scrollTop=y;$('#dock').innerHTML=dock()}
function modal(title,html){$('#dialogbody').innerHTML='<h3>'+title+'</h3>'+html;dlg.showModal()}
function start(p){runs.unshift(makeRun(p));recent=[p,...recent.filter(r=>key(r)!==key(p))].slice(0,8);workspace='active';focusId=runs[0].id;error='';draw(true)}
function pin(p){pins=pinned(p)?pins.filter(x=>key(x)!==key(p)):[p,...pins];draw()}
function validForm(f){const p=presetFromForm();if(p.error){error=p.error;$('#err').textContent=error;return}f(p)}
function changeRun(id,a){
 const r=runs.find(x=>x.id===id);if(!r)return;
 if(a==='Remove')runs=runs.filter(x=>x!==r);
 else if(a==='Reset'){r.total=r.left=r.p.s;r.phase='Ready'}
 else if(a==='Pause'){r.left=remaining(r);r.phase=r.left?'Paused':'Overtime'}
 else if(a==='extend'){if(r.phase==='Overtime'){r.total=60;r.phase='Running';r.due=mono()+60}else{r.total+=60;if(r.phase==='Running')r.due+=60;else r.left+=60}}
 else{const resume=a==='Resume';if(!resume)r.total=r.p.s;r.due=mono()+(resume?r.left:r.p.s);r.phase='Running'}
 if(!runs.length)workspace='new';draw()
}
function editAlarm(id){editingAlarm=id;const a=alarms.find(x=>x.id===id)||{time:'07:00',date:'2026-12-08'};modal(id?'Edit alarm':'Add alarm','<label>Time<input class="input" id="at" type="time" value="'+a.time+'"></label><label>Date<input class="input" id="ad" type="date" min="2026-12-07" value="'+a.date+'"></label><p id="alarmerr" class="err" role="alert"></p>'+button('Save','alarmSave',[],'primary'))}
const actions={switch:v=>changeOption(v),alarmEdit:editAlarm,alarmToggle:id=>{const a=alarms.find(x=>x.id===id);a.on=!a.on;draw()},
 alarmSave:()=>{const date=$('#ad').value,time=$('#at').value;if(!date||!time||date+'T'+time<=nowDate){$('#alarmerr').textContent='Choose a future date and time.';return}const old=alarms.find(x=>x.id===editingAlarm);if(old){old.time=time;old.date=date}else alarms.push({id:++seq,time,date,on:true});dlg.close();draw()},
 fix:()=>modal('Exact alarm access','<p>Android settings preview</p>'+button('Simulate allow','allow',[],'primary')),allow:()=>{blocked=false;dlg.close();draw()},
 details:()=>{openMeta=!openMeta;draw();if(openMeta)$('#timerName').focus()},pinEntry:()=>validForm(pin),startEntry:()=>validForm(start),quick:m=>start({s:m*60,name:''}),start,pin,run:changeRun,focus:id=>{focusId=id;draw(true)},workspace:w=>{workspace=w;draw(true)}
};
document.addEventListener('click',e=>{const b=e.target.closest('[data-a]');if(b){const [a,...args]=JSON.parse(b.dataset.a);actions[a](...args)}});
screenBox.addEventListener('input',e=>{const t=e.target;if(t.dataset.unit)entry[t.dataset.unit]=t.value;else if(t.id==='expr')entry.expr=t.value;else if(t.id==='timerName')meta=t.value;else return;error='';$('#err').textContent='';const pinButton=$('#pinEntry');if(pinButton)pinButton.textContent=pinned(presetFromForm())?'Unpin duration':'Pin duration'});
screenBox.addEventListener('change',e=>{if(e.target.id==='libraryTab'){libraryTab=e.target.value;draw();$('#libraryTab').focus({preventScroll:true})}});
screenBox.addEventListener('paste',e=>{if(!e.target.dataset.unit)return;const text=e.clipboardData.getData('text').trim();if(!/^\d{1,2}:\d{1,2}(:\d{1,2})?$/.test(text))return;e.preventDefault();const parts=text.split(':');if(parts.length===2)parts.unshift('');[entry.h,entry.m,entry.s]=parts;error=parseEntry().error||'';draw();screenBox.querySelector('[data-unit=s]').focus()});
screenBox.addEventListener('focusin',e=>{if(e.target.dataset.unit)e.target.select()});
screenBox.addEventListener('keydown',e=>{const k=e.target.dataset.unit;if(k&&[':', 'ArrowDown','ArrowUp'].includes(e.key)){e.preventDefault();const keys=['h','m','s'],index=keys.indexOf(k)+(e.key==='ArrowUp'?-1:1);if(index>=0&&index<3)screenBox.querySelector('[data-unit="'+keys[index]+'"]').focus()}
 if(e.key==='Enter'&&(k||e.target.id==='expr'||e.target.id==='timerName')){e.preventDefault();actions.startEntry()}});
setInterval(()=>{if(isAlarm()||!runs.length)return;let changed=false;for(const r of runs){if(r.phase==='Running'&&r.due<=mono()){r.phase='Overtime';changed=true}const el=screenBox.querySelector('[data-live="'+r.id+'"]');if(el)el.textContent=readout(r)}
 if(changed){const active=document.activeElement;if(active?.tagName==='INPUT'&&screenBox.contains(active)){const marker=active.id?'#'+active.id:'[data-unit="'+active.dataset.unit+'"]',pos=[active.selectionStart,active.selectionEnd];draw();const next=$(marker);next?.focus({preventScroll:true});if(next&&pos[0]!==null)next.setSelectionRange(...pos)}else draw()}
},250);
$('#option').onchange=e=>changeOption(e.target.value,state);$('#state').onchange=e=>reset(e.target.value);$('#mode').onclick=()=>{dark=!dark;applyTheme()};$('#close').onclick=()=>dlg.close();
console.assert(parseExpression('1h 4m 30s').s===3870&&parseExpression('1:04:30').s===3870&&parseExpression('1:75').error&&parseExpression('100h').error&&parseExpression('90s').s===90);
applyTheme();changeOption('type');
