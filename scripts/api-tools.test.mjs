import test from 'node:test';
import assert from 'node:assert/strict';
import {ledgerPath,ledgerCsv,scenarioBody} from '../src/main/resources/static/api-tools.js';
test('ledger query encodes filters and exclusive cursor',()=>{
 const query=new URL(ledgerPath({symbol:'AAPL',side:'sell',beforeSeq:42}), 'https://example.test');
 assert.equal(query.searchParams.get('symbol'),'AAPL');
 assert.equal(query.searchParams.get('side'),'sell');
 assert.equal(query.searchParams.get('beforeSeq'),'42');
 assert.equal(new URL(ledgerPath(),'https://example.test').searchParams.has('side'),false);
});
test('CSV includes exact cents and quotes fields',()=>{
 const csv=ledgerCsv([{id:'order-1',time:0,symbol:'AAPL',side:'buy',qty:2,price:1234,total:2468,realized:0}]);
 assert.match(csv,/"12.34","24.68","0.00"/);
 assert.equal(csv.split('\r\n').length,2);
});
test('percent scenario converts to bps, omits blanks and rejects invalid values',()=>{
 assert.deepEqual(scenarioBody(-10,{Technology:'-12.25',Financials:''}),{defaultBps:-1000,sectorShocks:{Technology:-1225}});
 assert.throws(()=>scenarioBody(101));
 assert.throws(()=>scenarioBody('oops'));
 assert.throws(()=>scenarioBody(1.234));
});
