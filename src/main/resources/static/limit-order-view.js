const safe=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const money=n=>(n/100).toLocaleString('en-US',{style:'currency',currency:'USD'});
export function limitTable(rows,canMutate=true){
 const body=rows.map(o=>'<tr><td>'+o.orderSeq+'</td><td><b>'+safe(o.symbol)+'</b><small>'+safe(o.id)+'</small></td><td>'+safe(o.side.toUpperCase())+'</td><td>'+o.quantity+'</td><td>'+money(o.limitPrice)+'</td><td><span class="pill '+(o.status==='REJECTED'?'sell':'')+'">'+safe(o.status)+'</span><small>'+safe(o.reason??'')+'</small></td><td>'+ (o.fillSeq??'—')+'</td><td>'+(o.status==='OPEN'&&canMutate?'<button class="smallbtn" data-limit-cancel="'+safe(o.id)+'">Cancel</button>':'—')+'</td></tr>').join('');
 return '<div class="scroll"><table><thead><tr><th>Order seq</th><th>Instrument / ID</th><th>Side</th><th>Shares</th><th>Limit</th><th>Status</th><th>Fill seq</th><th>Action</th></tr></thead><tbody>'+body+'</tbody></table></div>'+
 (!rows.length?'<div class="empty">No matching conditional orders.</div>':'');
}
export function limitAuditHtml(a){
 return '<div class="panel bodypad section" role="status"><h2 class="'+(a.reconciled?'pos':'neg')+'">'+(a.reconciled?'Conditional orders reconciled':'Conditional order discrepancies')+'</h2><p>'+a.orders+' orders · '+a.open+' open · '+a.filled+' filled · '+a.cancelled+' cancelled · '+a.rejected+' rejected · '+a.mismatchCount+' mismatches</p><p>'+a.discrepancies.map(safe).join(' · ')+'</p></div>';
}
