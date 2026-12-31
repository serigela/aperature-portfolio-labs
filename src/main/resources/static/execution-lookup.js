export function executionLookupPath(requestId){
 if(typeof requestId!=='string'||!/^[A-Za-z0-9_-]{1,80}$/.test(requestId))throw Error('Invalid execution request ID');
 return '/orders/execution?'+new URLSearchParams({requestId}).toString();
}
export function verifiedExecution(fill,attempt){
 if(!fill||fill.status!=='FILLED'||fill.id!==attempt.id||fill.symbol!==attempt.symbol||
    fill.side!==attempt.side||fill.qty!==attempt.qty||!Number.isSafeInteger(fill.price)||fill.price<1||
    !Number.isSafeInteger(fill.seq)||fill.seq<1)
  throw Error('Execution response did not match the submitted ticket');
 return fill;
}
