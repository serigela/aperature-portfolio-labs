import test from 'node:test';
import assert from 'node:assert/strict';
import {createSessionClient} from '../src/main/resources/static/session-client.js';
const owner={mode:'LOCAL_AUTH',role:'OWNER',username:'owner',canMutate:true,canInspectActuator:true,csrfHeader:'X-CSRF-TOKEN',csrfToken:'maskedToken_123'};
const observer={...owner,role:'OBSERVER',username:'observer',canMutate:false,canInspectActuator:false};
const demo={mode:'DEMO',role:'DEMO',canMutate:true,canInspectActuator:true,csrfHeader:null,csrfToken:null};
test('obtains a fresh token once and never exposes it in capability callbacks',async()=>{
 const calls=[],views=[];
 const client=createSessionClient({onSession:view=>views.push(view),request:async(path,options)=>{
  calls.push([path,options]);return path==='/session'?owner:{ok:true};
 }});
 await client.api('/reset',{method:'POST',headers:{'X-Confirm-Reset':'RESET-DEMO'}});
 assert.deepEqual(calls.map(c=>c[0]),['/session','/reset']);
 assert.equal(calls[1][1].headers.get('X-CSRF-TOKEN'),owner.csrfToken);
 assert.equal(calls[1][1].headers.get('X-Confirm-Reset'),'RESET-DEMO');
 assert.equal(views[0].csrfToken,undefined);
});
test('observer may preview but cannot send a mutation; GET does not request a token',async()=>{
 const calls=[];
 const client=createSessionClient({request:async(path)=>{calls.push(path);return path==='/session'?observer:{ok:true}}});
 await client.api('/portfolio');
 await assert.rejects(client.api('/orders',{method:'POST'}),/Read-only/);
 await client.api('/risk/stress',{method:'POST'});
 assert.deepEqual(calls,['/portfolio','/session','/session','/risk/stress']);
});
test('legacy demo mode preserves caller headers without inventing CSRF credentials',async()=>{
 const client=createSessionClient({request:async(path,options)=>{
  if(path==='/session')return demo;
  assert.equal(options.headers.get('X-CSRF-TOKEN'),null);
  return {ok:true};
 }});
 assert.equal((await client.refreshSession()).role,'DEMO');
 await client.api('/orders',{method:'POST'});
});
test('invalid session fails before dispatch and an ambiguous mutation response never retries',async()=>{
 let calls=0;
 const invalid=createSessionClient({request:async()=>{calls++;return {...owner,csrfHeader:'Authorization'}}});
 await assert.rejects(invalid.api('/orders',{method:'POST'}),/session verification token/);assert.equal(calls,1);
 const failed=createSessionClient({request:async(path)=>{calls++;if(path==='/session')return owner;throw Error('Request timed out')}});
 await assert.rejects(failed.api('/orders',{method:'POST'}),/timed out/);assert.equal(calls,3);
});

test('a 401 revokes capability state and a failed session read never sends a mutation',async()=>{
 let lost=0,calls=0;
 const client=createSessionClient({onAccessLost:()=>lost++,request:async(path)=>{
  calls++;if(path==='/session')throw Error('unavailable');
  throw Object.assign(Error('unauthorized'),{status:401});
 }});
 await assert.rejects(client.api('/portfolio'),/unauthorized/);
 await assert.rejects(client.api('/reset',{method:'POST'}),/unavailable/);
 assert.equal(lost,2);assert.equal(calls,2);
});
