const {test}=require('node:test');
const assert=require('node:assert/strict');
const crypto=require('node:crypto');
const fs=require('node:fs');
const vm=require('node:vm');

// Exercise the actual callable handlers offline, with an in-memory Admin SDK boundary.
// This intentionally does not stand in for Firebase emulator or provider integration tests.
function harness(initial={}, initialUsers={}) {
  const rows=new Map(Object.entries(initial)), users=new Map(Object.entries(initialUsers));
  const issued=[];
  class HttpsError extends Error { constructor(code,message){super(message);this.code=code;} }
  const snapshot=key=>({data:()=>rows.get(key)});
  const ref=key=>({key,get:async()=>snapshot(key),create:async value=>{if(rows.has(key)) throw Error('exists');rows.set(key,value);},set:async value=>rows.set(key,value),delete:async()=>rows.delete(key)});
  const db={collection:name=>({doc:id=>ref(`${name}/${id}`)}),runTransaction:async action=>action({
    get:async r=>snapshot(r.key), set:(r,v)=>rows.set(r.key,v),
    update:(r,v)=>rows.set(r.key,{...rows.get(r.key),...v}),delete:r=>rows.delete(r.key)
  })};
  const missing=()=>Object.assign(Error('not found'),{code:'auth/user-not-found'});
  const auth={getUserByEmail:async email=>{const u=[...users.values()].find(x=>x.email===email);if(!u)throw missing();return u;},
    getUser:async uid=>{if(!users.has(uid))throw missing();return users.get(uid);},
    createUser:async data=>{const u={uid:'new-user',...data};users.set(u.uid,u);return u;},
    updateUser:async(uid,data)=>{const u={...users.get(uid),...data};users.set(uid,u);return u;},
    createCustomToken:async uid=>{issued.push(uid);return `token:${uid}`;}};
  const exports={};
  const param=name=>({value:()=>name==='TARAQUB_OTP_KEY'?'test-secret':'test'});
  const mocks={
    'firebase-functions/v2/https':{onCall:(_,fn)=>fn,onRequest:(_,fn)=>fn,HttpsError},
    'firebase-functions/params':{defineSecret:param,defineString:param},
    'firebase-admin/app':{initializeApp:()=>{}},'firebase-admin/auth':{getAuth:()=>auth},
    'firebase-admin/firestore':{getFirestore:()=>db,Timestamp:{fromMillis:n=>({toMillis:()=>n}),now:()=>({toMillis:()=>Date.now()})}},
    'nodemailer':{},'node:crypto':crypto
  };
  vm.runInNewContext(fs.readFileSync(require.resolve('./index.js'),'utf8'),{exports,require:name=>mocks[name]??require(name),Buffer,console});
  return {api:exports,rows,users,issued};
}
const future=()=>({toMillis:()=>Date.now()+60_000});
const challenge='a'.repeat(48), code='123456', email='person@gmail.com';
const otp=()=>({email,digest:crypto.createHmac('sha256','test-secret').update(`${challenge}:${code}`).digest('hex'),attempts:0,expiresAt:future()});
const mailRequest={data:{challenge,code},rawRequest:{ip:'test'}};
test('OTP must not elevate an existing unverified credential',async()=>{
  const h=harness({[`gmail_challenges/${challenge}`]:otp()},{old:{uid:'old',email,emailVerified:false}});
  await assert.rejects(h.api.verifyGmailCode(mailRequest),e=>e.code==='failed-precondition');
  assert.equal(h.users.get('old').emailVerified,false);
  assert.equal(h.issued.length,0);
});
test('OTP permits a verified existing account and a new account',async()=>{
  const existing=harness({[`gmail_challenges/${challenge}`]:otp()},{old:{uid:'old',email,emailVerified:true}});
  assert.equal((await existing.api.verifyGmailCode(mailRequest)).token,'token:old');
  const fresh=harness({[`gmail_challenges/${challenge}`]:otp()});
  assert.equal((await fresh.api.verifyGmailCode(mailRequest)).token,'token:new-user');
  assert.equal(fresh.users.get('new-user').emailVerified,true);
});
const state='b'.repeat(48), verifier='c'.repeat(48), identity='d'.repeat(64), version='e'.repeat(48);
const login=()=>({uid:'owner',handle:'host',identity,linkVersion:version,authorizedAt:Math.floor(Date.now()/1000)-120,verifierHash:crypto.createHash('sha256').update(verifier).digest('hex'),expiresAt:future()});
const loginRequest={data:{state,verifier}};
const resultKey=`tiktok_login_results/${state}`, linkKey=`tiktok_identity_links/${identity}`, proofKey='broadcast_ownership/owner';
const linked=()=>({[resultKey]:login(),[linkKey]:{uid:'owner',linkVersion:version},[proofKey]:{uid:'owner',handle:'host',oauthIdentity:identity,expiresAt:future()}});
const owner={owner:{uid:'owner',email,emailVerified:true}};
test('pending TikTok login fails after unlink or binding version change',async()=>{
  for(const rows of [{[resultKey]:login()},{...linked(),[linkKey]:{uid:'owner',linkVersion:'f'.repeat(48)}}]){
    const h=harness(rows,owner);
    await assert.rejects(h.api.pollTikTokLogin(loginRequest),e=>e.code==='failed-precondition');
    assert.equal(h.issued.length,0);
  }
});
test('current TikTok link can sign in exactly once',async()=>{
  const h=harness(linked(),owner);
  assert.equal((await h.api.pollTikTokLogin(loginRequest)).token,'token:owner');
  assert.equal((await h.api.pollTikTokLogin(loginRequest)).pending,true);
  assert.equal(h.issued.length,1);
});
test('pending login rejects disabled accounts, stale proofs, and a different owner',async()=>{
  for(const [rows,accounts] of [
    [linked(),{owner:{...owner.owner,disabled:true}}],
    [linked(),{owner:{...owner.owner,tokensValidAfterTime:new Date(Date.now()-60_000).toUTCString()}}],
    [{...linked(),[proofKey]:{...linked()[proofKey],expiresAt:{toMillis:()=>0}}},owner],
    [{...linked(),[linkKey]:{uid:'other',linkVersion:version}},owner]
  ]){
    const h=harness(rows,accounts);
    await assert.rejects(h.api.pollTikTokLogin(loginRequest),e=>['failed-precondition','unauthenticated'].includes(e.code));
    assert.equal(h.issued.length,0);
  }
});
test('privileged proof requests reject revoked, disabled or changed accounts',async()=>{
  const now=Math.floor(Date.now()/1000);
  const req={auth:{uid:'owner',token:{email,email_verified:true,auth_time:now-120}},data:{handle:'host'}};
  for(const account of [
    {...owner.owner,disabled:true},
    {...owner.owner,tokensValidAfterTime:new Date((now-60)*1000).toUTCString()},
    {...owner.owner,email:'changed@gmail.com'},
    {...owner.owner,emailVerified:false}
  ]){
    const h=harness({}, {owner:account});
    await assert.rejects(h.api.beginBioProof(req),e=>e.code==='unauthenticated');
    assert.equal(h.rows.size,0);
  }
  const h=harness({},owner);
  const result=await h.api.beginBioProof(req);
  assert.match(result.code,/^TARAQUB-[a-f0-9]{20}$/);
  assert.equal(h.rows.get('bio_challenges/owner').handle,'host');
});
