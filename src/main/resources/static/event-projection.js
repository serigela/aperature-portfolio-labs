const n=value=>Number.isSafeInteger(value)&&value>=0?value.toLocaleString('en-US'):'—';
const timestamp=value=>Number.isSafeInteger(value)&&value>=0&&value<=8640000000000000?new Date(value).toISOString():'—';
const workerLabels={DISABLED:'Disabled',NOT_RUN:'Awaiting first run',IDLE:'Idle',PROCESSED:'Processed a batch',ERROR:'Last run failed'};
function workerHtml(worker){
 const observation=worker?.observation;
 const label=Object.hasOwn(workerLabels,observation?.outcome)?workerLabels[observation.outcome]:'Not available';
 if(worker?.enabled!==true&&worker?.enabled!==false)return '<p>Background worker: Not available</p>';
 return '<p>Background worker: '+label+' · Batch '+n(worker.batchSize)+' · Interval '+n(worker.intervalMs)+' ms</p>'+
  (observation?.completedAtMs!=null?'<p>Last run UTC: '+timestamp(observation.completedAtMs)+' · Processed '+n(observation.processedInBatch)+'</p>':'');
}
export function projectionHtml(status,audit,canMutate,pending,worker=null){

 const t=status?.totals;
 const controls='<button data-project-refresh '+(pending?'disabled':'')+'>Refresh checkpoint</button>'+
  (canMutate?'<button data-project-advance '+(pending||!(status?.pendingCount>0)?'disabled':'')+'>Process next 100</button>':'');
 const stats=t?'<div class="bodypad"><p>Checkpoint '+n(t.cursor)+' · '+n(status.pendingCount)+' pending · '+n(t.processed)+' processed</p>'+
  (status.pendingCount>0?'<p>Oldest pending event '+n(status.oldestPendingEventId)+' · Recorded UTC '+timestamp(status.oldestPendingOccurredAt)+'</p>':'')+
  '<p>Executed buys '+n(t.buyFills)+' · sells '+n(t.sellFills)+'</p>'+
  '<p>Buy notional '+n(t.buyNotionalCents)+' cents · Sell notional '+n(t.sellNotionalCents)+' cents</p>'+
  '<p>Submitted '+n(t.submitted)+' · matched '+n(t.matched)+' · cancelled '+n(t.cancelled)+' · rejected '+n(t.rejected)+'</p>'+
  '<p>Reset boundaries '+n(t.resets)+' · Last reset event '+n(t.lastResetId)+'</p>'+
  '<p>Independent audit: '+(audit?.stored?.cursor!==undefined&&audit.stored.cursor!==t.cursor?'Different checkpoint — refresh':audit?.reconciled===true?'Matched':audit?.reconciled===false?'Mismatch':'Not checked')+'</p>'+workerHtml(worker)+'</div>':'<div class="bodypad">No checkpoint loaded.</div>';
 return '<div class="panel section"><div class="panel-head"><div><h2>Durable consumer checkpoint</h2><p>Lifetime observed journal totals, not current account balances.</p></div><div>'+controls+'</div></div>'+stats+'</div>';
}
