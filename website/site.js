const faqSearch = document.querySelector('#faq-search');
const faqItems = [...document.querySelectorAll('#faq-list details')];
const count = document.querySelector('#faq-count');
const normalize = value => value.normalize('NFKC').replace(/[\u064B-\u065F\u0670]/g,'').replace(/[أإآ]/g,'ا').toLowerCase().trim();
faqSearch?.addEventListener('input', () => {
  const q = normalize(faqSearch.value);
  let shown = 0;
  for (const item of faqItems) { item.hidden = !normalize(item.textContent).includes(q); if (!item.hidden) shown++; }
  count.textContent = shown ? `${shown} من 10 أسئلة` : 'لا توجد نتائج. جرب كلمة أخرى.';
});

const reduce = matchMedia('(prefers-reduced-motion: reduce)');
const hero = document.querySelector('#hero');
const stage = document.querySelector('#demo-stage');
const steps = [...document.querySelectorAll('.story-step')];
const root = document.documentElement;
const clamp = value => Math.max(0, Math.min(1,value));
let scheduled = false;
function updateScroll() {
  scheduled = false;
  const scrollTop = window.scrollY;
  const pageHeight = root.scrollHeight - innerHeight;
  root.style.setProperty('--page-progress',pageHeight > 0 ? clamp(scrollTop / pageHeight).toFixed(4) : '0');
  if (hero) {
    const rect = hero.getBoundingClientRect();
    hero.style.setProperty('--hero-progress', reduce.matches ? '0' : clamp((scrollTop) / Math.max(rect.height,1)).toFixed(4));
  }
  if (stage && steps.length) {
    const guide = steps[0].parentElement.getBoundingClientRect();
    const anchor = innerHeight * (innerWidth <= 650 ? .76 : .54);
    let active = 0;
    for (let index = 1; index < steps.length; index++) {
      if(steps[index].getBoundingClientRect().top <= anchor) active = index;
    }
    if(stage.dataset.active !== String(active)) stage.dataset.active = String(active);
    stage.style.setProperty('--story-progress',clamp((anchor-guide.top)/Math.max(guide.height,1)).toFixed(4));
  }
}
function scheduleScroll(){ if(!scheduled){scheduled=true;requestAnimationFrame(updateScroll);} }
window.addEventListener('scroll',scheduleScroll,{passive:true});
window.addEventListener('resize',scheduleScroll,{passive:true});
reduce.addEventListener?.('change',scheduleScroll);
updateScroll();

document.querySelector('#replay')?.addEventListener('click', () => {
  if (!stage) return;
  stage.dataset.active='2';
  if (reduce.matches) return;
  stage.querySelectorAll('.score-list li').forEach((row,index)=>{
    row.getAnimations?.().forEach(a=>a.cancel());
    row.animate?.([{opacity:.45,transform:'translateX(18px)'},{opacity:1,transform:'none'}],{duration:500,delay:index*100,easing:'cubic-bezier(.16,1,.3,1)',fill:'both'});
  });
});
document.querySelector('#copy-package')?.addEventListener('click', async () => {
  const status = document.querySelector('#copy-status');
  try { await navigator.clipboard.writeText('com.aistudio.taraqqub.rkaqzv'); status.textContent = 'تم النسخ.'; }
  catch { status.textContent = 'انسخ المعرف من النص أعلاه.'; }
});
// Only approved real release URLs on the matching provider can replace the pending state.
const allowed = {github: new Set(['github.com']), uptodown:new Set(['uptodown.com','www.uptodown.com']), apkpure:new Set(['apkpure.com','www.apkpure.com'])};
function releaseUrl(store, value) {
  if (typeof value !== 'string' || !value) return null;
  try {
    const u = new URL(value);
    const domainOk = allowed[store]?.has(u.hostname) || (store === 'uptodown' && u.hostname.endsWith('.uptodown.com'));
    if (u.protocol !== 'https:' || u.username || u.password || u.port || !domainOk || u.pathname === '/') return null;
    if (store === 'github' && !/^\/[^/]+\/[^/]+\/releases(?:\/|$)/.test(u.pathname)) return null;
    return u.href;
  } catch { return null; }
}
try {
  const response = await fetch('releases.json',{cache:'no-cache'});
  if (response.ok) {
    const catalog = await response.json();
    let published = false;
    for (const row of document.querySelectorAll('[data-store]')) {
      const link = releaseUrl(row.dataset.store, catalog[row.dataset.store]);
      if (!link) continue;
      const a = document.createElement('a'); a.className = 'download-status published'; a.href = link; a.target = '_blank'; a.rel = 'noopener noreferrer'; a.textContent = 'فتح المصدر';
      row.querySelector('.download-status').replaceWith(a); published = true;
    }
    if(published) {
      document.querySelector('.release-note').textContent='Android · متاح من المصادر المعتمدة';
      document.querySelector('#download .section-intro').textContent='اختر المصدر الرسمي للتحميل.';
      document.querySelector('.hero-note').textContent='Android · النسخة متاحة للتحميل · 18+';
    }
  }
} catch { /* Remain in unpublished state. */ }
