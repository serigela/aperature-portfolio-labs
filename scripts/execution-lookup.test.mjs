import test from 'node:test';
import assert from 'node:assert/strict';
import {executionLookupPath,verifiedExecution} from '../src/main/resources/static/execution-lookup.js';
const attempt={id:'abc-123',symbol:'AAPL',side:'buy',qty:2};
const fill={...attempt,status:'FILLED',price:120,seq:7};
test('lookup is a read URL with a strict idempotency key',()=>{
 assert.equal(executionLookupPath(attempt.id),'/orders/execution?requestId=abc-123');
 for(const id of ['','a&side=sell','<script>','x'.repeat(81),null])assert.throws(()=>executionLookupPath(id));
});
test('rejects a mismatched or malformed execution response',()=>{
 assert.equal(verifiedExecution(fill,attempt),fill);
 for(const changed of [{id:'different'},{qty:3},{side:'sell'},{symbol:'SPY'},{price:NaN},{seq:-1},{status:'OPEN'}])
  assert.throws(()=>verifiedExecution({...fill,...changed},attempt));
});
