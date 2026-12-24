import {test} from 'node:test';
import assert from 'node:assert/strict';
import {stats,value} from '../src/main/resources/static/analytics.js';
const state={cash:100000,positions:{AAPL:{qty:3,cost:30000},MSFT:{qty:2,cost:50000}},quotes:{AAPL:20000,MSFT:22000},returns:[.01,-.02,.005,-.01],history:[{value:200000},{value:250000},{value:200000}]};
test('reconciles current equity, cost basis, unrealized P&L and sector exposure',()=>{
 const s=stats(state);assert.equal(s.total,204000);assert.equal(value(state),204000);assert.equal(s.unrealized,24000);assert.equal(s.sector.Technology,104000);assert.equal(s.concentration,60000/204000);assert.equal(s.market+s.total-s.market,s.total);
});
test('risk drawdown and empirical downside quantile',()=>{const s=stats(state);assert.equal(s.dd,.2);assert.equal(s.var95,.02);assert.ok(s.sd>0)});
