import test from 'node:test';
import assert from 'node:assert/strict';
import {projectionHtml} from '../src/main/resources/static/event-projection.js';
test('observer sees totals without advance control; owner can process pending rows',()=>{
 const status={totals:{cursor:3,processed:2,buyNotionalCents:123},pendingCount:1};
 assert.match(projectionHtml(status,{reconciled:true},true,false),/Process next 100/);
 assert.doesNotMatch(projectionHtml(status,null,false,false),/data-project-advance/);
 assert.match(projectionHtml(status,{reconciled:false},false,false),/Mismatch/);
 assert.match(projectionHtml(status,null,true,true),/data-project-advance disabled/);
});
test('unsafe and missing data do not fabricate financial totals',()=>{
 const html=projectionHtml({totals:{cursor:'<script>',buyNotionalCents:NaN},pendingCount:-1},null,true,false);
 assert.doesNotMatch(html,/<script>|NaN/);assert.match(html,/—/);
});

test('shows actual pending event timestamp and a bounded worker observation',()=>{
 const status={totals:{cursor:2},pendingCount:1,oldestPendingEventId:4,oldestPendingOccurredAt:1000};
 const worker={enabled:true,batchSize:20,intervalMs:10000,observation:{outcome:'PROCESSED',completedAtMs:2000,processedInBatch:1}};
 const html=projectionHtml(status,{stored:{cursor:2},reconciled:true},true,false,worker);
 assert.match(html,/Oldest pending event 4/);
 assert.match(html,/1970-01-01T00:00:01.000Z/);
 assert.match(html,/Processed a batch/);
 assert.match(html,/Batch 20/);
 assert.match(html,/Independent audit: Matched/);
});
test('does not claim an audit for a different checkpoint or render unknown worker states',()=>{
 const html=projectionHtml({totals:{cursor:9},pendingCount:0},{stored:{cursor:8},reconciled:true},false,false,
   {enabled:true,observation:{outcome:'<script>',completedAtMs:Infinity}});
 assert.match(html,/Different checkpoint/);
 assert.doesNotMatch(html,/<script>|Infinity|Independent audit: Matched/);
 assert.match(html,/Not available/);
});
