import {requestJson} from './api-client.js';
const safeMethods=new Set(['GET','HEAD','OPTIONS']);

function validatedView(raw){
 const demo=raw?.mode==='DEMO'&&raw.role==='DEMO'&&raw.canMutate===true&&raw.canInspectActuator===true;
 const owner=raw?.mode==='LOCAL_AUTH'&&raw.role==='OWNER'&&raw.canMutate===true&&raw.canInspectActuator===true;
 const observer=raw?.mode==='LOCAL_AUTH'&&raw.role==='OBSERVER'&&raw.canMutate===false&&raw.canInspectActuator===false;
 if(!demo&&!owner&&!observer)throw Error('Invalid local access state');
 if(!demo&&(typeof raw.username!=='string'||!/^[A-Za-z0-9_-]{1,40}$/.test(raw.username)||
    raw.csrfHeader!=='X-CSRF-TOKEN'||typeof raw.csrfToken!=='string'||!/^[A-Za-z0-9_=-]{1,256}$/.test(raw.csrfToken)))
  throw Error('Invalid local session verification token');
 if(demo&&(raw.csrfHeader!=null||raw.csrfToken!=null))throw Error('Unexpected demo session token');
 return {mode:raw.mode,role:raw.role,username:demo?null:raw.username,canMutate:raw.canMutate,canInspectActuator:raw.canInspectActuator};
}
const previewPaths=new Set(['/risk/stress','/rebalance/preview']);
export function createSessionClient({request=requestJson,onSession=()=>{}}={}){
 async function readSession(options={}){
  const raw=await request('/session',{signal:options.signal});
  const view=validatedView(raw);
  onSession(view); // The UI never receives the CSRF token or a password.
  return {view,raw};
 }
 async function refreshSession(){return (await readSession()).view}
 async function api(path,options={}){
  const method=(options.method??'GET').toUpperCase();
  if(safeMethods.has(method))return request(path,options);
  const {view,raw}=await readSession(options);
  const readOnlyPreview=method==='POST'&&previewPaths.has(path);
  if(!view.canMutate&&!readOnlyPreview)throw Error('Read-only observer access');
  const headers=new Headers(options.headers);
  if(view.mode==='LOCAL_AUTH')headers.set(raw.csrfHeader,raw.csrfToken);
  // Only a single attempt after session validation; never retry a mutation automatically.
  return request(path,{...options,headers});
 }
 return {api,refreshSession};
}
