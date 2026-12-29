// Pure support report validation. Never accepts arbitrary metadata or automatic diagnostics.
const categories=new Set(["LOGIN","FIREBASE","OWNERSHIP","CONNECTION","MATCHING","DISPLAY","PRIVACY","SECURITY","SUGGESTION","OTHER"]);
function supportReport(data) {
  const category=data?.category, message=data?.message, version=data?.version;
  if(!categories.has(category)||typeof message!=="string"||
     message.trim().length<10||message.length>2000||typeof version!=="string"||
     !/^[a-zA-Z0-9._+-]{1,40}$/.test(version)) return null;
  if(/[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/u.test(message)) return null;
  return {category,message:message.trim(),version};
}
module.exports={supportReport};
