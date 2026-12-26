import test from 'node:test';
import assert from 'node:assert/strict';
import {ratioText, percentText, performanceHtml} from '../src/main/resources/static/performance-view.js';
test('null, NaN and zero remain distinct',()=>{
 assert.equal(ratioText(null),'—');assert.equal(percentText(NaN),'—');
 assert.equal(percentText(0),'0.00%');assert.equal(ratioText(0),'0.000');
});
test('rolling table and undefined metrics are displayed without NaN',()=>{
 const c={hhi:1,effectiveBuckets:1,largestWeight:1,nonzeroBuckets:1};
 const html=performanceHtml({returns:{observations:0,cumulativeReturn:0,meanReturn:0,volatility:0,downsideDeviation:0,sharpe:null,sortino:null,positiveFrequency:0,historicalExpectedShortfall95:null},windows:[{ticks:10,available:0,cumulativeReturn:null,volatility:null}],drawdown:{currentDrawdown:0,maximumDrawdown:0,underwaterTicks:0,longestUnderwaterTicks:0},instrumentConcentration:c,sectorConcentration:c});
 assert.match(html,/10 ticks/);assert.match(html,/—/);assert.doesNotMatch(html,/NaN|undefined/);
});
