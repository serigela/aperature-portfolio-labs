import test from 'node:test';
import assert from 'node:assert/strict';
import {operationsHtml} from '../src/main/resources/static/operations-view.js';
test('reports two distinct reconciliation results and captured sequence',()=>{
 const html=operationsHtml({observation:{status:'MISMATCH',completedAtMs:0,check:{asOfTick:5,asOfSeq:8,fillCount:8,orderCount:0,ledgerReconciled:false,ordersReconciled:true}}});
 assert.match(html,/Discrepancy detected/);assert.match(html,/Captured tick 5 · ledger sequence 8/);
 assert.match(html,/Ledger replay<\/td><td>Mismatch<\/td><td>8/);
 assert.match(html,/Conditional order audit<\/td><td>Matched<\/td><td>0/);
});
test('stale success is not shown as fresh; capacity and disabled states are not passes',()=>{
 assert.match(operationsHtml({stale:true,observation:{status:'PASS'}}),/Stale observation · Reconciled/);
 const capacity=operationsHtml({observation:{status:'CAPACITY',check:{}}});
 assert.match(capacity,/Replay capacity exceeded/);assert.match(capacity,/Not checked/);
 assert.match(operationsHtml({observation:{status:'DISABLED'}}),/Monitoring disabled/);
});
test('untrusted enum and malformed numbers cannot inject HTML or counterfeit observations',()=>{
 const html=operationsHtml({observation:{status:'<script>',completedAtMs:Infinity,check:{asOfTick:'<img>',fillCount:NaN}}});
 assert.match(operationsHtml({observation:{status:'constructor'}}),/Unknown status/);
 assert.match(html,/Unknown status/);assert.doesNotMatch(html,/<script>|<img>|NaN|Invalid Date/);
});
