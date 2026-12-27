import test from 'node:test';
import assert from 'node:assert/strict';
import {allocationRequest,allocationFreshness} from '../src/main/resources/static/rebalance.js';
test('converts entered target percentages exactly and leaves implicit cash',()=>{
 assert.deepEqual(allocationRequest({AAPL:'10.01',SPY:'89.99',TLT:''},['AAPL','SPY','TLT']),{weights:{AAPL:1001,SPY:8999}});
 assert.deepEqual(allocationRequest({},['AAPL']),{weights:{}});
});
test('rejects invalid allocation boundaries and symbols',()=>{
 for(const draft of [{AAPL:'12.345'},{AAPL:'-1'},{AAPL:'101'},{AAPL:'1e2'},{ABC:'1'},{AAPL:'50.01',SPY:'50'}])
  assert.throws(()=>allocationRequest(draft,['AAPL','SPY']));
});
test('snapshot version changes mark plans historical',()=>{
 assert.match(allocationFreshness({tick:1,seq:2},{tick:1,seq:2}),/matches/);
 assert.match(allocationFreshness({tick:1,seq:2},{tick:2,seq:2}),/Historical/);
 assert.match(allocationFreshness({tick:1,seq:2},{tick:1,seq:3}),/Historical/);
});
