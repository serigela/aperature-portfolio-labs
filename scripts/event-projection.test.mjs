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
