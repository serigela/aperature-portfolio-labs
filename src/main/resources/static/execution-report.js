const fmt=n=>Number.isFinite(n)?(n/100).toLocaleString('en-US',{style:'currency',currency:'USD'}):'—';
const pct=n=>Number.isFinite(n)?(100*n).toFixed(1)+'%':'—';
const safe=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
export function executionPath(kind,{side='all',symbol='',fromSeq='',toSeq=''}={}){
 if(!['report','export'].includes(kind))throw Error('Invalid report type');
 const p=new URLSearchParams();
 const parse=value=>{
  if(String(value).trim()==='')return null;
  const n=Number(value);
  if(!Number.isSafeInteger(n)||n<1)throw Error('Sequence must be a positive whole number');
  return n;
 };
 const from=parse(fromSeq),to=parse(toSeq);
 if(from!==null&&to!==null&&from>to)throw Error('From sequence must not exceed to sequence');
 if(from!==null)p.set('fromSeq',String(from));
 if(to!==null)p.set('toSeq',String(to));
 if(symbol)p.set('symbol',symbol);
 if(side!=='all'){
  if(!['buy','sell'].includes(side))throw Error('Invalid side filter');
  p.set('side',side);
 }
 return '/executions/'+kind+(p.size?'?'+p.toString():'');
}
export function executionReportHtml(snapshot){
 const t=snapshot.report.totals;
 const pair=(name,value)=>'<div class="riskline"><span>'+name+'</span><strong>'+value+'</strong></div>';
 const totals=pair('Executions',t.executions)+pair('Gross notional',fmt(t.grossNotional))+
  pair('Buy notional',fmt(t.buyNotional))+pair('Sell notional',fmt(t.sellNotional))+
  pair('Net cash flow',fmt(t.netCashFlow))+pair('Realized P&L',fmt(t.realizedPnl))+
  pair('Profitable / losing / flat sells',t.profitableSells+' / '+t.losingSells+' / '+t.flatSells)+pair('Profitable sell frequency',pct(t.profitableSellFrequency));
 const rows=snapshot.report.symbols.map(r=>'<tr><td>'+safe(r.symbol)+'</td><td>'+r.boughtShares+'</td><td>'+r.soldShares+'</td><td>'+fmt(r.averageBuyPriceCents)+'</td><td>'+fmt(r.averageSellPriceCents)+'</td><td>'+fmt(r.totals.realizedPnl)+'</td></tr>').join('');
 return '<p>Snapshot tick '+snapshot.asOfTick+' · ledger sequence '+snapshot.asOfSeq+' · matching executions '+t.executions+'</p>'+totals+
 '<div class="scroll"><table><thead><tr><th>Symbol</th><th>Bought shares</th><th>Sold shares</th><th>Avg buy price</th><th>Avg sell price</th><th>Realized P&L</th></tr></thead><tbody>'+rows+'</tbody></table></div>'+
 (!rows?'<p>No matching executions.</p>':'');
}
