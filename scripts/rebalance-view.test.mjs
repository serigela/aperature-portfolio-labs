import test from 'node:test';
import assert from 'node:assert/strict';
import {rebalanceHtml} from '../src/main/resources/static/rebalance-view.js';
test('output distinguishes buy and sell deltas and escapes symbols',()=>{
 const row={symbol:'<script>',price:12345,currentShares:2,targetShares:4,deltaShares:2,currentBps:100,targetBps:200,projectedBps:190};
 const html=rebalanceHtml({tick:9,seq:5,equity:1000000,currentCash:10000,projectedCash:15000,cashTargetBps:100,buyNotional:24690,sellNotional:29690,turnover:.05438,driftBeforeBps:200,driftAfterBps:10,rows:[row,{...row,symbol:'SPY',deltaShares:-1}]});
 assert.match(html,/BUY 2/);assert.match(html,/SELL 1/);assert.match(html,/&lt;script&gt;/);assert.doesNotMatch(html,/<script>/);
 assert.match(html,/5\.44%/);assert.match(html,/0\.10%/);assert.match(html,/no reservation/);
});
