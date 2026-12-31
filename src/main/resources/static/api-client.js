export class ApiRequestError extends Error{
 constructor(message,status,requestId){
  super(message);this.name='ApiRequestError';this.status=status;this.requestId=requestId;
 }
}
// One bounded JSON request; never automatically retry a paper-trading mutation.
export async function requestJson(path,options={}, {fetchImpl=globalThis.fetch,timeoutMs=15000}={}){
 const controller=new AbortController();
 const {signal,...rest}=options;
 const relay=()=>controller.abort();
 if(signal?.aborted)relay();else signal?.addEventListener('abort',relay,{once:true});
 let timedOut=false,requestId=null;
 const timeout=setTimeout(()=>{timedOut=true;controller.abort()},timeoutMs);
 try{
  const headers=new Headers(rest.headers);
  if(!headers.has('Content-Type'))headers.set('Content-Type','application/json');
  const response=await fetchImpl('/api'+path,{...rest,headers,signal:controller.signal,cache:'no-store'});
  const candidate=response.headers.get('X-Request-Id');
  if(candidate&&/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(candidate))requestId=candidate;
  const suffix=()=>requestId?' · Request '+requestId:'';
  if(!response.ok){
   const data=await response.json().catch(()=>null);
   if(timedOut)throw Error('Request timed out'+suffix());
   const message=typeof data?.error==='string'&&data.error?data.error:'Server request failed ('+response.status+')';
   throw new ApiRequestError(message+suffix(),response.status,requestId);
  }
  try{return await response.json()}
  catch(error){if(controller.signal.aborted)throw error;throw Error('Invalid server response'+suffix())}
 }catch(error){
  if(timedOut)throw Error('Request timed out; outcome may be unknown'+(requestId?' · Request '+requestId:''));
  throw error;
 }finally{
  clearTimeout(timeout);signal?.removeEventListener('abort',relay);
 }
}
