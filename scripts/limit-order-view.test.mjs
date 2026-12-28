import test from 'node:test';
import assert from 'node:assert/strict';
import {limitTable,limitAuditHtml} from '../src/main/resources/static/limit-order-view.js';
test('only open orders render cancel buttons and identifiers are escaped',()=>{
 const common={orderSeq:1,symbol:'AAPL',side:'buy',quantity:1,limitPrice:1234,reason:null,fillSeq:null};
 const html=limitTable([{...common,id:'open',status:'OPEN'},{...common,id:'<closed>',status:'FILLED',fillSeq:7}]);
 assert.match(html,/data-limit-cancel="open"/);assert.equal((html.match(/data-limit-cancel/g)||[]).length,1);
 assert.match(html,/&lt;closed&gt;/);assert.match(html,/\$12\.34/);
});
test('audit handles discrepancy text safely',()=>{
 assert.match(limitAuditHtml({reconciled:false,orders:1,open:0,filled:1,cancelled:0,rejected:0,mismatchCount:1,discrepancies:['<bad>']}),/&lt;bad&gt;/);
});

test('observer can inspect open orders without a cancellation control',()=>{
 const html=limitTable([{orderSeq:1,symbol:'AAPL',side:'buy',quantity:1,limitPrice:1234,reason:null,fillSeq:null,id:'open',status:'OPEN'}],false);
 assert.match(html,/OPEN/);assert.doesNotMatch(html,/data-limit-cancel/);
});
