export const assets=[
 ['AAPL','Apple','Technology',195.42,0.017],['MSFT','Microsoft','Technology',428.76,0.014],['NVDA','NVIDIA','Technology',142.83,0.031],['JPM','JPMorgan Chase','Financials',238.21,0.012],['SPY','S&P 500 ETF','Broad market',590.12,0.009],['GLD','Gold ETF','Commodities',247.18,0.011],['TLT','Treasury Bond ETF','Fixed income',92.34,0.008],['XOM','Exxon Mobil','Energy',112.67,0.016]
].map(([symbol,name,sector,price,vol])=>({symbol,name,sector,price:Math.round(price*100),vol}));
export const INITIAL=10000000;
export const value=s=>s.cash+Object.entries(s.positions).reduce((n,[k,p])=>n+p.qty*s.quotes[k],0);
export function stats(s){
 let rows=Object.entries(s.positions).map(([symbol,p])=>{let a=assets.find(a=>a.symbol===symbol),market=p.qty*s.quotes[symbol];return {...a,...p,quote:s.quotes[symbol],market,pnl:market-p.cost,weight:market/value(s)};}).sort((a,b)=>b.market-a.market);
 let total=value(s),cost=rows.reduce((a,r)=>a+r.cost,0),market=total-s.cash,sector={};for(const r of rows)sector[r.sector]=(sector[r.sector]||0)+r.market;
 let ret=s.returns,mean=ret.reduce((a,b)=>a+b,0)/(ret.length||1),sd=Math.sqrt(ret.reduce((a,b)=>a+(b-mean)**2,0)/Math.max(1,ret.length-1));let peak=0,dd=0;for(const h of s.history){peak=Math.max(peak,h.value);dd=Math.max(dd,(peak-h.value)/peak);}
 let sorted=[...ret].sort((a,b)=>a-b),var95=sorted.length?Math.max(0,-sorted[Math.max(0,Math.ceil(.05*sorted.length)-1)]):0;
 return {rows,total,cost,market,unrealized:market-cost,sector,sd,dd,var95,stress:market*.1,concentration:rows[0]?.weight||0};
}
