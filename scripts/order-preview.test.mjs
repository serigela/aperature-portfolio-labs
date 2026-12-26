import test from 'node:test';
import assert from 'node:assert/strict';
import {validOrderQuantity,previewPath,estimatedMaximum,previewStatus} from '../src/main/resources/static/order-preview.js';
test('preview URL and quantity bounds',()=>{
 assert.equal(previewPath({symbol:'AAPL',side:'sell',quantity:2}),'/orders/preview?symbol=AAPL&side=sell&qty=2');
 for(const quantity of [0,-1,1.5,100001,NaN])assert.equal(validOrderQuantity(quantity),false);
 assert.throws(()=>previewPath({symbol:'AAPL',side:'buy',quantity:0}));
 assert.throws(()=>previewPath({symbol:'AAPL',side:'other',quantity:1}));
});
test('maximum uses cash floor or inventory and caps both',()=>{
 assert.equal(estimatedMaximum({cash:1000,held:5,price:300,side:'buy'}),3);
 assert.equal(estimatedMaximum({cash:1000,held:5,price:300,side:'sell'}),5);
 assert.equal(estimatedMaximum({cash:900000,held:0,price:1,side:'buy'}),100000);
 assert.equal(estimatedMaximum({cash:1000,held:5,price:0,side:'buy'}),0);
});
test('review becomes stale when mark or account version changes and mismatched drafts never reuse it',()=>{
 const draft={symbol:'AAPL',side:'buy',quantity:2};
 const p={...draft,asOfSeq:1,asOfTick:4,result:{quoteCents:100,eligible:true}};
 const state={seq:1,tick:4,quotes:{AAPL:100}};
 assert.equal(previewStatus(p,draft,state),'eligible');
 assert.equal(previewStatus(p,draft,{...state,tick:5}),'stale');
 assert.equal(previewStatus(p,draft,{...state,seq:2}),'stale');
 assert.equal(previewStatus(p,draft,{...state,quotes:{AAPL:101}}),'stale');
 assert.equal(previewStatus(p,{...draft,quantity:3},state),'missing');
 assert.equal(previewStatus({...p,result:{...p.result,eligible:false}},draft,state),'rejected');
});
