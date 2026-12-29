// Auth is initialized only with the real Firebase WEB SDK configuration for this project.
const $ = id => document.getElementById(id);
const configUrl = 'firebase-js-config.json';
const VERSION = '13.5.1';
const EXPECTED_PROJECT = 'gen-lang-client-0732975117';
let mode = 'login', busy = false, auth, sdk, lastResend = 0;
let ready = false;
const gmail = value => typeof value === 'string' && /^[a-z0-9.+_-]{1,64}@gmail\.com$/i.test(value.trim());
const emailValue = () => $('email').value.trim().toLowerCase();
const panels = ['initial-state','auth-state','pending-state','verified-state'];
function view(id) { panels.forEach(name => $(name).hidden = name !== id); }
function message(text='', kind='') { const node=$('auth-message'); node.hidden=!text; node.className=`message${kind?' '+kind:''}`; node.textContent=text; }
function state() { document.querySelectorAll('#auth-form input,#auth-form button,#google,.form-tabs button,#consent input,#pending-state button,#verified-state button').forEach(item => item.disabled = busy || !ready); }
function setBusy(value) { busy=value; state(); $('submit').textContent=value?'يرجى الانتظار…':({login:'تسجيل الدخول',create:'إنشاء الحساب',reset:'إرسال رابط الاستعادة'})[mode]; }
function choose(next) { mode=next; $('form-title').textContent=({login:'تسجيل الدخول',create:'إنشاء حساب',reset:'استعادة كلمة المرور'})[mode]; $('form-help').textContent=mode==='reset'?'أدخل Gmail الذي سجلت به سابقا.':'اختر Google أو حساب Gmail وكلمة المرور.'; $('password-field').hidden=mode==='reset'; $('confirm-field').hidden=mode!=='create'; $('password').autocomplete=mode==='create'?'new-password':'current-password'; $('password').value=''; $('confirm').value=''; $('password').type='password'; $('show-password').setAttribute('aria-pressed','false'); $('show-password').textContent='إظهار كلمة المرور'; document.querySelectorAll('[data-mode]').forEach(b=>b.setAttribute('aria-pressed',String(b.dataset.mode===mode))); setBusy(false); message(); }
function requireConsent() { if (!$('adult').checked || !$('terms').checked) { message('أكد العمر واطلع على الشروط وسياسة الخصوصية أولا.','error'); return false; } return true; }
function errorText(error) { const code=error?.code; return ({'auth/unauthorized-domain':'نطاق الموقع غير مصرح له بالمصادقة. تواصل مع المطور.','auth/operation-not-allowed':'طريقة الدخول غير مفعلة في Firebase. تواصل مع المطور.','auth/invalid-credential':'تعذر الدخول. تحقق من بريد Gmail وكلمة المرور.','auth/wrong-password':'تعذر الدخول. تحقق من بيانات الدخول.','auth/user-not-found':'تعذر الدخول. تحقق من بيانات الدخول.','auth/email-already-in-use':'تعذر إنشاء الحساب. جرب الدخول أو استعادة كلمة المرور.','auth/weak-password':'كلمة المرور لا تحقق متطلبات الأمان.','auth/too-many-requests':'محاولات كثيرة. انتظر قليلا قبل إعادة المحاولة.','auth/network-request-failed':'تعذر الاتصال. تحقق من الإنترنت وحاول مجددا.','auth/popup-closed-by-user':'أغلقت نافذة Google قبل اكتمال الدخول.','auth/popup-blocked':'منع المتصفح نافذة الدخول. اسمح بفتح النافذة وحاول مجددا.','auth/invalid-email':'أدخل بريدا صالحا.'})[code]||'تعذر إكمال العملية. جرب مرة أخرى أو تواصل مع الدعم.'; }
async function operation(action) { if (!ready || busy) return; setBusy(true); message(); try { await action(); } catch(error) { message(errorText(error),'error'); } finally { setBusy(false); } }
async function showUser(user) {
  if(!user){view('auth-state');$('current-email').textContent='';$('pending-email').textContent='';return;}
  if(!gmail(user.email)){await sdk.signOut(auth);message('يدعم ترقب حسابات Gmail فقط.','error');return;}
  if(!user.emailVerified){$('pending-email').textContent=user.email;view('pending-state');return;}
  $('current-email').textContent=user.email;view('verified-state');
}
document.querySelectorAll('[data-mode]').forEach(button=>button.addEventListener('click',()=>choose(button.dataset.mode)));
$('show-password').addEventListener('click',()=>{const show=$('password').type==='password';$('password').type=show?'text':'password';$('show-password').setAttribute('aria-pressed',String(show));$('show-password').textContent=show?'إخفاء كلمة المرور':'إظهار كلمة المرور';});
$('google').addEventListener('click',()=>{if(!requireConsent())return; void operation(async()=>{const provider=new sdk.GoogleAuthProvider();provider.setCustomParameters({prompt:'select_account'});const result=await sdk.signInWithPopup(auth,provider);await showUser(result.user);});});
$('auth-form').addEventListener('submit',event=>{event.preventDefault();if(!ready||busy)return;const email=emailValue();if(!gmail(email)){message('استخدم حساب Gmail صالحا.','error');return;}if(mode!=='reset'&&!requireConsent())return;const pass=$('password').value;if(mode==='create'&&(pass.length<8||pass!==$('confirm').value)){message('اختر كلمة مرور من 8 أحرف على الأقل وأكدها بشكل مطابق.','error');return;}if(mode==='login'&&!pass){message('أدخل كلمة المرور.','error');return;}void operation(async()=>{try{if(mode==='reset'){try{await sdk.sendPasswordResetEmail(auth,email);}catch(e){if(e?.code!=='auth/user-not-found')throw e;}message('إذا كان الحساب موجودا ومؤهلا، ستصلك رسالة استعادة. تحقق من البريد غير المرغوب فيه.','success');return;}const result=mode==='create'?await sdk.createUserWithEmailAndPassword(auth,email,pass):await sdk.signInWithEmailAndPassword(auth,email,pass);await showUser(result.user);if(!result.user.emailVerified&&mode==='create'){await sdk.sendEmailVerification(result.user);lastResend=Date.now();message('أرسلت رسالة التأكيد.','success');}}finally{$('password').value='';$('confirm').value='';}});});
$('check-verified').addEventListener('click',()=>void operation(async()=>{const user=auth.currentUser;if(!user)return;await sdk.reload(user);if(user.emailVerified){await user.getIdToken(true);await showUser(user);message('تم تأكيد البريد.','success');}else{message('لم يتم تأكيد البريد بعد. افتح الرابط في الرسالة ثم عد للتحقق.');}}));
$('resend').addEventListener('click',()=>{if(Date.now()-lastResend<60000){message('انتظر دقيقة قبل إعادة الإرسال.');return;}void operation(async()=>{const user=auth.currentUser;if(!user||user.emailVerified)return;await sdk.sendEmailVerification(user);lastResend=Date.now();message('أرسلت رسالة التأكيد.','success');});});
for(const id of ['signout','pending-signout'])$(id).addEventListener('click',()=>void operation(async()=>{await sdk.signOut(auth);$('adult').checked=false;$('terms').checked=false;$('email').value='';choose('login');message('تم تسجيل الخروج.','success');}));
async function initialize(){
  try {
    const response=await fetch(configUrl,{cache:'no-cache'});
    if(!response.ok)throw Error('unconfigured');
    const config=await response.json();
    if(config.projectId!==EXPECTED_PROJECT||typeof config.apiKey!=='string'||config.apiKey.length<20||typeof config.appId!=='string'||!/^1:\d+:web:[a-z0-9]+$/i.test(config.appId)||config.authDomain!==`${EXPECTED_PROJECT}.firebaseapp.com`)throw Error('unconfigured');
    const origin=`https://www.gstatic.com/firebasejs/${VERSION}`;
    const app=await import(`${origin}/firebase-app.js`); sdk=await import(`${origin}/firebase-auth.js`);
    auth=sdk.getAuth(app.initializeApp(config)); await sdk.setPersistence(auth,sdk.browserSessionPersistence);
    ready=true;state();await showUser(auth.currentUser);sdk.onAuthStateChanged(auth,user=>{void showUser(user).catch(()=>message('تعذر تحديث جلسة الحساب.','error'));});
  } catch {view('initial-state');message('تسجيل الدخول غير متاح بعد. يمكنك تصفح الموقع دون حساب.','error');}
}
void initialize();
