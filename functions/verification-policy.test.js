const {test}=require("node:test");
const assert=require("node:assert/strict");
const {validTicket,provesBio,scopedEulerTicket}=require("./verification-policy");
const code="TARAQUB-0123456789abcdef0123";
const profile=(signature=code,uniqueId="host",cached=false)=>({status_code:0,data:{cached,profile:{uniqueId,signature}}});
test("fresh exact code belongs to requested profile",()=>{
  assert.equal(provesBio(profile("hello "+code),"host",code),true);
  assert.equal(provesBio(profile(code,"other"),"host",code),false);
  assert.equal(provesBio(profile(code,"host",true),"host",code),false);
  assert.equal(provesBio(profile(code+"X"),"host",code),false);
  assert.equal(provesBio(profile("x"+code),"host",code),false);
  assert.equal(provesBio({}, "host",code),false);
});
test("managed tickets require exact restricted creator and positive short TTL",()=>{
  const result={token:"x".repeat(40),config:{ttl:600,webSocketData:{allowedCreators:["host"],maxWebSockets:1}}};
  assert.equal(scopedEulerTicket(result,"host"),true);
  assert.equal(scopedEulerTicket(result,"other"),false);
  assert.equal(scopedEulerTicket({...result,config:{...result.config,ttl:0}},"host"),false);
  assert.equal(scopedEulerTicket({...result,config:{...result.config,ttl:601}},"host"),false);
  result.config.webSocketData.allowedCreators.push("other");
  assert.equal(scopedEulerTicket(result,"host"),false);
  assert.equal(validTicket(""),false);
  assert.equal(validTicket("x".repeat(8193)),false);
});
