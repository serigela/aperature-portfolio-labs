// Pure request and serialization helpers; unit-tested without a browser.
export function ledgerPath({side='all',symbol='',beforeSeq=null,limit=50}={}){
 const p=new URLSearchParams({limit:String(limit)});
 if(side!=='all')p.set('side',side);
 if(symbol)p.set('symbol',symbol);
 if(beforeSeq!==null)p.set('beforeSeq',String(beforeSeq));
 return '/ledger?'+p.toString();
}
const fields=['id','time','symbol','side','quantity','price_usd','notional_usd','realized_pnl_usd'];
const csvField=value=>'"'+String(value).replaceAll('"','""')+'"';
export function ledgerCsv(items){
 return [fields,...items.map(t=>[t.id,new Date(t.time).toISOString(),t.symbol,t.side,t.qty,(t.price/100).toFixed(2),(t.total/100).toFixed(2),(t.realized/100).toFixed(2)])].map(row=>row.map(csvField).join(',')).join('\r\n');
}
export function scenarioBody(defaultPercent,overrides={}){
 const bps=v=>{const n=Number(v);if(!Number.isFinite(n)||n< -100||n>100||Math.abs(n*100-Math.round(n*100))>1e-6)throw Error('Shock must be from −100% to +100% with at most two decimal places');return Math.round(n*100);};
 return {defaultBps:bps(defaultPercent),sectorShocks:Object.fromEntries(Object.entries(overrides).filter(([,v])=>String(v).trim()!=='').map(([k,v])=>[k,bps(v)]))};
}
