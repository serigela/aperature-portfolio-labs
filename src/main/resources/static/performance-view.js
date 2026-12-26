// Pure presentation of the server-calculated report. Null metrics are unavailable, not zero.
export const ratioText=n=>Number.isFinite(n)?n.toFixed(3):'—';
export const percentText=n=>Number.isFinite(n)?(n*100).toFixed(2)+'%':'—';
const row=(label,value,detail='')=>'<div class="riskline"><span>'+label+(detail?' <small>'+detail+'</small>':'')+'</span><strong>'+value+'</strong></div>';
const panel=(title,body)=>'<div class="panel section"><div class="panel-head"><h2>'+title+'</h2></div><div class="bodypad">'+body+'</div></div>';
export function performanceHtml(report){
 const r=report.returns,d=report.drawdown;
 const windows='<div class="scroll"><table><thead><tr><th>Window</th><th>Observations</th><th>Compounded return</th><th>Tick volatility</th></tr></thead><tbody>'+
 report.windows.map(w=>'<tr><td>'+ratioText(w.ticks).replace(/\.000$/,'')+' ticks</td><td>'+ratioText(w.available).replace(/\.000$/,'')+'</td><td>'+percentText(w.cumulativeReturn)+'</td><td>'+percentText(w.volatility)+'</td></tr>').join('')+'</tbody></table></div>';
 const concentration=(title,c)=>panel(title,row('HHI',ratioText(c.hhi))+
 row('Effective buckets',ratioText(c.effectiveBuckets))+row('Largest bucket',percentText(c.largestWeight))+
 row('Nonzero buckets',ratioText(c.nonzeroBuckets)));
 return panel('Return statistics',row('Compounded retained return',percentText(r.cumulativeReturn))+
 row('Mean tick return',percentText(r.meanReturn))+row('Tick volatility',percentText(r.volatility))+
 row('Downside deviation',percentText(r.downsideDeviation))+row('Sharpe · zero risk-free',ratioText(r.sharpe))+
 row('Sortino · zero target',ratioText(r.sortino))+row('Positive tick frequency',percentText(r.positiveFrequency))+
 row('Historical expected shortfall 95%',percentText(r.historicalExpectedShortfall95),'20+ observations required'))+
 panel('Rolling windows',windows)+panel('Drawdown',row('Current drawdown',percentText(d.currentDrawdown))+
 row('Maximum drawdown',percentText(d.maximumDrawdown))+row('Current underwater ticks',ratioText(d.underwaterTicks))+
 row('Longest underwater ticks',ratioText(d.longestUnderwaterTicks)))+
 '<div class="grid main-grid">'+concentration('Instrument concentration (including cash)',report.instrumentConcentration)+
 concentration('Sector concentration (including cash)',report.sectorConcentration)+'</div>';
}
