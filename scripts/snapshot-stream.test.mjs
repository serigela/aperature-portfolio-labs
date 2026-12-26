import test from 'node:test';
import assert from 'node:assert/strict';
import {createSnapshotTransport} from '../src/main/resources/static/snapshot-stream.js';
class FakeSource{
 handlers={};closed=false;
 addEventListener(event,handler){this.handlers[event]=handler;}
 emit(event,data){this.handlers[event]?.({data});}
 close(){this.closed=true;}
}
const valid=JSON.stringify({tick:0,seq:1,cash:100,quotes:{},previous:{},positions:{},history:[],returns:[]});
test('stream freshness expires and errors restore fallback eligibility',()=>{
 let now=100,source=new FakeSource(),seen=[];
 const stream=createSnapshotTransport({onSnapshot:s=>seen.push(s),createSource:()=>source,clock:()=>now,staleMs:10});
 stream.start();assert.equal(stream.fresh(),false);
 source.emit('snapshot',valid);assert.equal(stream.fresh(),true);assert.equal(seen.length,1);
 now+=10;assert.equal(stream.fresh(),false);
 source.emit('snapshot',valid);assert.equal(stream.fresh(),true);
 source.emit('error');assert.equal(stream.fresh(),false);
 source.emit('snapshot','not json');assert.equal(stream.fresh(),false);
});
test('restart invalidates buffered old connection messages and unsupported clients fall back',()=>{
 const sources=[],seen=[];
 const stream=createSnapshotTransport({onSnapshot:s=>seen.push(s),createSource:()=>{const s=new FakeSource();sources.push(s);return s;}});
 stream.start();stream.start();assert.equal(sources[0].closed,true);
 sources[0].emit('snapshot',valid);assert.equal(seen.length,0);
 sources[1].emit('snapshot',valid);assert.equal(seen.length,1);
 stream.stop();assert.equal(stream.fresh(),false);assert.equal(sources[1].closed,true);
 const unsupported=createSnapshotTransport({onSnapshot:()=>{},createSource:()=>{throw Error('not supported');}});
 unsupported.start();assert.equal(unsupported.fresh(),false);
});
