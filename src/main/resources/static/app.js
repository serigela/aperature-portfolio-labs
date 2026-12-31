import {executionLookupPath,verifiedExecution} from './execution-lookup.js';
import {projectionHtml} from './event-projection.js';
import {eventPath,eventTypeOptions,eventRows} from './event-journal.js';
import {operationsHtml} from './operations-view.js';
import {createSessionClient} from './session-client.js';
import {allocationRequest,allocationFreshness} from './rebalance.js';
import {rebalanceHtml} from './rebalance-view.js';
import {assets,INITIAL,stats,value} from './analytics.js';
import {ledgerPath,ledgerCsv,scenarioBody,projectionPath} from './api-tools.js';
import {performanceHtml} from './performance-view.js';
import {benchmarkHtml} from './benchmark-view.js';
import {limitRequest,limitPagePath} from './limit-orders.js';
import {limitTable,limitAuditHtml} from './limit-order-view.js';
import {createSnapshotTransport} from './snapshot-stream.js';
import {validOrderQuantity,previewPath,estimatedMaximum,previewStatus} from './order-preview.js';
import {executionPath,executionReportHtml} from './execution-report.js';
const $=s=>document.querySelector(s), $$=s=>[...document.querySelectorAll(s)];
let session=null,sessionPending=false;
const canMutate=()=>session?.canMutate===true;
const {api,refreshSession}=createSessionClient({onSession:applySession,onAccessLost:invalidateSession});
function applySession(next){
 const changed=session?.mode!==next.mode||session?.role!==next.role||session?.username!==next.username;
 session=next;
 $('#sessionLabel').textContent=next.mode==='DEMO'?'DEMO ACCESS':next.role==='OWNER'?'OWNER ACCESS':'READ-ONLY OBSERVER';
 $('#sessionIdentity').textContent=next.username??'Aperture User';
 $('#sessionDetail').textContent=next.mode==='DEMO'?'Local demo · authentication off':next.role==='OWNER'?'Shared paper account · owner':'Shared paper account · observer';
 syncAccessControls();
 if(!canMutate()&&$('#tradeDialog').open)$('#tradeDialog').close();
 if(changed&&state)render();
}
function syncAccessControls(){
 const allowed=canMutate();
 for(const control of $$('#newTrade,#pause,#reset,#vol,[data-trade]'))control.disabled=!allowed;
}
function invalidateSession(error){
 session=null;state=null;revision++;snapshotStream.stop();clearAttempt();
 invalidateAccountViews();
 if($('#tradeDialog').open)$('#tradeDialog').close();
 syncAccessControls();
 $('#sessionLabel').textContent='ACCESS UNAVAILABLE';
 $('#sessionIdentity').textContent='Aperture User';
 $('#sessionDetail').textContent='Access must be verified';
 $('#connection').textContent='ACCESS UNAVAILABLE';
 $('#ticker').replaceChildren();
 $('#content').innerHTML='<div class="panel bodypad" role="alert"><h2>Local access unavailable</h2><p>'+safe(error.message)+'</p><button data-session-retry>Recheck access</button></div>';
}
async function initializeSession(){
 if(sessionPending)return;
 sessionPending=true;snapshotStream.stop();
 try{
  await refreshSession();
  if(!state)refresh();
  snapshotStream.start();
 }catch(error){invalidateSession(error); }finally{sessionPending=false;}
}
let consumerState=null,consumerAudit=null,consumerWorker=null,consumerPending=false,consumerError="",consumerGeneration=0;
let journalRows=[],journalCursor=null,journalPending=false,journalError="",journalType="",journalGeneration=0;
let operationsResult=null,operationsPending=false,operationsError='',operationsGeneration=0;
let state=null,page='overview',running=false,side='buy',range=100,filter='all',query='',stress=10;
let busy=false,polling=false,orderId=null,displayedPrice=null,revision=0;
let lastAttempt=null;
let limitAuditResult=null,limitAuditPending=false,limitAuditError='',limitAuditGeneration=0;
let limitDraft={symbol:'AAPL',side:'buy',quantity:'1',price:''},limitId=null,limitRows=[],limitCursor=null,limitFilter='all',limitLoading=false,limitPlacing=false,limitError='',limitGeneration=0;
let orderReview=null,reviewPending=false,reviewError='',reviewGeneration=0;
let ledgerRows=[],ledgerCursor=null,ledgerPending=false,ledgerError='',ledgerRequest=0;
let reportFrom='',reportTo='',executionReport=null,executionReportBusy=false,executionReportError='',reportGeneration=0;
let scenarioDefault='-10',sectorOverrides={},scenarioResult=null,scenarioPending=false,scenarioError='',scenarioGeneration=0;
let projectionSettings={horizonTicks:'10',paths:'2000',seed:'42'},projectionResult=null,projectionPending=false,projectionError='',projectionGeneration=0;
let accountingResult=null,accountingPending=false,accountingError='',accountingGeneration=0;
let performanceResult=null,performancePending=false,performanceError='',performanceGeneration=0;
let allocationDraft={},allocationResult=null,allocationPending=false,allocationError='',allocationGeneration=0;
let benchmarkResult=null,benchmarkPending=false,benchmarkError='',benchmarkGeneration=0;
// Invalidate all account-derived asynchronous results at a reset/access boundary.
function invalidateAccountViews(){
 consumerGeneration++;consumerState=null;consumerAudit=null;consumerWorker=null;consumerPending=false;consumerError='';
 journalGeneration++;journalRows=[];journalCursor=null;journalPending=false;journalError='';
 operationsGeneration++;operationsResult=null;operationsPending=false;operationsError='';
 allocationGeneration++;allocationResult=null;allocationPending=false;allocationError='';
 projectionGeneration++;projectionResult=null;projectionPending=false;projectionError='';
 scenarioGeneration++;scenarioResult=null;scenarioPending=false;scenarioError='';
 accountingGeneration++;accountingResult=null;accountingPending=false;accountingError='';
 performanceGeneration++;performanceResult=null;performancePending=false;performanceError='';
 benchmarkGeneration++;benchmarkResult=null;benchmarkPending=false;benchmarkError='';
 limitGeneration++;limitRows=[];limitCursor=null;limitLoading=false;limitError='';limitId=null;limitDraft.price='';
 limitAuditGeneration++;limitAuditResult=null;limitAuditPending=false;limitAuditError='';
 ledgerRequest++;ledgerRows=[];ledgerCursor=null;ledgerPending=false;ledgerError='';clearExecutionReport();
 clearReview();
}
const compactPortfolio='/portfolio?includeTransactions=false';
const money=n=>(n/100).toLocaleString('en-US',{style:'currency',currency:'USD'}), pct=n=>(100*n).toFixed(2)+'%', signed=n=>(n>=0?'+':'−')+money(Math.abs(n)), cls=n=>n>=0?'pos':'neg', signedPct=n=>(n>=0?'+':'')+pct(n), fmtTime=t=>new Date(t).toLocaleString('en-US',{month:'short',day:'numeric',hour:'numeric',minute:'2-digit'});
const safe=s=>String(s).replace(/[&<>"']/g,ch=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[ch]));
function apply(next){if(!session)return;state=next;running=next.running;$('#pause').textContent=running?'Ⅱ Pause feed':'▷ Resume feed';$('#feedLabel').textContent=running?'SIM FEED ACTIVE':'FEED PAUSED';$('#feedLabel').parentElement.classList.toggle('paused',!running);}
function toast(s){$('#toast').textContent=s;$('#toast').style.display='block';clearTimeout(toast.timer);toast.timer=setTimeout(()=>$('#toast').style.display='none',3500)}
function receiveSnapshot(next,label){
 if(!session)return;
 const hadState=Boolean(state);apply(next);
 if(hadState&&(page==='architecture'||page==='operations'||page==='events'||page==='transactions'||page==='limits'||page==='accounting'||page==='performance'||page==='benchmark'||page==='rebalance'||document.activeElement?.matches('input,select'))){ticker();if(page==='rebalance')updateAllocationFreshness();if($('#tradeDialog').open)orderSummary();}else render();
 $('#connection').textContent=label;$('#connection').classList.remove('neg');
}
async function refresh(){
 if(!session||busy||polling)return;polling=true;const started=revision;
 try{const next=await api(compactPortfolio);if(busy||started!==revision)return;receiveSnapshot(next,'DATABASE CONNECTED');}
 catch(e){if(busy||started!==revision)return;$('#connection').textContent='CONNECTION LOST';$('#connection').classList.add('neg');if(!state)$('#content').innerHTML='<div class="panel bodypad"><h2>Backend unavailable</h2><p>Start the Spring Boot application and reload. '+safe(e.message)+'</p></div>';}
 finally{polling=false;}
}
const snapshotStream=createSnapshotTransport({onSnapshot:next=>{
 if(!session||busy)return false;
 revision++;receiveSnapshot(next,'LIVE STREAM');return true;
}});
async function command(path,options){if(!canMutate()){toast('Owner access required');return}if(busy)return;busy=true;revision++;snapshotStream.stop();try{apply(await api(path,options));if(path.startsWith('/reset')){invalidateAccountViews();clearAttempt();}render();if(session&&path.startsWith('/reset')&&page==='transactions')loadLedger(true);if(session&&path.startsWith('/reset')&&page==='accounting')loadAccounting();if(session&&path.startsWith('/reset')&&page==='performance')loadPerformance();if(session&&path.startsWith('/reset')&&page==='benchmark')loadBenchmark();if(session&&path.startsWith('/reset')&&page==='limits')loadLimitPage(true);if(session&&path.startsWith('/reset')&&page==='operations')loadOperations();if(session&&path.startsWith('/reset')&&page==='events'){loadEvents(true);loadConsumer()}}catch(e){toast(e.message)}finally{busy=false;if(session)snapshotStream.start()}}
const titles={overview:'Overview',holdings:'Holdings',market:'Market watch',transactions:'Transactions',limits:'Limit orders',accounting:'Cost basis & lots',performance:'Performance',benchmark:'Benchmark',rebalance:'Rebalance planner',risk:'Risk analytics',operations:'Operations',events:'Event journal',architecture:'Engineering guide'};
function title(h,description,actions=''){return '<div class="titlebar"><div><div class="eyebrow">PORTFOLIO / USD</div><h1>'+h+'</h1><p>'+description+'</p></div>'+actions+'</div>'}
function kpi(label,num,detail,c=''){return '<div class="panel kpi"><div class="kpi-label">'+label+'</div><div class="kpi-value '+c+'">'+num+'</div><div class="kpi-detail">'+detail+'</div></div>'}
function panelHead(h,desc='',action=''){return '<div class="panel-head"><div><h2>'+h+'</h2>'+(desc?'<p>'+desc+'</p>':'')+'</div>'+action+'</div>'}
function ticker(){ $('#ticker').innerHTML=assets.map(a=>{let p=state.quotes[a.symbol],r=(p-state.previous[a.symbol])/state.previous[a.symbol];return '<div class="ticker-item"><strong>'+a.symbol+'</strong><span class="'+cls(r)+'">'+signedPct(r)+'</span><div>'+money(p)+'</div></div>'}).join('')}
function chart(){
 let hist=state.history.slice(-range), vals=hist.map(h=>h.value);if(vals.length===1)vals.push(vals[0]);let lo=Math.min(...vals),hi=Math.max(...vals),pad=Math.max((hi-lo)*.15,100),min=lo-pad,max=hi+pad;let W=670,H=205,x=i=>i/(vals.length-1)*(W-75),y=v=>12+(max-v)/(max-min)*(H-40);let path=vals.map((v,i)=>(i?'L':'M')+x(i).toFixed(1)+' '+y(v).toFixed(1)).join(' ');let grid=Array.from({length:5},(_,i)=>{let d=i/4,v=max-d*(max-min),yy=y(v);return '<line x1="0" y1="'+yy+'" x2="'+(W-70)+'" y2="'+yy+'" stroke="#2b3138" stroke-dasharray="4 4"/><text x="'+(W-64)+'" y="'+(yy+4)+'" fill="#8c96a5" font-size="11">'+(v/100000).toFixed(1)+'k</text>'}).join('');
 return '<div class="panel">'+panelHead('Portfolio performance','Simulated equity over observation ticks','<div class="seg">'+[30,100,300].map(n=>'<button class="smallbtn '+(range===n?'selected':'')+'" data-range="'+n+'">'+(n===300?'ALL':n+'T')+'</button>').join('')+'</div>')+'<div class="chartbody"><div class="chart-total">'+money(value(state))+'</div><div class="'+cls(value(state)-INITIAL)+'" style="font:13px var(--mono)">'+signed(value(state)-INITIAL)+' ('+signedPct((value(state)-INITIAL)/INITIAL)+') all time</div><div class="chart-wrap"><svg viewBox="0 0 '+W+' '+H+'" role="img" aria-label="Portfolio equity history"><defs><linearGradient id="fillChart" x1="0" x2="0" y1="0" y2="1"><stop offset="0%" stop-color="#56e3ad" stop-opacity=".25"/><stop offset="100%" stop-color="#56e3ad" stop-opacity="0"/></linearGradient></defs>'+grid+'<path d="'+path+' L'+x(vals.length-1)+' '+(H-24)+' L0 '+(H-24)+' Z" fill="url(#fillChart)"/><path d="'+path+'" stroke="#56e3ad" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" fill="none"/><circle cx="'+x(vals.length-1)+'" cy="'+y(vals.at(-1))+'" r="3.5" fill="#a0f0ce"/></svg></div><div class="chartnote"><span>'+fmtTime(hist[0].time)+'</span><span>'+hist.length+' observations · latest '+fmtTime(hist.at(-1).time)+'</span></div></div></div>'
}
const palette=['#56e3ad','#6a9ef6','#c29af5','#e9b46e','#e48291','#6cc6cf','#6c7685'];
function allocation(s){let items=Object.entries(s.sector).sort((a,b)=>b[1]-a[1]);items.push(['Cash',state.cash]);let pos=0,stops=items.map(([name,v],i)=>{let start=pos;pos+=100*v/s.total;return palette[i%palette.length]+' '+start+'% '+pos+'%'});return '<div class="panel">'+panelHead('Asset allocation','Exposure by sector')+'<div class="allocation"><div class="donut" style="background:conic-gradient('+stops.join(',')+')"><div class="hole"><strong>'+s.rows.length+'</strong>Positions</div></div>'+items.map(([name,v],i)=>'<div class="allocation-row"><i style="background:'+palette[i%palette.length]+'"></i><span>'+name+'</span><b>'+pct(v/s.total)+'</b></div>').join('')+'</div></div>'}
function holdings(s,limit=99){return '<div class="scroll"><table><thead><tr><th>Asset</th><th>Shares</th><th>Avg cost</th><th>Last price</th><th>Market value</th><th>Unrealized P&L</th><th>Weight</th><th>Trade</th></tr></thead><tbody>'+s.rows.slice(0,limit).map(r=>'<tr><td><b>'+r.symbol+'</b><small>'+r.name+'</small></td><td>'+r.qty+'</td><td>'+money(r.cost/r.qty)+'</td><td>'+money(r.quote)+'</td><td>'+money(r.market)+'</td><td class="'+cls(r.pnl)+'">'+signed(r.pnl)+'<small class="'+cls(r.pnl)+'">'+signedPct(r.pnl/r.cost)+'</small></td><td>'+pct(r.weight)+'</td><td><button class="smallbtn" data-trade="'+r.symbol+'">Trade</button></td></tr>').join('')+'</tbody></table></div>'+(s.rows.length?'':'<div class="empty">No positions. Buy an asset to get started.</div>')}
function overview(s){return title('Portfolio overview','Track your simulated investments and market exposure.','<div class="eyebrow">SESSION '+String(state.tick).padStart(4,'0')+' · PAPER ACCOUNT</div>')+'<div class="grid kpis">'+kpi('Net liquidation value',money(s.total),signedPct((s.total-INITIAL)/INITIAL)+' lifetime return',cls(s.total-INITIAL))+kpi('Unrealized P&L',signed(s.unrealized),s.cost?signedPct(s.unrealized/s.cost)+' on open positions':'No open positions',cls(s.unrealized))+kpi('Realized P&L',signed(state.realized),'Closed position gains/losses',cls(state.realized))+kpi('Available cash',money(state.cash),pct(state.cash/s.total)+' of equity')+'</div><div class="grid main-grid">'+chart()+allocation(s)+'</div><div class="panel section">'+panelHead('Open positions',s.rows.length+' assets · '+money(s.market)+' market value','<button class="smallbtn" data-go="holdings">All holdings</button>')+holdings(s,5)+'<div class="table-bottom">Average-cost accounting · USD · Simulated prices</div></div>'}
function market(){return title('Market watch','Eight synthetic instruments · quotes update every 3 seconds.')+'<div class="grid marketgrid">'+assets.map(a=>{let p=state.quotes[a.symbol],r=(p-state.previous[a.symbol])/state.previous[a.symbol];return '<div class="panel market-card"><div class="symbol">'+a.symbol+'</div><p>'+a.name+' · '+a.sector+'</p><div class="price">'+money(p)+'</div><span class="'+cls(r)+'">'+signedPct(r)+' vs reference</span><button data-trade="'+a.symbol+'">Trade '+a.symbol+'</button></div>'}).join('')+'</div>'}
function reportFilters(){return {side:filter,symbol:query,fromSeq:reportFrom,toSeq:reportTo}}
function clearExecutionReport(){reportGeneration++;executionReport=null;executionReportBusy=false;executionReportError='';}
function reportPanel(){
 return '<div class="panel section">'+panelHead('Execution reporting','Across all matching fills, not only the loaded page')+'<div class="bodypad"><p>Uses current symbol/side filters. Optional sequence range applies only to report and full export.</p><div class="controls"><label>From sequence<input id="reportFrom" type="number" min="1" step="1" value="'+safe(reportFrom)+'" placeholder="Any"></label><label>To sequence<input id="reportTo" type="number" min="1" step="1" value="'+safe(reportTo)+'" placeholder="Any"></label></div><div class="controls"><button data-execution-report '+(executionReportBusy?'disabled':'')+'>'+(executionReportBusy?'Calculating…':'Calculate report')+'</button><button data-export-all>Export matching CSV</button></div><div id="executionReportResult" role="status">'+(executionReportError?'<p class="neg">'+safe(executionReportError)+'</p>':executionReport?executionReportHtml(executionReport):'<p>Calculate a report to see aggregate execution statistics.</p>')+'</div></div></div>';
}
async function loadExecutionReport(){
 if(executionReportBusy)return;
 const generation=++reportGeneration;executionReportBusy=true;executionReport=null;executionReportError='';render();
 try{const next=await api(executionPath('report',reportFilters()));if(generation===reportGeneration)executionReport=next;}
 catch(e){if(generation===reportGeneration)executionReportError=e.message;}
 finally{if(generation===reportGeneration){executionReportBusy=false;if(page==='transactions')render();}}
}
async function exportAllExecutions(button){
 button.disabled=true;
 try{
  const response=await fetch('/api'+executionPath('export',reportFilters()));
  if(!response.ok){const data=await response.json().catch(()=>({}));throw Error(data.error||'Export failed ('+response.status+')');}
  const url=URL.createObjectURL(await response.blob()),a=document.createElement('a');a.href=url;a.download='aperture-executions.csv';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);
 }catch(e){toast(e.message)}finally{button.disabled=false;}
}
function transactions(){let rows=ledgerRows;return title('Transaction history','An audit trail of every simulated execution.','<div class="controls"><button data-audit>Run reconciliation</button><button data-ledger-refresh>Refresh ledger</button><button data-export>Export loaded CSV</button></div>')+'<div id="auditResult"></div>'+reportPanel()+'<div class="panel"><div class="panel-head"><h2>Execution log · '+rows.length+'</h2><div class="controls"><select id="filter" aria-label="Filter transactions"><option value="all">All sides</option><option value="buy" '+(filter==='buy'?'selected':'')+'>Buys</option><option value="sell" '+(filter==='sell'?'selected':'')+'>Sells</option></select><select id="search" aria-label="Filter symbol"><option value="">All symbols</option>'+assets.map(a=>'<option value="'+a.symbol+'" '+(query===a.symbol?'selected':'')+'>'+a.symbol+'</option>').join('')+'</select></div></div><div class="scroll"><table><thead><tr><th>Execution time</th><th>Symbol</th><th>Side</th><th>Shares</th><th>Fill price</th><th>Notional</th><th>Realized P&L</th><th>Status</th></tr></thead><tbody>'+rows.map(t=>'<tr><td>'+fmtTime(t.time)+'</td><td>'+t.symbol+'</td><td><span class="pill '+(t.side==='sell'?'sell':'')+'">'+t.side.toUpperCase()+'</span></td><td>'+t.qty+'</td><td>'+money(t.price)+'</td><td>'+money(t.total)+'</td><td class="'+cls(t.realized)+'">'+(t.side==='sell'?signed(t.realized):'—')+'</td><td><span class="pill">FILLED</span></td></tr>').join('')+'</tbody></table></div>'+(ledgerError?'<div class="empty neg" role="alert">'+safe(ledgerError)+'</div>':rows.length?'':'<div class="empty">'+(ledgerPending?'Loading executions…':'No matching executions.')+'</div>')+'<div class="table-bottom"><button data-ledger-more '+(!ledgerCursor||ledgerPending?'disabled':'')+'>'+(ledgerPending?'Loading…':'Load older executions')+'</button> · '+rows.length+' loaded</div></div>'}
function scenarioPanel(s){
 const sectors=Object.keys(s.sector).sort();
 return '<div class="panel">'+panelHead('Scenario stress test','Server-calculated, hypothetical sector price shocks')+'<div class="bodypad"><label>Default price shock (%)<input id="scenarioDefault" type="number" min="-100" max="100" step="0.01" value="'+safe(scenarioDefault)+'"></label><p>Optional overrides for held sectors. Leave blank to use the default.</p><div class="grid">'+sectors.map(name=>'<label>'+safe(name)+' (%)<input type="number" min="-100" max="100" step="0.01" data-sector="'+safe(name)+'" placeholder="Default" value="'+safe(sectorOverrides[name]??'')+'"></label>').join('')+'</div><button class="primary" data-scenario '+(scenarioPending?'disabled':'')+'>'+(scenarioPending?'Calculating…':'Run stress scenario')+'</button><div id="scenarioOutput" role="status">'+(scenarioError?'<p class="neg">'+safe(scenarioError)+'</p>':scenarioResult?'<div class="kpi-value '+cls(scenarioResult.pnl)+'">'+signed(scenarioResult.pnl)+'</div><p>Equity before '+money(scenarioResult.equityBefore)+' · After '+money(scenarioResult.equityAfter)+'</p>'+Object.entries(scenarioResult.sectorPnl).map(([name,pnl])=>'<div class="riskline"><span>'+safe(name)+'</span><strong class="'+cls(pnl)+'">'+signed(pnl)+'</strong></div>').join('')+'<p style="margin-top:10px;font-size:13px">Snapshot at calculation time; rerun for current quotes.</p>':'<p>Run the scenario to see the result.</p>')+'</div><hr style="border:0;border-top:1px solid var(--line);margin:20px 0"><label>Feed volatility<select id="vol"><option value="0.5" '+(state.volatility===.5?'selected':'')+'>Low</option><option value="1" '+(state.volatility===1?'selected':'')+'>Normal</option><option value="3" '+(state.volatility===3?'selected':'')+'>High</option></select></label><p>Educational simulation only. Scenarios are not forecasts.</p></div></div>';
}
async function runScenario(){
 if(scenarioPending)return;
 const generation=++scenarioGeneration;
 scenarioPending=true;scenarioError='';scenarioResult=null;render();
 try{
  const sectors=Object.keys(stats(state).sector);
  const body=scenarioBody(scenarioDefault,Object.fromEntries(Object.entries(sectorOverrides).filter(([k])=>sectors.includes(k))));
  const result=await api('/risk/stress',{method:'POST',body:JSON.stringify(body)});
  if(generation===scenarioGeneration)scenarioResult=result;
 }catch(e){if(generation===scenarioGeneration)scenarioError=e.message}
 finally{if(generation===scenarioGeneration){scenarioPending=false;if(page==='risk'&&session)render()}}
}
function projectionPanel(){
 const count=state.returns.length;
 const r=projectionResult?.distribution;
 const results=r?'<div class="grid kpis">'+
  kpi('95% projected VaR',pct(r.var95),'Nonnegative downside fraction')+
  kpi('95% expected shortfall',pct(r.expectedShortfall95),'Mean of worst 5% of paths')+
  kpi('Loss frequency',pct(r.probabilityLoss),'Share of paths ending below starting equity')+
  kpi('Median return',signedPct(r.median),'Across all simulated paths')+'</div>'+
  '<div class="riskline"><span>5th percentile return</span><strong class="'+cls(r.p05)+'">'+signedPct(r.p05)+'</strong></div>'+
  '<div class="riskline"><span>95th percentile return</span><strong class="'+cls(r.p95)+'">'+signedPct(r.p95)+'</strong></div>'+
  '<p>Input equity '+money(projectionResult.equityCents)+' · tick '+projectionResult.asOfTick+' · '+r.observations+' observations · '+r.paths.toLocaleString()+' paths · '+r.horizonTicks+' ticks · seed '+r.seed+'</p>':'';
 const input=(key,label,min,max)=>'<label>'+label+'<input type="number" data-projection-input="'+key+'" min="'+min+'" max="'+max+'" step="1" value="'+safe(projectionSettings[key])+'"></label>';
 return '<div class="panel section">'+panelHead('Monte Carlo risk projection','Bootstrap observed synthetic tick returns with replacement')+
 '<div class="bodypad"><div class="grid">'+input('horizonTicks','Horizon (ticks)',1,30)+input('paths','Simulated paths',100,10000)+input('seed','Random seed',0,2147483647)+'</div>'+
 '<button class="primary" data-projection '+(projectionPending||count<20?'disabled':'')+'>'+(projectionPending?'Simulating…':'Run projection')+'</button>'+
 '<p>'+ (count<20?'Collecting observations: '+count+' / 20. Resume the feed to collect more.':'Available sample: '+count+' observations. A fixed seed reproduces the same result for an unchanged sample.')+'</p>'+
 '<div role="status">'+(projectionError?'<p class="neg">'+safe(projectionError)+'</p>':results)+'</div>'+
 '<p>Illustrative only: tick-time returns from changing historical holdings are resampled independently. This is not a forecast or a current-holdings risk estimate.</p></div></div>';
}
async function runProjection(){
 if(projectionPending||state.returns.length<20)return;
 const generation=++projectionGeneration;
 projectionPending=true;projectionError='';projectionResult=null;render();
 try{const result=await api(projectionPath(projectionSettings));if(generation===projectionGeneration)projectionResult=result;}
 catch(e){if(generation===projectionGeneration)projectionError=e.message;}
 finally{if(generation===projectionGeneration){projectionPending=false;if(page==='risk')render();}}
}
function risk(s){return title('Risk analytics','Measure concentration, observed variability and downside exposure.')+'<div class="grid kpis">'+kpi('Largest position',pct(s.concentration),s.rows[0]?.symbol||'No positions')+kpi('Maximum drawdown',pct(s.dd),'From equity history peak')+kpi('Tick volatility',pct(s.sd),state.returns.length+' simulated returns')+kpi('95% historical VaR',state.returns.length<20?'Collecting data':pct(s.var95),state.returns.length<20?'Requires 20 observations':'Per tick · empirical loss')+'</div><div class="grid main-grid">'+allocation(s)+scenarioPanel(s)+'</div>'+projectionPanel()+'<div class="panel">'+panelHead('Position concentration','Weight as a fraction of total account equity')+'<div class="bodypad">'+s.rows.map(r=>'<div class="riskline"><span>'+r.symbol+' · '+r.name+'</span><strong>'+pct(r.weight)+'</strong></div><div class="bar"><div style="width:'+100*r.weight+'%;background:'+(r.weight>.25?'#e9b46e':'#56e3ad')+'"></div></div>').join('')+'</div></div>'}
function guide(){return title('Engineering guide','A practical financial systems lab for your Summer 2027 internship preparation.')+'<div class="guide"><article class="panel bodypad"><div class="eyebrow">SYSTEM DESIGN</div><h2>Layered architecture</h2><pre>UI / dashboard\n       ↓ commands & queries\nPortfolio engine (pure functions)\n       ↓ validated state transition\nTransaction ledger + positions\n       ↓ snapshot\nRelational database (H2 / PostgreSQL)</pre><p>This is a local, single-user full-stack simulation. <code>app.js</code> renders the REST API; Spring Boot handles orders, quotes and persistent ledger state. <code>PortfolioMath.java</code> implements pure integer-cent accounting. No exchange connection or UBS data.</p></article><article class="panel bodypad"><div class="eyebrow">DOMAIN MODEL</div><h2>Money and position accounting</h2><ul><li>All money is stored in integer cents; shares are whole integers.</li><li>Market value = quantity × last price.</li><li>Unrealized P&L = market value − remaining cost basis.</li><li>On sale, average-cost basis is removed (rounded to cents), yielding realized P&L.</li><li>Net liquidation value = cash + market value.</li></ul></article><article class="panel bodypad"><h2>Execution and integrity</h2><pre>validate(order)\ncheck duplicate order ID\ncheck cash / held shares\nclone state\nupdate ledger + balances\ncommit snapshot</pre><p>A database primary key provides idempotency. Orders lock the account row; the ledger, positions and cash update in one ACID transaction. The server rejects insufficient cash, overselling and stale quotes. No shorts, margin, fees, dividends or settlement delays.</p></article><article class="panel bodypad"><h2>Risk and market data</h2><ul><li>Quotes are a correlated bounded random walk, not live prices.</li><li>Drawdown is the largest peak-to-trough equity loss within retained observations.</li><li>Volatility is sample standard deviation of tick returns (not daily or annual).</li><li>Stress loss = invested market value × hypothetical shock.</li><li>Watch concentration and cash weight. The simulator is educational, not a risk model for trading.</li></ul></article><article class="panel bodypad"><h2>Production evolution</h2><p>The app already implements a Spring Boot order API, SQL transactions and unique idempotency keys. Production extensions: stream quotes through Kafka, cache instrument snapshots, enforce RBAC, reconcile the ledger, and add structured logs, tracing and alerting. Use a transactional outbox for reliable events, and authenticated access with server-side authorization.</p></article><article class="panel bodypad"><h2>Practice like an engineer</h2><ul><li>Buy shares, then sell part of the position. Verify cost basis and P&L.</li><li>Try an oversized buy or sell; confirm the rejection does not alter balances.</li><li>Pause the feed and reconcile total equity against cash plus position values.</li><li>Export the ledger and calculate position quantities independently.</li><li>Increase volatility and compare concentration, drawdown and stress exposure.</li></ul></article></div>'}
function accounting(){
 const header=title('Cost basis & lots','Compare average-cost accounting to a read-only FIFO reconstruction.','<button data-accounting-refresh '+(accountingPending?'disabled':'')+'>'+(accountingPending?'Replaying…':'Refresh comparison')+'</button>');
 if(accountingError)return header+'<div class="panel bodypad neg" role="alert">'+safe(accountingError)+'</div>';
 if(!accountingResult)return header+'<div class="panel bodypad" role="status">'+(accountingPending?'Replaying execution ledger…':'Refresh to calculate both methods.')+'</div>';
 const c=accountingResult,a=c.accounting;
 const amount=n=>'<span class="'+cls(n)+'">'+signed(n)+'</span>';
 const summary='<div class="grid kpis">'+kpi('Marked equity',money(a.equity),'Identical across methods')+kpi('Lifetime P&L',signed(a.fifo.totalPnl),'Realized + unrealized',cls(a.fifo.totalPnl))+kpi('Average-cost realized',signed(a.averageCost.realized),'Authoritative ledger',cls(a.averageCost.realized))+kpi('FIFO realized',signed(a.fifo.realized),'Analytical reconstruction',cls(a.fifo.realized))+'</div>';
 const comparison='<div class="panel section">'+panelHead('Accounting comparison','Both policies must preserve cash and total P&L')+'<div class="scroll"><table><thead><tr><th>Metric</th><th>Average cost</th><th>FIFO</th><th>FIFO − average cost</th></tr></thead><tbody>'+
 [['Remaining basis','basis'],['Realized P&L','realized'],['Unrealized P&L','unrealized'],['Total P&L','totalPnl']].map(([label,key])=>'<tr><td>'+label+'</td><td>'+money(a.averageCost[key])+'</td><td>'+money(a.fifo[key])+'</td><td>'+amount(a.fifo[key]-a.averageCost[key])+'</td></tr>').join('')+'</tbody></table></div></div>';
 const breakdown='<div class="panel section">'+panelHead('Per-symbol attribution','Includes previously closed holdings')+'<div class="scroll"><table><thead><tr><th>Symbol</th><th>Shares</th><th>Mark value</th><th>Average basis</th><th>FIFO basis</th><th>Average realized</th><th>FIFO realized</th><th>FIFO lots</th></tr></thead><tbody>'+
 a.rows.map(row=>'<tr><td><b>'+safe(row.symbol)+'</b></td><td>'+row.quantity+'</td><td>'+money(row.marketValue)+'</td><td>'+money(row.averageCost.basis)+'</td><td>'+money(row.fifo.basis)+'</td><td>'+amount(row.averageCost.realized)+'</td><td>'+amount(row.fifo.realized)+'</td><td>'+row.openLotCount+'</td></tr>').join('')+'</tbody></table></div></div>';
 const lots='<div class="panel section">'+panelHead('Open FIFO lots','Oldest remaining acquisitions first; first 100 lots per symbol')+'<div class="scroll"><table><thead><tr><th>Symbol</th><th>Buy sequence</th><th>Remaining shares</th><th>Acquisition price</th><th>Remaining basis</th></tr></thead><tbody>'+
 a.rows.flatMap(row=>row.openLots.map(lot=>'<tr><td>'+safe(row.symbol)+'</td><td>'+lot.buySeq+'</td><td>'+lot.quantity+'</td><td>'+money(lot.price)+'</td><td>'+money(lot.quantity*lot.price)+'</td></tr>')).join('')+'</tbody></table></div>'+
 (a.rows.some(row=>row.openLotCount>row.openLots.length)?'<div class="table-bottom">Preview truncated for some symbols; aggregate basis includes all lots.</div>':'')+'</div>';
 return header+summary+'<div class="panel bodypad section" role="status"><h2 class="'+(c.balancesMatch?'pos':'neg')+'">'+(c.balancesMatch?'Replay balances match':'Replay balance mismatch')+'</h2><p>'+a.fillCount+' executions · snapshot tick '+c.asOfTick+' · ledger sequence '+c.asOfSeq+'</p><p>'+c.discrepancies.map(safe).join(' · ')+'</p><p>Snapshot only. Refresh after trades or quote changes. Average cost remains the execution policy; FIFO is a teaching comparison, not tax reporting.</p></div>'+comparison+breakdown+lots;
}
async function loadAccounting(){
 if(accountingPending)return;
 const generation=++accountingGeneration;
 accountingPending=true;accountingError='';accountingResult=null;
 if(page==='accounting')render();
 try{const result=await api('/accounting/comparison');if(generation===accountingGeneration)accountingResult=result;}
 catch(e){if(generation===accountingGeneration)accountingError=e.message;}
 finally{if(generation===accountingGeneration){accountingPending=false;if(page==='accounting')render();}}
}
function performance(){
 const header=title('Performance analytics','Server-calculated simulated tick statistics, rolling windows and diversification.','<button data-performance-refresh '+(performancePending?'disabled':'')+'>'+(performancePending?'Calculating…':'Refresh report')+'</button>');
 if(performanceError)return header+'<div class="panel bodypad neg" role="alert">'+safe(performanceError)+'</div>';
 if(!performanceResult)return header+'<div class="panel bodypad" role="status">'+(performancePending?'Calculating report…':'Refresh to calculate performance.')+'</div>';
 const p=performanceResult;
 return header+'<div class="panel bodypad"><b>Snapshot tick '+p.asOfTick+' · '+p.returns.observations+' returns · '+money(p.equityCents)+'</b><p>Tick statistics are unannualized. Historical holdings can change; this is a synthetic account history, not a current-holdings forecast. Refresh after new ticks or trades.</p></div>'+performanceHtml(p);
}
async function loadPerformance(){
 if(performancePending)return;
 const generation=++performanceGeneration;performancePending=true;performanceError='';performanceResult=null;
 if(page==='performance')render();
 try{const next=await api('/performance');if(generation===performanceGeneration)performanceResult=next;}
 catch(e){if(generation===performanceGeneration)performanceError=e.message;}
 finally{if(generation===performanceGeneration){performancePending=false;if(page==='performance')render();}}
}
function benchmark(){
 const header=title('Benchmark analytics','Matched simulated portfolio and SPY returns','<button data-benchmark-refresh '+(benchmarkPending?'disabled':'')+'>'+(benchmarkPending?'Calculating…':'Refresh benchmark')+'</button>');
 if(benchmarkError)return header+'<div class="panel bodypad neg" role="alert">'+safe(benchmarkError)+'</div>';
 if(!benchmarkResult)return header+'<div class="panel bodypad" role="status">'+(benchmarkPending?'Calculating benchmark…':'Refresh to compare matched returns.')+'</div>';
 const b=benchmarkResult;
 return header+'<div class="panel bodypad"><b>Snapshot tick '+b.asOfTick+' · '+b.metrics.observations+' paired observations</b><p>Only matched observations recorded after the benchmark migration are used. Returns and ratios are synthetic and unannualized; no real index data.</p></div>'+benchmarkHtml(b);
}
async function loadBenchmark(){
 if(benchmarkPending)return;
 const generation=++benchmarkGeneration;benchmarkPending=true;benchmarkResult=null;benchmarkError='';
 if(page==='benchmark')render();
 try{const next=await api('/benchmark');if(generation===benchmarkGeneration)benchmarkResult=next;}
 catch(e){if(generation===benchmarkGeneration)benchmarkError=e.message;}
 finally{if(generation===benchmarkGeneration){benchmarkPending=false;if(page==='benchmark')render();}}
}
function rebalance(){
 const fields=assets.map(a=>'<label>'+safe(a.symbol)+' target (%)<input data-allocation-symbol="'+safe(a.symbol)+'" inputmode="decimal" value="'+safe(allocationDraft[a.symbol]??'')+'" placeholder="0" '+(allocationPending?'disabled':'')+'></label>').join('');
 return title('Rebalance planner','Preview a hypothetical allocation at the current simulated marks.')+
 '<div class="panel section">'+panelHead('Target weights','Unspecified weights target zero; unallocated weight remains cash.')+'<div class="bodypad"><form id="allocationForm"><div class="grid">'+fields+'</div><button class="primary" type="submit" '+(allocationPending?'disabled':'')+'>'+(allocationPending?'Calculating…':'Preview allocation')+'</button></form><p>No orders will be placed. Whole-share rounding leaves additional cash.</p></div></div>'+
 '<div id="allocationResults" aria-live="polite">'+(allocationError?'<div class="panel bodypad neg" role="alert">'+safe(allocationError)+'</div>':allocationResult?'<p id="allocationFreshness">'+allocationFreshness(allocationResult,state)+'</p>'+rebalanceHtml(allocationResult):'')+'</div>';
}
function updateAllocationFreshness(){const n=$('#allocationFreshness');if(n&&allocationResult)n.textContent=allocationFreshness(allocationResult,state);}
async function loadAllocation(){
 if(allocationPending)return;
 const generation=++allocationGeneration;allocationPending=true;allocationResult=null;allocationError='';render();
 try{
  const request=allocationRequest(allocationDraft,assets.map(a=>a.symbol));
  const result=await api('/rebalance/preview',{method:'POST',body:JSON.stringify(request)});
  if(generation===allocationGeneration)allocationResult=result;
 }catch(e){if(generation===allocationGeneration)allocationError=e.message;}
 finally{if(generation===allocationGeneration){allocationPending=false;if(page==='rebalance')render();}}
}
function limits(){
 const disabled=limitPlacing||!canMutate()?'disabled':'';
 const options=assets.map(a=>'<option value="'+a.symbol+'" '+(limitDraft.symbol===a.symbol?'selected':'')+'>'+a.symbol+'</option>').join('');
 const form='<div class="panel section">'+panelHead('New conditional order','Evaluated on the next eligible active synthetic tick')+'<div class="bodypad"><form id="limitForm"><div class="grid"><label>Instrument<select data-limit-field="symbol" '+disabled+'>'+options+'</select></label><label>Side<select data-limit-field="side" '+disabled+'><option value="buy" '+(limitDraft.side==='buy'?'selected':'')+'>Buy</option><option value="sell" '+(limitDraft.side==='sell'?'selected':'')+'>Sell</option></select></label><label>Shares<input data-limit-field="quantity" type="number" min="1" max="100000" step="1" value="'+safe(limitDraft.quantity)+'" required '+disabled+'></label><label>Limit price (USD)<input data-limit-field="price" inputmode="decimal" value="'+safe(limitDraft.price)+'" placeholder="190.00" required '+disabled+'></label></div><button type="submit" class="primary" '+disabled+'>'+(!canMutate()?'Observer access · read only':limitPlacing?'Submitting…':'Place limit order')+'</button></form><p>Buy at or below your limit; sell at or above. No funds or shares are reserved. A triggered order may be rejected if balances have changed.</p></div></div>';
 const statuses=['all','OPEN','FILLED','CANCELLED','REJECTED'].map(s=>'<option value="'+s+'" '+(s===limitFilter?'selected':'')+'>'+s+'</option>').join('');
 return title('Limit orders','Persistent simulated conditional orders and lifecycle history','<div class="controls"><button data-limit-refresh>Refresh orders</button><button data-limit-audit '+(limitAuditPending?'disabled':'')+'>'+(limitAuditPending?'Reconciling…':'Audit order book')+'</button></div>')+form+(limitAuditError?'<div class="panel bodypad neg" role="alert">'+safe(limitAuditError)+'</div>':limitAuditResult?limitAuditHtml(limitAuditResult):'')+
 '<div class="panel section">'+panelHead('Conditional order book','Refresh to see newly triggered orders','<select id="limitFilter" aria-label="Limit order status">'+statuses+'</select>')+
 (limitError?'<div class="bodypad neg" role="alert">'+safe(limitError)+'</div>':'')+limitTable(limitRows,canMutate())+'<div class="table-bottom"><button data-limit-more '+(!limitCursor||limitLoading?'disabled':'')+'>'+(limitLoading?'Loading…':'Load older orders')+'</button></div></div>';
}
async function loadLimitAudit(){
 if(limitAuditPending)return;
 const generation=++limitAuditGeneration;limitAuditPending=true;limitAuditError='';limitAuditResult=null;render();
 try{const r=await api('/limit-orders/audit');if(generation===limitAuditGeneration)limitAuditResult=r;}
 catch(e){if(generation===limitAuditGeneration)limitAuditError=e.message;}
 finally{if(generation===limitAuditGeneration){limitAuditPending=false;if(page==='limits')render();}}
}
async function loadLimitPage(reset=false){
 if(limitLoading&&!reset)return;
 const generation=++limitGeneration;
 if(reset){limitRows=[];limitCursor=null;limitAuditGeneration++;limitAuditResult=null;limitAuditPending=false;limitAuditError='';}limitLoading=true;limitError='';if(page==='limits')render();
 try{const next=await api(limitPagePath({status:limitFilter,before:limitCursor}));
  if(generation===limitGeneration){limitRows=reset?next.items:[...limitRows,...next.items];limitCursor=next.nextBeforeSeq;}}
 catch(e){if(generation===limitGeneration)limitError=e.message;}
 finally{if(generation===limitGeneration){limitLoading=false;if(page==='limits')render();}}
}
async function placeLimitOrder(){
 if(!canMutate()){toast('Owner access required');return}
 if(limitPlacing||busy)return;
 limitPlacing=true;limitId=limitId||crypto.randomUUID();render();
 try{
  const order=await api('/limit-orders',{method:'POST',body:JSON.stringify(limitRequest(limitId,limitDraft))});
  toast('Limit order '+order.status.toLowerCase());limitId=null;limitDraft.price='';loadLimitPage(true);
 }catch(e){toast(e.message+' · unchanged retry retains the request ID');}
 finally{limitPlacing=false;if(page==='limits')render();}
}
async function cancelLimitOrder(id,button){
 if(!canMutate()){toast('Owner access required');return}
 button.disabled=true;
 try{await api('/limit-orders/'+encodeURIComponent(id)+'/cancel',{method:'POST'});toast('Limit order cancelled');loadLimitPage(true);}
 catch(e){toast(e.message)}finally{button.disabled=false;}
}
function operations(){
 return title('Operations','Read-only reconciliation and service diagnostics.','<button data-operations-refresh '+(operationsPending?'disabled':'')+'>Refresh status</button>')+
 '<div id="operationsResult" aria-live="polite">'+operationsResultHtml()+'</div>'+
 '<div class="panel bodypad"><h2>Inspect service metrics</h2><p>Use the local Actuator endpoints to examine availability and reconciliation timing.</p><div class="controls">'+(session?.canInspectActuator?'<a href="/actuator/health" target="_blank" rel="noopener noreferrer">Health</a><a href="/actuator/metrics" target="_blank" rel="noopener noreferrer">Metrics</a>':'')+'<button data-go="transactions">Ledger reconciliation</button><button data-go="limits">Order book audit</button></div></div>';
}
function operationsResultHtml(){
 if(operationsError)return '<div class="panel bodypad neg" role="alert">'+safe(operationsError)+'</div>';
 if(!operationsResult)return '<div class="panel bodypad" role="status">'+(operationsPending?'Loading status…':'No observation loaded.')+'</div>';
 return operationsHtml(operationsResult);
}
function updateOperations(){
 const node=$('#operationsResult'),button=$('[data-operations-refresh]');
 if(node)node.innerHTML=operationsResultHtml();
 if(button){button.disabled=operationsPending;button.textContent=operationsPending?'Refreshing…':'Refresh status';}
}
async function loadOperations(){
 if(operationsPending)return;
 const generation=++operationsGeneration;
 operationsPending=true;operationsError='';updateOperations();
 try{const result=await api('/operations/reconciliation');if(generation===operationsGeneration)operationsResult=result;}
 catch(e){if(generation===operationsGeneration){operationsResult=null;operationsError=e.message;}}
 finally{if(generation===operationsGeneration){operationsPending=false;if(page==='operations')updateOperations();}}
}
async function loadConsumer(advance=false){
 if(!session||consumerPending||advance&&!canMutate())return;
 const generation=++consumerGeneration;consumerPending=true;consumerError="";
 if(page==='events')render();
 try{
  if(advance)await api('/events/projection/advance?limit=100',{method:'POST'});
  const {status,audit,worker}=await api('/events/projection/inspection');
  if(generation===consumerGeneration&&session){consumerState=status;consumerAudit=audit;consumerWorker=worker;}
 }catch(e){if(generation===consumerGeneration){consumerError=e.message;consumerState=null;consumerAudit=null;consumerWorker=null;}}
 finally{if(generation===consumerGeneration){consumerPending=false;if(page==='events'&&session)render();}}
}
function eventsPage(){
 return title('Event journal','Durable local trading events. Not a broker, market feed, or external delivery confirmation.',
  '<button data-events-refresh '+(journalPending?'disabled':'')+'>Refresh events</button>')+
  '<div class="panel section"><div class="panel-head"><div><h2>Recorded events</h2><p>Newest first · prices are integer cents · reset starts a new ledger.</p></div>'+
  '<label>Event type <select id="eventType" '+(journalPending?'disabled':'')+'>'+eventTypeOptions(journalType)+'</select></label></div>'+
  '<div id="eventResult" aria-live="polite">'+eventResultHtml()+'</div></div>'+
  (consumerError?'<div class="panel bodypad neg" role="alert">'+safe(consumerError)+'</div>':'')+
  projectionHtml(consumerState,consumerAudit,canMutate(),consumerPending,consumerWorker);
}
function eventResultHtml(){
 if(journalError)return '<div class="bodypad neg" role="alert">'+safe(journalError)+'</div>';
 return '<div class="scroll"><table><thead><tr><th>Event ID</th><th>Type</th><th>Request</th><th>Instrument</th><th>Side</th><th>Quantity</th><th>Price cents</th><th>Ledger seq</th><th>Order seq</th><th>Reason</th><th>UTC</th></tr></thead><tbody>'+
  eventRows(journalRows)+'</tbody></table></div><div class="table-bottom">'+
  (journalPending?'Loading…':journalRows.length+' event(s) loaded')+' <button data-events-more '+(journalPending||journalCursor===null?'disabled':'')+'>Load older</button></div>';
}
async function loadEvents(reset=true){
 if(!session||journalPending||(!reset&&journalCursor===null))return;
 const generation=++journalGeneration;
 journalPending=true;journalError='';
 if(reset){journalRows=[];journalCursor=null;}
 if(page==='events')render();
 try{
  const result=await api(eventPath({beforeId:reset?null:journalCursor,type:journalType}));
  if(generation!==journalGeneration||!session)return;
  journalRows=[...journalRows,...result.items];journalCursor=result.nextBeforeId;
 }catch(e){if(generation===journalGeneration)journalError=e.message;}
 finally{if(generation===journalGeneration){journalPending=false;if(page==='events'&&session)render();}}
}
function render(){if(!session||!state)return;ticker();let s=stats(state);$('#crumb').textContent=titles[page];$$('[data-page]').forEach(b=>b.classList.toggle('active',b.dataset.page===page));$('#content').innerHTML=page==='overview'?overview(s):page==='holdings'?title('Holdings','Your open positions, average cost and unrealized returns.')+'<div class="grid kpis">'+kpi('Invested market value',money(s.market),s.rows.length+' open positions')+kpi('Cost basis',money(s.cost),'Remaining acquisition cost')+kpi('Unrealized P&L',signed(s.unrealized),'At current quotes',cls(s.unrealized))+kpi('Cash',money(state.cash),'Available for simulated orders')+'</div><div class="panel">'+panelHead('Positions')+holdings(s)+'</div>':page==='market'?market():page==='transactions'?transactions():page==='limits'?limits():page==='accounting'?accounting():page==='performance'?performance():page==='benchmark'?benchmark():page==='rebalance'?rebalance():page==='risk'?risk(s):page==='operations'?operations():page==='events'?eventsPage():guide();syncAccessControls();if($('#tradeDialog').open)orderSummary();}
async function loadLedger(reset=false){
 if(ledgerPending&&!reset)return;
 const token=++ledgerRequest;
 if(reset){ledgerRows=[];ledgerCursor=null;clearExecutionReport();}
 ledgerPending=true;ledgerError='';if(page==='transactions')render();
 try{
  const result=await api(ledgerPath({side:filter,symbol:query,beforeSeq:ledgerCursor}));
  if(token!==ledgerRequest)return;
  ledgerRows=reset?result.items:[...ledgerRows,...result.items];
  ledgerCursor=result.nextBeforeSeq;
 }catch(error){if(token===ledgerRequest)ledgerError=error.message}
 finally{if(token===ledgerRequest){ledgerPending=false;if(page==='transactions')render()}}
}
function go(p){if(!session)return;page=p;render();if(page==='transactions')loadLedger(true);if(page==='limits')loadLimitPage(true);if(page==='accounting')loadAccounting();if(page==='performance')loadPerformance();if(page==='benchmark')loadBenchmark();if(page==='operations')loadOperations();if(page==='events'){loadEvents(true);loadConsumer();}window.scrollTo({top:0,behavior:'instant'})}
function orderDraft(){return {symbol:$('#symbol').value,side,quantity:Number($('#qty').value)}}
function clearReview(){reviewGeneration++;orderReview=null;reviewPending=false;reviewError='';}
function orderSummary(){
 if(!state)return;
 const draft=orderDraft(),price=state.quotes[draft.symbol],held=state.positions[draft.symbol]?.qty||0;
 const qty=draft.quantity,maximum=estimatedMaximum({cash:state.cash,held,price,side});
 const status=previewStatus(orderReview,draft,state);
 displayedPrice=status!=='missing'&&orderReview.result.eligible?orderReview.result.quoteCents:price;
 $('#orderSummary').innerHTML='Market price: <strong>'+money(price)+'</strong><br>Est. notional: <strong>'+(validOrderQuantity(qty)?money(qty*price):'—')+'</strong><br>Available cash: '+money(state.cash)+'<br>Shares held: '+held+'<br>Estimated maximum: '+maximum+' shares';
 $('#maxTrade').disabled=busy||maximum<1;
 $('#previewTrade').disabled=busy||reviewPending||!validOrderQuantity(qty);
 $('#previewTrade').textContent=reviewPending?'Reviewing…':'Review impact';
 const node=$('#previewResult');
 if(reviewError){node.textContent=reviewError;return;}
 if(status==='missing'){node.textContent=reviewPending?'Calculating server preview…':'Optional server review: projected cash, position and realized P&L.';return;}
 const r=orderReview.result;
 const warning=status==='stale'?'<p class="neg">Review is stale. Refresh impact for current balances and quote. Execution still revalidates.</p>':'';
 if(!r.eligible){node.innerHTML=warning+'<p class="neg">'+safe(r.reason)+'</p><p>Reviewed maximum: '+r.maximumQuantity+' shares</p>';return;}
 const i=r.impact;
 const labels={POSITION_OVER_25_PERCENT:'Position above 25% of equity',SECTOR_OVER_50_PERCENT:'Sector above 50% of equity',CASH_UNDER_5_PERCENT:'Cash below 5% of equity'};
 node.innerHTML=warning+'<b>Reviewed quote: '+money(r.quoteCents)+'</b><br>Cash after: '+money(i.cashAfter)+'<br>Shares after: '+i.quantityAfter+'<br>Remaining basis: '+money(i.basisAfter)+'<br>Realized P&L: '+signed(i.realizedPnl)+'<br>Position weight: '+pct(i.positionWeightAfter)+' · Sector: '+pct(i.sectorWeightAfter)+'<br>Cash weight: '+pct(i.cashWeightAfter)+(i.warnings.length?'<p>Illustrative warnings: '+i.warnings.map(w=>safe(labels[w]||w)).join(' · ')+'</p>':'')+'<small>Snapshot tick '+orderReview.asOfTick+' · no order submitted</small>';
}
async function reviewOrder(){
 if(busy||reviewPending||!state)return;
 const draft=orderDraft(),generation=++reviewGeneration;
 reviewPending=true;reviewError='';orderReview=null;orderSummary();
 try{const result=await api(previewPath(draft));if(generation===reviewGeneration&&$('#tradeDialog').open)orderReview=result;}
 catch(e){if(generation===reviewGeneration)reviewError=e.message;}
 finally{if(generation===reviewGeneration){reviewPending=false;if($('#tradeDialog').open)orderSummary();}}
}
function setSide(s){if(busy)return;if(side!==s){clearAttempt();orderId=crypto.randomUUID();clearReview();}side=s;$$('[data-side]').forEach(b=>b.classList.toggle('selected',b.dataset.side===s));$('#submitTrade').textContent='Execute simulated '+s;$('#orderError').textContent='';orderSummary()}
function openTrade(symbol='AAPL'){if(busy)return;if(!canMutate()){toast('Owner access required');return}if(!state){toast('Waiting for backend');return;}clearAttempt();orderId=crypto.randomUUID();clearReview();$('#symbol').innerHTML=assets.map(a=>'<option value="'+a.symbol+'">'+a.symbol+' — '+a.name+'</option>').join('');$('#symbol').value=symbol;$('#qty').value=1;setSide('buy');$('#tradeDialog').showModal();orderSummary()}
$('#newTrade').onclick=()=>openTrade();$('#closeTrade').onclick=()=>$('#tradeDialog').close();
function clearAttempt(){lastAttempt=null;$('#lookupTrade').hidden=true;}
function editDraft(){if(busy)return;clearAttempt();orderId=crypto.randomUUID();clearReview();$('#orderError').textContent='';orderSummary()}
$('#symbol').onchange=editDraft;$('#qty').oninput=editDraft;
$('#previewTrade').onclick=reviewOrder;
$('#maxTrade').onclick=()=>{if(!state||busy)return;const d=orderDraft(),max=estimatedMaximum({cash:state.cash,held:state.positions[d.symbol]?.qty||0,price:state.quotes[d.symbol],side});if(max>0){$('#qty').value=max;editDraft();}};
$('#tradeDialog').addEventListener('close',clearReview);
$('#tradeDialog').addEventListener('cancel',e=>{if(busy)e.preventDefault();});
function lockTicket(locked){
 for(const node of $$('#symbol,#qty,#closeTrade,#submitTrade,#lookupTrade,[data-side]'))node.disabled=locked;
}
$('#lookupTrade').onclick=async()=>{
 if(busy||!lastAttempt||!session)return;
 const attempt=lastAttempt;
 busy=true;lockTicket(true);
 try{
  const fill=verifiedExecution(await api(executionLookupPath(attempt.id)),attempt);
  if(lastAttempt!==attempt||!session)return;
  clearAttempt();$('#tradeDialog').close();
  toast('Confirmed existing '+fill.side+' '+fill.qty+' '+fill.symbol+' at '+money(fill.price));
  try{apply(await api(compactPortfolio));render();}catch{}
 }catch(error){
  if(lastAttempt===attempt&&session)$('#orderError').textContent=error.status===404
    ?'No execution found in the current ledger. This does not cancel an in-flight request. Request ID: '+attempt.id
    :error.message+' · Request ID: '+attempt.id;
 }finally{busy=false;lockTicket(false);if($('#tradeDialog').open)orderSummary();}
};
$('#tradeForm').onsubmit=async e=>{e.preventDefault();if(!canMutate()){toast('Owner access required');return}if(busy)return;busy=true;revision++;snapshotStream.stop();lockTicket(true);$('#orderError').textContent='';
 const attempt={symbol:$('#symbol').value,qty:Number($('#qty').value),side,id:orderId,expectedPrice:displayedPrice};
 lastAttempt=attempt;
 try{const fill=verifiedExecution(await api('/orders',{method:'POST',body:JSON.stringify(attempt)}),attempt);const confirmation=fill.side.toUpperCase()+' '+fill.qty+' '+fill.symbol+' filled at '+money(fill.price);
 clearAttempt();$('#tradeDialog').close();toast(confirmation);
 try{apply(await api(compactPortfolio));render();if(page==='transactions')loadLedger(true);}
 catch{toast(confirmation+' · portfolio refresh pending');}}
 catch(e){if(!session)return;$('#orderError').textContent=e.message+' · Request ID: '+attempt.id+' — check execution before submitting a new ticket.';$('#lookupTrade').hidden=false;clearReview();try{apply(await api(compactPortfolio));orderSummary()}catch{}}
 finally{busy=false;lockTicket(false);if($('#tradeDialog').open)orderSummary();if(session)snapshotStream.start()}};
$('#pause').onclick=()=>{if(state&&canMutate())command('/feed?includeTransactions=false',{method:'PUT',body:JSON.stringify({running:!running})})};
$('#reset').onclick=()=>{if(state&&canMutate()&&confirm('Reset all demo orders and holdings?'))command('/reset?includeTransactions=false',{method:'POST',headers:{'X-Confirm-Reset':'RESET-DEMO'}})};
document.addEventListener('click',async e=>{let b=e.target.closest('button');if(!b)return;if(b.hasAttribute('data-session-retry')){initializeSession();return}if(b.dataset.page)go(b.dataset.page);if(b.dataset.go)go(b.dataset.go);if(b.dataset.trade)openTrade(b.dataset.trade);if(b.dataset.side)setSide(b.dataset.side);if(b.dataset.range){range=Number(b.dataset.range);render()}if(b.hasAttribute('data-audit')){b.disabled=true;try{const a=await api('/audit');const node=$('#auditResult');if(node)node.innerHTML='<div class="panel bodypad section"><h2 class="'+(a.reconciled?'pos':'neg')+'">'+(a.reconciled?'Ledger reconciled':'Reconciliation discrepancies')+'</h2><p>'+a.fillCount+' fills replayed · Ledger cash '+money(a.ledgerCash)+' · Stored cash '+money(a.storedCash)+'</p><p>'+a.discrepancies.map(safe).join(' · ')+'</p></div>'}catch(e){toast(e.message)}finally{b.disabled=false}}if(b.hasAttribute('data-limit-audit'))loadLimitAudit();if(b.hasAttribute('data-limit-refresh'))loadLimitPage(true);if(b.hasAttribute('data-limit-more'))loadLimitPage(false);if(b.dataset.limitCancel)cancelLimitOrder(b.dataset.limitCancel,b);if(b.hasAttribute('data-operations-refresh'))loadOperations();if(b.hasAttribute('data-events-refresh'))loadEvents(true);if(b.hasAttribute('data-project-refresh'))loadConsumer();if(b.hasAttribute('data-project-advance'))loadConsumer(true);if(b.hasAttribute('data-events-more'))loadEvents(false);if(b.hasAttribute('data-benchmark-refresh'))loadBenchmark();if(b.hasAttribute('data-performance-refresh'))loadPerformance();if(b.hasAttribute('data-accounting-refresh'))loadAccounting();if(b.hasAttribute('data-scenario'))runScenario();if(b.hasAttribute('data-projection'))runProjection();if(b.hasAttribute('data-ledger-refresh'))loadLedger(true);if(b.hasAttribute('data-ledger-more'))loadLedger(false);if(b.hasAttribute('data-execution-report'))loadExecutionReport();if(b.hasAttribute('data-export-all'))exportAllExecutions(b);if(b.hasAttribute('data-export')){let url=URL.createObjectURL(new Blob([ledgerCsv(ledgerRows)],{type:'text/csv'})),a=document.createElement('a');a.href=url;a.download='aperture-transactions.csv';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)}});
document.addEventListener('submit',e=>{if(e.target.id==='limitForm'){e.preventDefault();placeLimitOrder()}if(e.target.id==='allocationForm'){e.preventDefault();loadAllocation()}});
document.addEventListener('change',e=>{if(e.target.id==='limitFilter'){limitFilter=e.target.value;loadLimitPage(true)}if(e.target.dataset.limitField){limitDraft[e.target.dataset.limitField]=e.target.value;limitId=null;}if(e.target.id==='filter'){filter=e.target.value;loadLedger(true)}if(e.target.id==='search'){query=e.target.value;loadLedger(true)}if(e.target.id==='vol'){command('/feed',{method:'PUT',body:JSON.stringify({volatility:Number(e.target.value)})})}});
document.addEventListener('input',e=>{if(e.target.dataset.allocationSymbol){allocationDraft[e.target.dataset.allocationSymbol]=e.target.value;allocationResult=null;allocationError='';allocationGeneration++;const results=$('#allocationResults');if(results)results.textContent='Targets changed; calculate a new preview.';}if(e.target.dataset.limitField){limitDraft[e.target.dataset.limitField]=e.target.value;limitId=null;}if(e.target.id==='reportFrom'||e.target.id==='reportTo'){if(e.target.id==='reportFrom')reportFrom=e.target.value;else reportTo=e.target.value;clearExecutionReport();const node=$('#executionReportResult');if(node)node.textContent='Range changed; calculate a new report.';const button=$('[data-execution-report]');if(button){button.disabled=false;button.textContent='Calculate report';}}if(e.target.dataset.projectionInput)projectionSettings[e.target.dataset.projectionInput]=e.target.value;if(e.target.id==='scenarioDefault')scenarioDefault=e.target.value;if(e.target.dataset.sector)sectorOverrides[e.target.dataset.sector]=e.target.value;});
setInterval(()=>{if(session&&!snapshotStream.fresh())refresh()},2500);
setInterval(()=>{if(session&&page==='operations'&&!document.hidden&&!busy)loadOperations()},15000);
window.addEventListener('pagehide',()=>snapshotStream.stop());
window.addEventListener('pageshow',event=>{if(event.persisted)initializeSession()});
initializeSession();

document.addEventListener('change',e=>{if(e.target.id==='eventType'){journalType=e.target.value;loadEvents(true);}});
