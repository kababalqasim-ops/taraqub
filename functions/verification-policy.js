// Pure, fail-closed validation for provider responses. No network, credentials or user data.
function validTicket(token) {
  return typeof token === "string" && token.length >= 16 && token.length <= 8192;
}
function provesBio(body, handle, code) {
  const row=body?.data?.profile;
  return body?.status_code===0 && body?.data?.cached===false &&
    typeof row?.uniqueId==="string" && row.uniqueId.trim().replace(/^@/,"").toLowerCase()===handle &&
    typeof row.signature==="string" &&
    typeof code==="string" && /^TARAQUB-[a-f0-9]{20}$/.test(code) &&
    row.signature.split(/[^a-zA-Z0-9-]+/).includes(code);
}
function scopedEulerTicket(result, handle) {
  const config=result?.config, restriction=config?.webSocketData;
  return validTicket(result?.token) &&
    Array.isArray(restriction?.allowedCreators) && restriction.allowedCreators.length===1 &&
    restriction.allowedCreators[0]===handle && restriction.maxWebSockets===1 &&
    Number.isFinite(config?.ttl) && config.ttl>0 && config.ttl<=600;
}
module.exports={validTicket,provesBio,scopedEulerTicket};
