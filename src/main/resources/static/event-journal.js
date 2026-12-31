const types=['FILL_EXECUTED','LIMIT_SUBMITTED','LIMIT_CANCELLED','LIMIT_FILLED','LIMIT_REJECTED','DEMO_RESET'];
const escape=v=>String(v??'—').replace(/[&<>"']/g,ch=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[ch]));
export function eventPath({beforeId=null,type='',limit=50}={}){
 if(!Number.isSafeInteger(limit)||limit<1||limit>200)throw Error('Invalid event page limit');
 if(beforeId!==null&&(!Number.isSafeInteger(beforeId)||beforeId<1))throw Error('Invalid event cursor');
 if(type&&!types.includes(type))throw Error('Invalid event type');
 const p=new URLSearchParams({limit:String(limit)});
 if(beforeId!==null)p.set('beforeId',String(beforeId));
 if(type)p.set('type',type);
 return '/events/recent?'+p;
}
export function eventTypeOptions(selected){
 return ['<option value="">All event types</option>',...types.map(t=>'<option value="'+t+'" '+(t===selected?'selected':'')+'>'+t.replaceAll('_',' ')+'</option>')].join('');
}
export function eventRows(rows){
 if(!rows.length)return '<tr><td colspan="11">No matching recorded events.</td></tr>';
 return rows.map(e=>{
  const time=Number.isSafeInteger(e.occurredAt)&&e.occurredAt>=0&&e.occurredAt<=8640000000000000?new Date(e.occurredAt).toISOString():'—';
  return '<tr><td>'+escape(e.eventId)+'</td><td>'+escape(e.type)+'</td><td>'+escape(e.requestId)+'</td><td>'+escape(e.symbol)+'</td>'+
   '<td>'+escape(e.side)+'</td><td>'+escape(e.quantity)+'</td><td>'+escape(e.priceCents)+'</td><td>'+escape(e.ledgerSeq)+'</td><td>'+escape(e.orderSeq)+'</td><td>'+escape(e.reason)+'</td><td>'+escape(time)+'</td></tr>';
 }).join('');
}
