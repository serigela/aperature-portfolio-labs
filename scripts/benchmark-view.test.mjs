import test from 'node:test';
import assert from 'node:assert/strict';
import {benchmarkChart,benchmarkHtml} from '../src/main/resources/static/benchmark-view.js';
test('normalized chart displays both paths and handles empty/constant windows',()=>{
 assert.match(benchmarkChart([]),/Waiting/);
 const html=benchmarkChart([{tick:10,portfolioIndex:100,benchmarkIndex:100},{tick:11,portfolioIndex:100,benchmarkIndex:100}]);
 assert.equal((html.match(/<path /g)||[]).length,2);assert.match(html,/both start at 100/);
 assert.doesNotMatch(html,/NaN|Infinity/);
});
test('unavailable benchmark metrics are distinct from zero',()=>{
 const html=benchmarkHtml({metrics:{portfolioCumulative:0,benchmarkCumulative:null,beta:null,alpha:null},points:[]});
 assert.match(html,/0\.00%/);assert.match(html,/—/);assert.doesNotMatch(html,/NaN|undefined/);
});
