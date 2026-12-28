const statuses={
 PASS:['Reconciled','Both checks matched the captured ledger and order book.','pos'],
 MISMATCH:['Discrepancy detected','Inspect the detailed ledger and order-book reconciliation reports.','neg'],
 CAPACITY:['Replay capacity exceeded','A complete check could not be performed within the replay budget.','neg'],
 ERROR:['Check failed','The last attempt did not complete. Inspect the service logs.','neg'],
 NOT_RUN:['Waiting for first check','No reconciliation has completed since startup or demo reset.',''],
 DISABLED:['Monitoring disabled','Periodic reconciliation is disabled in local configuration.','']
};
const number=value=>Number.isSafeInteger(value)&&value>=0?value.toLocaleString('en-US'):'—';
const verdict=value=>value===true?'Matched':value===false?'Mismatch':'Not checked';
const timestamp=value=>Number.isSafeInteger(value)&&value>=0&&value<=8640000000000000?new Date(value).toISOString():'—';

export function operationsHtml(data){
 const observation=data?.observation;
 const status=observation?.status;
 const [label,description,css]=(Object.hasOwn(statuses,status)?statuses[status]:null)??['Unknown status','Refresh and inspect the server response.','neg'];
 const check=observation?.check;
 const outdated=data?.stale===true;
 const title=outdated?'Stale observation · '+label:label;
 const rows=[
  ['Ledger replay',verdict(check?.ledgerReconciled),number(check?.fillCount)],
  ['Conditional order audit',verdict(check?.ordersReconciled),number(check?.orderCount)]
 ].map(([name,result,count])=>'<tr><td>'+name+'</td><td>'+result+'</td><td>'+count+'</td></tr>').join('');
 return '<div class="panel bodypad section"><h2 class="'+(outdated?'neg':css)+'">'+title+'</h2><p>'+description+'</p>'+
  (outdated?'<p class="neg">The observation is older than the allowed interval; do not interpret it as current health.</p>':'')+
  '<p>Last completed attempt: '+timestamp(observation?.completedAtMs)+'</p>'+
  '<p>Captured tick '+number(check?.asOfTick)+' · ledger sequence '+number(check?.asOfSeq)+'</p></div>'+
  '<div class="panel section"><div class="panel-head"><h2>Reconciliation detail</h2></div><div class="scroll"><table>'+
  '<thead><tr><th>Check</th><th>Result</th><th>Records examined</th></tr></thead><tbody>'+rows+'</tbody></table></div>'+
  '<div class="table-bottom">Historical observation only. Checks never fix balances or place orders.</div></div>';
}
