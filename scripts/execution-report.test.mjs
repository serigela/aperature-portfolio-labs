import test from 'node:test';
import assert from 'node:assert/strict';
import {executionPath,executionReportHtml} from '../src/main/resources/static/execution-report.js';
test('report and export share inclusive range and side/symbol filters',()=>{
 assert.equal(executionPath('report',{side:'sell',symbol:'AAPL',fromSeq:'7',toSeq:12}),'/executions/report?fromSeq=7&toSeq=12&symbol=AAPL&side=sell');
 assert.equal(executionPath('export'),'/executions/export');
 for(const fromSeq of ['0','1.5','bad'])assert.throws(()=>executionPath('report',{fromSeq}));
 assert.throws(()=>executionPath('report',{fromSeq:12,toSeq:7}));
 assert.throws(()=>executionPath('report',{side:'wrong'}));
});
test('report formats cents and null sell frequency without inventing values',()=>{
 const totals={executions:1,grossNotional:1234,buyNotional:1234,sellNotional:0,netCashFlow:-1234,realizedPnl:0,profitableSells:0,losingSells:0,flatSells:0,profitableSellFrequency:null};
 const html=executionReportHtml({asOfTick:2,asOfSeq:7,report:{totals,symbols:[{symbol:'AAPL',boughtShares:1,soldShares:0,averageBuyPriceCents:1234,averageSellPriceCents:null,totals}]}});
 assert.match(html,/\$12\.34/);assert.match(html,/—/);assert.doesNotMatch(html,/NaN|undefined/);
});
