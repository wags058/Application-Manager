const app = document.querySelector('#app');
const sync = document.querySelector('#sync');
const dataInput = document.querySelector('#data-file');
const message = document.querySelector('#sync-message');
const storageKey = 'applyctrl.v1';
const flagKey = 'application-manager.flags.v1';
let flags = new Set();
try {
  const saved = JSON.parse(localStorage.getItem(flagKey) || '[]');
  if (Array.isArray(saved)) flags = new Set(saved.filter(id => typeof id === 'string'));
} catch {}
let data;
const sections = {
  resumes: {title:'Resumes', icon:'▤', description:'Open your resume documents'},
  coverLetters: {title:'Cover Letters', icon:'✉', description:'Letters for different positions'},
  applied: {title:'Jobs Applied For', icon:'✓', description:'Submitted applications and status'},
  potential: {title:'Potential Jobs', icon:'⌕', description:'Saved roles and direct application links'}
};
function node(tag, className, value) {
  const element = document.createElement(tag);
  if (className) element.className = className;
  if (value !== undefined) element.textContent = value;
  return element;
}
function urlIsSafe(value) {
  if (typeof value !== 'string') return false;
  try { return new URL(value).protocol === 'https:'; } catch { return false; }
}
function link(label, url, className='') {
  if (!urlIsSafe(url)) return null;
  const a = node('a',className,label);
  a.href=url; a.target='_blank'; a.rel='noopener noreferrer'; return a;
}
function validate(value) {
  if (!value || value.schemaVersion!==1 || typeof value.updatedAt!=='string' || !Array.isArray(value.jobs) || !Array.isArray(value.documents)) throw new Error('This is not a valid Application Manager data file.');
  if (value.jobs.length>2000 || value.documents.length>500) throw new Error('The file is too large.');
  const ids = new Set();
  for (const item of [...value.jobs,...value.documents]) {
    if (!item || typeof item.id!=='string' || !item.id || ids.has(item.id) || typeof item.title!=='string' || !item.title.trim()) throw new Error('The file contains missing or duplicate record IDs.');
    ids.add(item.id);
    if (item.url && !urlIsSafe(item.url)) throw new Error('An invalid document or posting URL was found.');
  }
  for (const job of value.jobs) if (!['applied','potential'].includes(job.category) || typeof job.company!=='string' || typeof job.status!=='string') throw new Error('A job record is incomplete.');
  for (const doc of value.documents) if (!['resumes','coverLetters'].includes(doc.category) || !urlIsSafe(doc.url)) throw new Error('A document record is incomplete.');
  if (value.folders && ['resumes','coverLetters'].some(key=>value.folders[key]&&!urlIsSafe(value.folders[key]))) throw new Error('Invalid document folder link.');
  return value;
}
function route(section) { location.hash = section==='home' ? '' : section; }
function button(label, callback, className='secondary') {
  const b=node('button',className,label); b.type='button'; b.addEventListener('click',callback); return b;
}
function currentSection() { const hash=location.hash.slice(1);return Object.hasOwn(sections,hash)?hash:'home'; }
function render() {
  if (!data) return;
  const section=currentSection();
  app.replaceChildren();
  if (section==='home') {
    const hero=node('div','hero');
    hero.append(node('h1','','Your job search'),node('p','','Access your documents and keep track of opportunities.'));
    const grid=node('div','section-grid');
    for (const [key,item] of Object.entries(sections)) {
      const tile=button('',()=>route(key),'tile');
      const icon=node('span','icon',item.icon);icon.setAttribute('aria-hidden','true');
      const label=node('span');label.append(node('strong','',item.title),node('span','desc',item.description));
      const count=['applied','potential'].includes(key)?data.jobs.filter(j=>j.category===key).length:data.documents.filter(d=>d.category===key).length;
      tile.append(icon,label,node('span','count',String(count)));grid.append(tile);
    }
    app.append(hero,grid,node('p','small-status',data.updatedAt?'Job data updated '+data.updatedAt:'No data imported yet')); return;
  }
  const bar=node('div','bar');bar.append(button('‹ Home',()=>route('home'),'back')); app.append(bar);
  const heading=node('div','heading');heading.append(node('h1','',sections[section].title));app.append(heading);
  if (section==='resumes'||section==='coverLetters') { renderDocuments(section);return; }
  const jobs=data.jobs.filter(j=>j.category===section);
  const search=node('input','search'); search.type='search'; search.placeholder='Search company or position';search.setAttribute('aria-label','Search jobs');
  const list=node('div');app.append(search,list);
  function draw() {
    const query=search.value.toLocaleLowerCase().trim();
    const filtered=jobs.filter(j=>[j.company,j.title,j.status,j.location,j.summary].join(' ').toLocaleLowerCase().includes(query));
    if (section === 'potential') filtered.sort((a,b)=>Number(flags.has(b.id))-Number(flags.has(a.id)));
    list.replaceChildren();
    if (!filtered.length) list.append(node('p','empty',jobs.length?'No matches.':'No jobs in this section.'));
    for(const job of filtered) list.append(jobCard(job, draw));
  }
  search.addEventListener('input',draw);draw();
}
function field(parent,label,value) {
  if (typeof value!=='string'||!value.trim())return;
  const row=node('div','detail-field');row.append(node('strong','',label),node('p','',value));parent.append(row);
}
function jobCard(job, redraw) {
  const flagged = job.category === 'potential' && flags.has(job.id);
  const card=node('article','job' + (flagged ? ' flagged' : ''));
  const heading=node('div','job-heading');
  heading.append(node('div','company',job.company));
  if (job.category === 'potential') {
    const label = node('label','flag-label');
    const checkbox = node('input');
    checkbox.type = 'checkbox';
    checkbox.checked = flagged;
    checkbox.setAttribute('aria-label', 'Flag ' + job.title);
    checkbox.addEventListener('change', () => {
      if (checkbox.checked) flags.add(job.id); else flags.delete(job.id);
      localStorage.setItem(flagKey, JSON.stringify([...flags]));
      redraw();
    });
    label.append(checkbox, node('span','',flagged ? 'Flagged' : 'Flag'));
    heading.append(label);
  }
  card.append(heading,node('h2','',job.title));
  const meta=node('div','job-meta');
  for(const value of [job.location,job.pay,job.appliedDate?'Applied '+job.appliedDate:null].filter(Boolean))meta.append(node('span','',value));
  if(meta.childElementCount)card.append(meta);
  const badge=node('span','status '+(job.category==='potential'?'potential':'')+(job.status.toLowerCase().includes('urgent')?' urgent':''),job.status);card.append(badge);
  const details=node('details');details.append(node('summary','','Position summary'));
  field(details,'Overview / fit',job.summary);field(details,'Responsibilities',job.responsibilities);field(details,'Requirements',job.requirements);
  field(details,'Schedule',job.hours);field(details,'Compensation',job.pay);field(details,'Deadline / timing',job.timing);field(details,'Priority',job.priority);field(details,'Referral',job.referral);field(details,'Notes',job.notes);field(details,'Listing verification',job.verification);
  if (urlIsSafe(job.url)) {
    const urlField = node('div','detail-field posting-url');
    urlField.append(node('strong','','Job posting URL'),node('p','',job.url));
    details.append(urlField);
  }
  const source=link('Reference listing',job.source);if(source&&job.source!==job.url)details.append(source);
  card.append(details);
  const posting=link(job.linkLabel||'Open job posting',job.url,'primary');card.append(posting||node('span','missing','Direct posting link unavailable'));return card;
}
function renderDocuments(section) {
  const docs=data.documents.filter(d=>d.category===section);
  const folder=link('Browse '+(section==='resumes'?'resumes':'cover letters'),data.folders?.[section],'secondary folder-link');if(folder)app.append(folder);
  if(!docs.length)app.append(node('p','empty','No documents listed yet.'));
  for(const doc of docs) {
    const card=node('article','document');
    card.append(node('div','company',doc.format||'Document'),node('h2','',doc.title));
    if(doc.notes)card.append(node('p','muted',doc.notes));
    card.append(link(doc.format?.includes('editable')?'Open / edit document':'Open document',doc.url,'primary'));app.append(card);
  }
}
function setMessage(value,error=false){message.textContent=value;message.classList.toggle('error',error);}
document.querySelector('#update').addEventListener('click',()=>{setMessage('Current data: '+(data?.updatedAt||'Unavailable'));sync.showModal()});
dataInput.addEventListener('change',async()=>{
  const file=dataInput.files?.[0];if(!file)return;
  try { if(file.size>5*1024*1024)throw new Error('The file exceeds 5 MB.');const next=validate(JSON.parse(await file.text()));localStorage.setItem(storageKey,JSON.stringify(next));data=next;render();setMessage('Updated successfully: '+data.updatedAt); }
  catch(error){setMessage(error.message+' Your previous data is unchanged.',true);}
  finally{dataInput.value='';}
});
document.querySelector('#export').addEventListener('click',()=>{
  if(!data)return;const blob=new Blob([JSON.stringify(data,null,2)],{type:'application/json'});const url=URL.createObjectURL(blob);const a=document.createElement('a');a.href=url;a.download='job-search-data.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);
});
let installEvent;
const installButton=document.querySelector('#install');
installButton.hidden=false;
window.addEventListener('beforeinstallprompt',e=>{e.preventDefault();installEvent=e;});
installButton.addEventListener('click',async()=>{if(installEvent){await installEvent.prompt();installEvent=null;}else document.querySelector('#install-help').showModal();});
window.addEventListener('appinstalled',()=>{installButton.hidden=true;});
if(matchMedia('(display-mode: standalone)').matches||navigator.standalone)installButton.hidden=true;
window.addEventListener('hashchange',()=>{render();window.scrollTo(0,0);});
async function start(){
  try{const saved=localStorage.getItem(storageKey);if(saved)data=validate(JSON.parse(saved));}catch{}
  if(!data){try{const reply=await fetch('./job-search-data.json');if(!reply.ok)throw new Error('Could not load data');data=validate(await reply.json());}catch{app.replaceChildren(node('p','empty','Could not load the job data. Use Import data to select a JSON file.'));return;}}
  render();
}
start();
if('serviceWorker' in navigator)navigator.serviceWorker.register('./sw.js').catch(()=>{});
