const {test}=require("node:test");
const assert=require("node:assert/strict");
const {supportReport}=require("./support-policy");
test("a support report accepts user-entered text but discards unsolicited metadata",()=>{
  const result=supportReport({category:"FIREBASE",message:"  Answer save fails  ",version:"1.0",apiKey:"secret",uid:"forged",logs:["private"]});
  assert.deepEqual(result,{category:"FIREBASE",message:"Answer save fails",version:"1.0"});
});
test("reports enforce length, categories, safe version and control-character constraints",()=>{
  const base={category:"DISPLAY",message:"Display did not start",version:"1.0"};
  assert.equal(supportReport({...base,category:"ARBITRARY"}),null);
  assert.equal(supportReport({...base,message:"x".repeat(2001)}),null);
  assert.equal(supportReport({...base,message:"too short"}),null);
  assert.equal(supportReport({...base,version:"<script>"}),null);
  assert.equal(supportReport({...base,message:"Report with \u0000 control"}),null);
  assert.ok(supportReport({...base,message:"A report with\nnew line"}));
});
