const safe=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const money=n=>(n/100).toLocaleString('en-US',{style:'currency',currency:'USD'});
const percent=bps=>(bps/100).toFixed(2)+'%';
export function rebalanceHtml(plan){
 const kpi=(name,value,detail)=>'<div class="panel kpi"><div class="kpi-label">'+name+'</div><div class="kpi-value">'+value+'</div><div class="kpi-detail">'+detail+'</div></div>';
 const rows=plan.rows.map(r=>'<tr><td><b>'+safe(r.symbol)+'</b></td><td>'+money(r.price)+'</td><td>'+r.currentShares+'</td><td>'+r.targetShares+'</td><td class="'+(r.deltaShares>0?'pos':r.deltaShares<0?'neg':'')+'">'+(r.deltaShares>0?'BUY ':r.deltaShares<0?'SELL ':'')+Math.abs(r.deltaShares)+'</td><td>'+percent(r.currentBps)+'</td><td>'+percent(r.targetBps)+'</td><td>'+percent(r.projectedBps)+'</td></tr>').join('');
 return '<div class="panel bodypad section"><b>As of simulated tick '+plan.tick+' · ledger '+plan.seq+'</b><p>Marked equity '+money(plan.equity)+' · cash target '+percent(plan.cashTargetBps)+'</p></div>'+
 '<div class="grid kpis">'+kpi('Projected cash',money(plan.projectedCash),'Current '+money(plan.currentCash))+kpi('Hypothetical buys',money(plan.buyNotional),'Sells '+money(plan.sellNotional))+kpi('Gross turnover',percent(plan.turnover*10000),'Buy plus sell notional / equity')+kpi('Projected drift',percent(plan.driftAfterBps),'Before '+percent(plan.driftBeforeBps))+'</div>'+
 '<div class="panel section"><div class="panel-head"><h2>Allocation breakdown</h2></div><div class="scroll"><table><thead><tr><th>Instrument</th><th>Mark</th><th>Held</th><th>Projected</th><th>Change</th><th>Current</th><th>Target</th><th>Projected weight</th></tr></thead><tbody>'+rows+'</tbody></table></div><div class="bodypad">Indicative quantities only; no reservation, fees, slippage or order submission.</div></div>';
}
