import {validOrderQuantity} from './order-preview.js';
const MAX_PRICE_CENTS=1_000_000_000_000;
export function limitPriceCents(value){
 const text=String(value).trim();
 if(!/^\d{1,11}(\.\d{1,2})?$/.test(text))throw Error('Enter a positive dollar price with at most two decimals');
 const [d,c='']=text.split('.');
 const cents=Number(d)*100+Number(c.padEnd(2,'0'));
 if(!Number.isSafeInteger(cents)||cents<1||cents>MAX_PRICE_CENTS)throw Error('Limit price out of range');
 return cents;
}
export function limitRequest(id,draft){
 const quantity=Number(draft.quantity);
 if(!/^[A-Za-z0-9_-]{1,80}$/.test(id)||!draft.symbol||!['buy','sell'].includes(draft.side)||!validOrderQuantity(quantity))
  throw Error('Enter a valid whole-share order');
 return {id,symbol:draft.symbol,side:draft.side,quantity,limitPrice:limitPriceCents(draft.price)};
}
export function limitPagePath({status='all',before=null,limit=50}={}){
 if(!Number.isSafeInteger(limit)||limit<1||limit>200)throw Error('Invalid page size');
 const p=new URLSearchParams({limit:String(limit)});
 if(status!=='all'){
  if(!['OPEN','FILLED','CANCELLED','REJECTED'].includes(status))throw Error('Invalid order status');
  p.set('status',status);
 }
 if(before!==null){if(!Number.isSafeInteger(before)||before<1)throw Error('Invalid cursor');p.set('beforeSeq',String(before));}
 return '/limit-orders?'+p.toString();
}
