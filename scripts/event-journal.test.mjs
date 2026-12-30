import test from 'node:test';
import assert from 'node:assert/strict';
import {eventPath,eventRows,eventTypeOptions} from '../src/main/resources/static/event-journal.js';
test('recent event requests validate filters and cursors',()=>{
 assert.equal(eventPath({beforeId:42,type:'LIMIT_FILLED',limit:10}),'/events/recent?limit=10&beforeId=42&type=LIMIT_FILLED');
 assert.throws(()=>eventPath({beforeId:0}));assert.throws(()=>eventPath({type:'X'}));assert.throws(()=>eventPath({limit:201}));
 assert.match(eventTypeOptions('DEMO_RESET'),/value="DEMO_RESET" selected/);
});
test('event table handles reset and escapes untrusted text',()=>{
 const html=eventRows([{eventId:1,type:'DEMO_RESET',requestId:'<script>',occurredAt:0,ledgerSeq:6}]);
 assert.match(html,/&lt;script&gt;/);assert.doesNotMatch(html,/<script>/);assert.match(html,/1970-01-01T00:00:00.000Z/);
 assert.match(eventRows([]),/No matching/);
});
