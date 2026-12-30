const n=value=>Number.isSafeInteger(value)&&value>=0?value.toLocaleString('en-US'):'—';
export function projectionHtml(status,audit,canMutate,pending){
 const t=status?.totals;
 const controls='<button data-project-refresh '+(pending?'disabled':'')+'>Refresh checkpoint</button>'+
  (canMutate?'<button data-project-advance '+(pending||!(status?.pendingCount>0)?'disabled':'')+'>Process next 100</button>':'');
 const stats=t?'<div class="bodypad"><p>Checkpoint '+n(t.cursor)+' · '+n(status.pendingCount)+' pending · '+n(t.processed)+' processed</p>'+
  '<p>Executed buys '+n(t.buyFills)+' · sells '+n(t.sellFills)+'</p>'+
  '<p>Buy notional '+n(t.buyNotionalCents)+' cents · Sell notional '+n(t.sellNotionalCents)+' cents</p>'+
  '<p>Submitted '+n(t.submitted)+' · matched '+n(t.matched)+' · cancelled '+n(t.cancelled)+' · rejected '+n(t.rejected)+'</p>'+
  '<p>Reset boundaries '+n(t.resets)+' · Last reset event '+n(t.lastResetId)+'</p>'+
  '<p>Independent audit: '+(audit?.reconciled===true?'Matched':audit?.reconciled===false?'Mismatch':'Not checked')+'</p></div>':'<div class="bodypad">No checkpoint loaded.</div>';
 return '<div class="panel section"><div class="panel-head"><div><h2>Durable consumer checkpoint</h2><p>Lifetime observed journal totals, not current account balances.</p></div><div>'+controls+'</div></div>'+stats+'</div>';
}
