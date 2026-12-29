const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret, defineString } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");
const crypto = require("node:crypto");
const nodemailer = require("nodemailer");
const {validTicket,provesBio,scopedEulerTicket}=require("./verification-policy");
initializeApp();
const database = defineString("TARAQUB_DATABASE_ID");
const smtpUrl = defineSecret("TARAQUB_SMTP_URL");
const otpKey = defineSecret("TARAQUB_OTP_KEY");
const mailFrom = defineString("TARAQUB_MAIL_FROM");
const tiktokKey = defineString("TARAQUB_TIKTOK_KEY");
const tiktokSecret = defineSecret("TARAQUB_TIKTOK_SECRET");
const callbackUrl = defineString("TARAQUB_TIKTOK_CALLBACK");
const eulerKey = defineSecret("TARAQUB_EULER_API_KEY");
const tikToolsKey = defineSecret("TARAQUB_TIKTOOLS_API_KEY");
const eulerAccount = defineString("TARAQUB_EULER_ACCOUNT_ID");
const options = { region: "us-central1", enforceAppCheck: true, maxInstances: 10, timeoutSeconds: 30 };
const db = () => getFirestore(database.value());
const hash = x => crypto.createHash("sha256").update(x).digest("hex");
const random = () => crypto.randomBytes(24).toString("hex");
const fail = (message="Verification failed") => new HttpsError("failed-precondition", message);
function gmail(raw) {
  const email = String(raw || "").trim().toLowerCase();
  if (!/^[a-z0-9.+_-]{1,64}@gmail\.com$/.test(email)) throw new HttpsError("invalid-argument", "Gmail required");
  const canonical = email.split("@")[0].split("+")[0].replace(/\./g,"");
  if (!canonical) throw new HttpsError("invalid-argument", "Gmail required");
  return {email, canonical};
}
function handle(raw) {
  const name = String(raw || "").trim().replace(/^@/, "").toLowerCase();
  if (!/^[a-z0-9._]{2,32}$/.test(name)) throw new HttpsError("invalid-argument", "Invalid handle");
  return name;
}
async function uid(req) {
  if (!req.auth) throw new HttpsError("unauthenticated", "Verified account required");
  const token=req.auth.token;
  const account=await currentAccount(req.auth.uid,token.auth_time);
  if (token.taraqub_tiktok === true && /^tt_[a-f0-9]{64}$/.test(req.auth.uid)) {
    if(account.customClaims?.taraqub_tiktok!==true) throw new HttpsError("unauthenticated","Verified account required");
    return req.auth.uid;
  }
  if (token.email_verified !== true || !account.emailVerified ||
      gmail(token.email).email!==gmail(account.email).email) throw new HttpsError("unauthenticated", "Verified account required");
  return req.auth.uid;
}
// Callable ID-token verification alone does not enforce a later server-side account
// disablement or refresh-token revocation. Check the authoritative account before privileged work.
async function currentAccount(owner,authTime) {
  let account;
  try { account=await getAuth().getUser(owner); }
  catch(e) { if(e.code==="auth/user-not-found") throw new HttpsError("unauthenticated","Verified account required"); throw e; }
  const validAfter=account.tokensValidAfterTime ? Date.parse(account.tokensValidAfterTime)/1000 : 0;
  if(account.disabled||!Number.isFinite(authTime)||!Number.isFinite(validAfter)||authTime<validAfter||authTime>Date.now()/1000+60)
    throw new HttpsError("unauthenticated","Sign in again");
  return account;
}
function expiration(ms) { return Timestamp.fromMillis(Date.now()+ms); }
function alive(record) { return record && record.expiresAt?.toMillis() > Date.now(); }
async function rate(key, max, window) {
  const ref=db().collection("verification_rate").doc(hash(key));
  await db().runTransaction(async tx => {
    const row=(await tx.get(ref)).data();
    const count=alive(row)?row.count:0;
    if(count>=max) throw new HttpsError("resource-exhausted","Try again later");
    tx.set(ref,{count:count+1,expiresAt:alive(row)?row.expiresAt:expiration(window)});
  });
}
function digest(challenge, code) {
  return crypto.createHmac("sha256",otpKey.value()).update(challenge+":"+code).digest("hex");
}
exports.requestGmailCode=onCall({...options,secrets:[smtpUrl,otpKey]},async req=>{
  const {email,canonical}=gmail(req.data?.email);
  await rate("mail:"+canonical,3,15*60*1000);
  await rate("mail-ip:"+String(req.rawRequest.ip||"unknown"),15,15*60*1000);
  const challenge=random(), code=String(crypto.randomInt(0,1000000)).padStart(6,"0");
  const ref=db().collection("gmail_challenges").doc(challenge);
  await ref.create({email,digest:digest(challenge,code),attempts:0,expiresAt:expiration(10*60*1000)});
  try {
    await nodemailer.createTransport(smtpUrl.value()).sendMail({
      from:mailFrom.value(),to:email,subject:"رمز التحقق — ترقّب",
      text:"رمز تسجيل الدخول إلى ترقّب: "+code+"\nصالح لمدة عشر دقائق. لا تشاركه مع أحد."
    });
  } catch (_) { await ref.delete(); throw new HttpsError("unavailable","Email delivery unavailable"); }
  return {challenge};
});
exports.verifyGmailCode=onCall({...options,secrets:[otpKey]},async req=>{
  const challenge=String(req.data?.challenge||""), code=String(req.data?.code||"");
  if(!/^[a-f0-9]{48}$/.test(challenge)||!/^\d{6}$/.test(code)) throw fail();
  await rate("verify-ip:"+String(req.rawRequest.ip||"unknown"),40,15*60*1000);
  const ref=db().collection("gmail_challenges").doc(challenge);
  const email=await db().runTransaction(async tx=>{
    const row=(await tx.get(ref)).data();
    if(!alive(row)||row.attempts>=5) return null;
    const match=crypto.timingSafeEqual(Buffer.from(row.digest,"hex"),Buffer.from(digest(challenge,code),"hex"));
    if(!match){tx.update(ref,{attempts:row.attempts+1});return null;}
    tx.delete(ref);return row.email;
  });
  if(!email) throw fail();
  let user;
  try { user=await getAuth().getUserByEmail(email); }
  catch(e) {
    if(e.code!=="auth/user-not-found") throw e;
    try { user=await getAuth().createUser({email,emailVerified:true}); }
    catch(e2){if(e2.code!=="auth/email-already-exists") throw e2; user=await getAuth().getUserByEmail(email);}
  }
  if(user.disabled) throw fail();
  // Never silently verify an existing password account. Its original password or
  // linked credentials may have been established by someone other than the mailbox owner.
  if(!user.emailVerified) throw new HttpsError("failed-precondition","Existing Gmail account requires recovery",{reason:"UNVERIFIED_GMAIL_ACCOUNT"});
  return {token:await getAuth().createCustomToken(user.uid)};
});
async function bind(owner,name,method,{identity=null,bioChallenge=null,requireExistingIdentity=false}={}) {
  const ref=db().collection("broadcast_ownership").doc(owner);
  const claim=db().collection("broadcast_handle_claims").doc(name);
  return db().runTransaction(async tx=>{
    const existing=(await tx.get(ref)).data(), claimed=(await tx.get(claim)).data();
    const oldClaim=existing?.handle && existing.handle!==name
      ? db().collection("broadcast_handle_claims").doc(existing.handle):null;
    const old=oldClaim?(await tx.get(oldClaim)).data():null;
    const previousIdentity=existing?.oauthIdentity;
    const selectedIdentity=identity || (existing?.handle===name ? previousIdentity : null);
    const identityRef=selectedIdentity ? db().collection("tiktok_identity_links").doc(selectedIdentity):null;
    const linked=identityRef?(await tx.get(identityRef)).data():null;
    const oldIdentityRef=previousIdentity && previousIdentity!==selectedIdentity
      ? db().collection("tiktok_identity_links").doc(previousIdentity):null;
    const oldIdentity=oldIdentityRef?(await tx.get(oldIdentityRef)).data():null;
    const fresh=bioChallenge?(await tx.get(bioChallenge.ref)).data():null;
    if(bioChallenge&&(!alive(fresh)||fresh.code!==bioChallenge.code||fresh.handle!==name)) throw fail();
    if(alive(claimed)&&claimed.uid!==owner) throw fail("Handle already bound");
    if(linked&&linked.uid!==owner) throw fail("TikTok identity already linked");
    if(requireExistingIdentity && (linked?.uid!==owner || existing?.oauthIdentity!==identity))
      throw fail("TikTok account link changed");
    if(oldClaim&&old?.uid===owner) tx.delete(oldClaim);
    if(oldIdentityRef&&oldIdentity?.uid===owner) tx.delete(oldIdentityRef);
    const expiresAt=expiration(24*60*60*1000);
    tx.set(ref,{uid:owner,handle:name,method,expiresAt,...(selectedIdentity?{oauthIdentity:selectedIdentity}:{})});
    tx.set(claim,{uid:owner,expiresAt});
    // A new link gets a new generation. Refreshing the same active link preserves it.
    const linkVersion=identityRef ? (/^[a-f0-9]{48}$/.test(linked?.linkVersion||"") ? linked.linkVersion : random()) : null;
    if(identityRef) tx.set(identityRef,{uid:owner,linkVersion});
    if(bioChallenge) tx.delete(bioChallenge.ref);
    return linkVersion;
  });
}
function oauthUrl(state) {
  const url=new URL("https://www.tiktok.com/v2/auth/authorize/");
  url.search=new URLSearchParams({client_key:tiktokKey.value(),scope:"user.info.basic,user.info.profile",response_type:"code",redirect_uri:callbackUrl.value(),state}).toString();
  return url.toString();
}
exports.beginTikTokLogin=onCall(options,async req=>{
  await rate("tiktok-login-ip:"+String(req.rawRequest.ip||"unknown"),10,10*60*1000);
  const state=random(), verifier=random();
  await db().collection("tiktok_oauth_states").doc(state).create({kind:"login",verifierHash:hash(verifier),expiresAt:expiration(10*60*1000)});
  return {state,verifier,url:oauthUrl(state)};
});
exports.pollTikTokLogin=onCall(options,async req=>{
  const state=String(req.data?.state||""), verifier=String(req.data?.verifier||"");
  if(!/^[a-f0-9]{48}$/.test(state)||!/^[a-f0-9]{48}$/.test(verifier)) throw fail();
  const ref=db().collection("tiktok_login_results").doc(state);
  const record=await db().runTransaction(async tx=>{
    const row=(await tx.get(ref)).data();
    if(!row) return null;
    if(!alive(row)||row.verifierHash!==hash(verifier)) throw fail();
    if(!row.error){
      if(!/^[a-f0-9]{64}$/.test(row.identity||"")||!/^[a-f0-9]{48}$/.test(row.linkVersion||"")) throw fail();
      const link=(await tx.get(db().collection("tiktok_identity_links").doc(row.identity))).data();
      const proof=(await tx.get(db().collection("broadcast_ownership").doc(row.uid))).data();
      if(link?.uid!==row.uid||link.linkVersion!==row.linkVersion||!alive(proof)||
          proof.uid!==row.uid||proof.oauthIdentity!==row.identity||proof.handle!==row.handle) throw fail();
    }
    tx.delete(ref);return row;
  });
  if(!record) return {pending:true};
  if(record.error) throw fail("TikTok verification failed");
  // The OAuth result is short-lived but must also predate no account revocation.
  const account=await currentAccount(record.uid,record.authorizedAt);
  if(/^tt_[a-f0-9]{64}$/.test(record.uid)) {
    if(account.customClaims?.taraqub_tiktok!==true) throw fail();
  } else {
    if(!account.emailVerified) throw fail();
    gmail(account.email);
  }
  return {token:await getAuth().createCustomToken(record.uid),handle:record.handle};
});
exports.beginTikTokOAuth=onCall(options,async req=>{
  const owner=await uid(req), name=handle(req.data?.handle);
  await rate("oauth:"+owner,5,10*60*1000);
  const state=random();
  await db().collection("tiktok_oauth_states").doc(state).create({uid:owner,handle:name,authTime:req.auth.token.auth_time,expiresAt:expiration(10*60*1000)});
  return {url:oauthUrl(state)};
});
exports.tiktokCallback=onRequest({region:"us-central1",secrets:[tiktokSecret],maxInstances:10,timeoutSeconds:30},async(req,res)=>{
  let record, state;
  try {
    state=String(req.query.state||"");
    const code=String(req.query.code||"");
    if(!/^[a-f0-9]{48}$/.test(state)||code.length>2048) throw fail();
    const ref=db().collection("tiktok_oauth_states").doc(state);
    record=await db().runTransaction(async tx=>{
      const row=(await tx.get(ref)).data();
      if(!alive(row)) throw fail();
      tx.delete(ref);return row;
    });
    if(!code) throw fail("TikTok authorization was cancelled");
    const tokenResponse=await fetch("https://open.tiktokapis.com/v2/oauth/token/",{
      method:"POST",headers:{"Content-Type":"application/x-www-form-urlencoded"},
      body:new URLSearchParams({client_key:tiktokKey.value(),client_secret:tiktokSecret.value(),code,grant_type:"authorization_code",redirect_uri:callbackUrl.value()}),
      redirect:"error",signal:AbortSignal.timeout(10000)
    });
    const token=await tokenResponse.json();
    if(!tokenResponse.ok||!token.access_token) throw fail();
    const profileResponse=await fetch("https://open.tiktokapis.com/v2/user/info/?fields=open_id,username",{
      headers:{Authorization:"Bearer "+token.access_token},redirect:"error",signal:AbortSignal.timeout(10000)
    });
    const profile=await profileResponse.json();
    if(!profileResponse.ok||profile.error?.code!=="ok") throw fail();
    const name=handle(profile.data?.user?.username);
    const openId=profile.data?.user?.open_id;
    if(typeof openId!=="string"||openId.length<1||openId.length>256) throw fail();
    const identity=hash(openId);
    if(record.kind==="login") {
      // An officially linked TikTok identity signs in to the existing account,
      // not a duplicate account competing for ownership of the same handle.
      const identityLink=(await db().collection("tiktok_identity_links").doc(identity).get()).data();
      const owner=identityLink?.uid || "tt_"+identity;
      let user;
      try { user=await getAuth().getUser(owner); }
      catch(e) {
        if(e.code!=="auth/user-not-found" || identityLink) throw e;
        try {user=await getAuth().createUser({uid:owner,displayName:name});}
        catch(e2){if(e2.code!=="auth/uid-already-exists") throw e2;user=await getAuth().getUser(owner);}
      }
      if(user.disabled) throw fail();
      // Linked Gmail accounts must remain verified; custom TikTok-only accounts
      // receive the claim without overwriting other server-managed roles.
      if(!/^tt_[a-f0-9]{64}$/.test(owner)) {
        if(!user.emailVerified) throw fail();
        gmail(user.email);
      } else {
        if(user.displayName!==name) await getAuth().updateUser(owner,{displayName:name});
        await getAuth().setCustomUserClaims(owner,{...user.customClaims,taraqub_tiktok:true});
      }
      const linkVersion=await bind(owner,name,"oauth",{identity,requireExistingIdentity:!!identityLink});
      await db().collection("tiktok_login_results").doc(state).create({uid:owner,handle:name,identity,linkVersion,authorizedAt:Math.floor(Date.now()/1000),verifierHash:record.verifierHash,expiresAt:expiration(5*60*1000)});
    } else {
      if(name!==record.handle) throw fail();
      const account=await currentAccount(record.uid,record.authTime);
      if(/^tt_[a-f0-9]{64}$/.test(record.uid)) {
        if(account.customClaims?.taraqub_tiktok!==true) throw fail();
      } else {
        if(!account.emailVerified) throw fail();
        gmail(account.email);
      }
      await bind(record.uid,name,"oauth",{identity});
    }
    res.status(200).type("text/plain").send("تم إثبات الملكية. ارجع إلى تطبيق ترقّب واضغط التحقق والاتصال.");
  } catch (_) {
    if(record?.kind==="login" && state) await db().collection("tiktok_login_results").doc(state)
      .create({error:true,verifierHash:record.verifierHash,expiresAt:expiration(5*60*1000)}).catch(()=>{});
    res.status(400).type("text/plain").send("تعذّر إثبات الملكية. ارجع إلى التطبيق وأعد المحاولة.");}
});
exports.beginBioProof=onCall(options,async req=>{
  const owner=await uid(req),name=handle(req.data?.handle);
  await rate("bio:"+owner,5,10*60*1000);
  const code="TARAQUB-"+crypto.randomBytes(10).toString("hex");
  await db().collection("bio_challenges").doc(owner).set({handle:name,code,expiresAt:expiration(10*60*1000)});
  return {code};
});
exports.verifyBioProof=onCall({...options,secrets:[tikToolsKey]},async req=>{
  const owner=await uid(req),name=handle(req.data?.handle);
  await rate("bio-check:"+owner,10,10*60*1000);
  const ref=db().collection("bio_challenges").doc(owner);
  const record=(await ref.get()).data();
  if(!alive(record)||record.handle!==name) throw fail();
  // Tik.Tools documents uncached public profile lookup specifically for bio verification.
  const url=new URL("https://api.tik.tools/webcast/user_profile");
  url.searchParams.set("unique_id",name);
  url.searchParams.set("nocache","1");
  const result=await fetch(url,{headers:{"x-api-key":tikToolsKey.value()},redirect:"error",signal:AbortSignal.timeout(10000)});
  if(result.status===403) throw new HttpsError("failed-precondition","Profile lookup requires an authorized Pro-tier provider plan");
  if(!result.ok) throw new HttpsError("unavailable","Public profile service unavailable");
  const body=await result.json();
  if(!provesBio(body,name,record.code)) throw fail();
  // Consume the one-time challenge only when ownership is successfully committed.
  await bind(owner,name,"bio",{bioChallenge:{ref,code:record.code}});
  return {verified:true};
});

// Direct support inbox. App Check + verified account + server-side quota.
const {supportReport}=require("./support-policy");
exports.submitSupportReport=onCall(options,async req=>{
  const owner=await uid(req);
  const report=supportReport(req.data);
  if(!report) throw new HttpsError("invalid-argument","Invalid support report");
  await rate("support:"+owner,5,24*60*60*1000);
  const ref=db().collection("support_reports").doc(owner).collection("messages").doc();
  await ref.create({...report,createdAt:Timestamp.now()});
  return {reference:ref.id};
});

exports.deleteAccountProofs=onCall(options,async req=>{
  const owner=await uid(req);
  if(!Number.isFinite(req.auth.token.auth_time)||Date.now()/1000-req.auth.token.auth_time>300)
    throw new HttpsError("failed-precondition","Recent sign-in required");
  const ref=db().collection("broadcast_ownership").doc(owner);
  await db().runTransaction(async tx=>{
    const row=(await tx.get(ref)).data();
    const claim=row?.handle?db().collection("broadcast_handle_claims").doc(row.handle):null;
    const existing=claim?(await tx.get(claim)).data():null;
    const identity=row?.oauthIdentity?db().collection("tiktok_identity_links").doc(row.oauthIdentity):null;
    const linked=identity?(await tx.get(identity)).data():null;
    if(identity&&linked?.uid===owner) tx.delete(identity);
    if(claim&&existing?.uid===owner) tx.delete(claim);
    tx.delete(ref);
    tx.delete(db().collection("bio_challenges").doc(owner));
  });
  await db().recursiveDelete(db().collection("support_reports").doc(owner));
  return {deleted:true};
});

// Credentials remain in Secret Manager. Only short-lived creator-scoped tickets reach Android.
exports.getRelayTickets=onCall({...options,secrets:[eulerKey,tikToolsKey]},async req=>{
  const owner=await uid(req), name=handle(req.data?.handle);
  const proof=(await db().collection("broadcast_ownership").doc(owner).get()).data();
  if(!alive(proof)||proof.uid!==owner||proof.handle!==name) throw fail("Verify broadcast ownership first");
  await rate("relay-tickets:"+owner,20,5*60*1000);
  const call = async (url, body, headers={}) => {
    const res=await fetch(url,{method:"POST",headers:{"Content-Type":"application/json",...headers},
      body:JSON.stringify(body),redirect:"error",signal:AbortSignal.timeout(7000)});
    if(!res.ok) throw fail("Provider unavailable");
    return res.json();
  };
  const tikTools=async()=>{
    const url=new URL("https://api.tik.tools/authentication/jwt");
    const result=await call(url,{allowed_creators:[name],expire_after:600,max_websockets:1},{"x-api-key":tikToolsKey.value()});
    const token=result.data?.token;
    if(!validTicket(token)) throw fail();
    return {provider:"tiktools",token};
  };
  const euler=async()=>{
    const id=eulerAccount.value();
    if(!/^\d{1,20}$/.test(id)) throw fail();
    const result=await call("https://api.eulerstream.com/accounts/"+id+"/jwt/create",
      {metadata:{version:"v2",expireAfter:600},api:{},websockets:{allowedCreators:[name],maxWebSockets:1}},
      {"x-api-key":eulerKey.value()});
    const token=result.token;
    if(!scopedEulerTicket(result,name)) throw fail();
    return {provider:"euler",token};
  };
  const results=await Promise.allSettled([euler(),tikTools()]);
  const tickets=results.filter(r=>r.status==="fulfilled").map(r=>r.value);
  if(!tickets.length) throw new HttpsError("unavailable","No managed relay credentials available");
  return {tickets};
});
