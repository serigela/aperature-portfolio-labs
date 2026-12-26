import test from 'node:test';
import assert from 'node:assert/strict';
import {limitPriceCents,limitRequest,limitPagePath} from '../src/main/resources/static/limit-orders.js';
test('decimal dollars convert to cents without rounding fractional cents',()=>{
 assert.equal(limitPriceCents('123.45'),12345);assert.equal(limitPriceCents('1.2'),120);
 assert.equal(limitPriceCents('0.01'),1);assert.equal(limitPriceCents('10000000000'),1000000000000);
 for(const n of ['0','-1','1.234','1e2','10000000001'])assert.throws(()=>limitPriceCents(n));
});
test('conditional request and cursor validation',()=>{
 assert.deepEqual(limitRequest('abc',{symbol:'AAPL',side:'sell',quantity:'2',price:'10.01'}),{id:'abc',symbol:'AAPL',side:'sell',quantity:2,limitPrice:1001});
 assert.throws(()=>limitRequest('bad id',{symbol:'AAPL',side:'buy',quantity:1,price:'1'}));
 assert.equal(limitPagePath({status:'OPEN',before:7}),'/limit-orders?limit=50&status=OPEN&beforeSeq=7');
 assert.throws(()=>limitPagePath({before:0}));
});
