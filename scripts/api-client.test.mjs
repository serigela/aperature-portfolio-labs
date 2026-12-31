import test from 'node:test';
import assert from 'node:assert/strict';
import {requestJson} from '../src/main/resources/static/api-client.js';
const id='e9fc3dd3-ab48-4631-b4a5-0c0029dfa00a';
test('sends unchanged request body and caller headers exactly once',async()=>{
 let calls=0;
 const body=JSON.stringify({id:'order-unique',qty:2});
 const result=await requestJson('/orders',{method:'POST',body,headers:{'X-Confirm-Reset':'custom'}},{fetchImpl:async(url,options)=>{
  calls++;
  assert.equal(url,'/api/orders');assert.equal(options.body,body);
  assert.equal(options.headers.get('X-Confirm-Reset'),'custom');
  assert.equal(options.headers.get('Content-Type'),'application/json');
  assert.equal(options.cache,'no-store');
  return new Response('{"status":"FILLED"}');
 }});
 assert.equal(calls,1);assert.deepEqual(result,{status:'FILLED'});
});
test('includes server correlation ID without reflecting malformed response identifiers',async()=>{
 await assert.rejects(requestJson('/orders',{}, {fetchImpl:async()=>new Response('{"error":"Quote changed"}',{status:409,headers:{'X-Request-Id':id}})}),
  error=>error.message==='Quote changed · Request '+id);
 await assert.rejects(requestJson('/orders',{}, {fetchImpl:async()=>new Response('not JSON',{status:502,headers:{'X-Request-Id':'<script>'}})}),
  /Server request failed \(502\)$/);
});
test('bounds hung requests without retrying or asserting execution failure',async()=>{
 let calls=0;
 await assert.rejects(requestJson('/orders',{method:'POST'},{timeoutMs:10,fetchImpl:(_url,{signal})=>{
  calls++;
  return new Promise((_,reject)=>signal.addEventListener('abort',()=>reject(Error('aborted')),{once:true}));
 }}),/outcome may be unknown/);
 assert.equal(calls,1);
});
test('rejects non-JSON success with correlation ID',async()=>{
 await assert.rejects(requestJson('/portfolio',{}, {fetchImpl:async()=>new Response('bad',{headers:{'X-Request-Id':id}})}),/Invalid server response · Request/);
});

test('rejects noncanonical 36-character correlation tokens',async()=>{
 for(const token of ['-'.repeat(36),'a'.repeat(36)]){
  await assert.rejects(requestJson('/orders',{}, {fetchImpl:async()=>new Response('{"error":"Rejected"}',{status:409,headers:{'X-Request-Id':token}})}),
   error=>error.message==='Rejected'&&error.requestId===null);
 }
});
