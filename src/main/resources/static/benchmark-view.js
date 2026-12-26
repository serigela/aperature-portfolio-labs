import {ratioText,percentText} from './performance-view.js';
const row=(label,value)=>'<div class="riskline"><span>'+label+'</span><strong>'+value+'</strong></div>';
export function benchmarkChart(points){
 if(points.length<2)return '<p>Waiting for matched benchmark observations.</p>';
 const values=points.flatMap(p=>[p.portfolioIndex,p.benchmarkIndex]);
 if(values.some(v=>!Number.isFinite(v)))return '<p>Chart unavailable for invalid observations.</p>';
 const low=Math.min(...values),high=Math.max(...values),pad=Math.max((high-low)*.12,.5);
 const min=low-pad,max=high+pad,W=620,H=195;
 const x=i=>10+(W-72)*i/(points.length-1),y=v=>12+(max-v)/(max-min)*(H-35);
 const line=key=>points.map((p,i)=>(i?'L':'M')+x(i).toFixed(2)+' '+y(p[key]).toFixed(2)).join(' ');
 const grid=Array.from({length:4},(_,i)=>{const value=max-(max-min)*i/3,yy=y(value);
  return '<line x1="10" y1="'+yy.toFixed(2)+'" x2="'+(W-60)+'" y2="'+yy.toFixed(2)+'" stroke="#2b3138" stroke-dasharray="4 4"/><text x="'+(W-54)+'" y="'+(yy+4).toFixed(2)+'" fill="#8c96a5" font-size="10">'+value.toFixed(1)+'</text>';
 }).join('');
 return '<div class="controls"><span style="color:#56e3ad">● Portfolio</span><span style="color:#9aafff">● Synthetic SPY</span></div><div class="chart-wrap"><svg viewBox="0 0 '+W+' '+H+'" role="img" aria-label="Normalized portfolio and synthetic SPY benchmark">'+grid+
 '<path d="'+line('portfolioIndex')+'" fill="none" stroke="#56e3ad" stroke-width="2.5"/><path d="'+line('benchmarkIndex')+'" fill="none" stroke="#9aafff" stroke-width="2.5"/></svg></div><p>Tick '+Number(points[0].tick)+' to '+Number(points.at(-1).tick)+' · both start at 100</p>';
}
export function benchmarkHtml(report){
 const m=report.metrics;
 return '<div class="panel section"><div class="panel-head"><h2>Matched-period growth</h2></div><div class="bodypad">'+benchmarkChart(report.points)+'</div></div>'+
 '<div class="panel section"><div class="panel-head"><h2>Benchmark-relative metrics</h2></div><div class="bodypad">'+
 row('Portfolio compounded return',percentText(m.portfolioCumulative))+row('Synthetic SPY compounded return',percentText(m.benchmarkCumulative))+
 row('Excess return',percentText(m.excessReturn))+row('Relative wealth return',percentText(m.relativeWealthReturn))+
 row('Mean active tick return',percentText(m.meanActiveReturn))+row('Tracking error per tick',percentText(m.trackingError))+
 row('Information ratio',ratioText(m.informationRatio))+row('Beta',ratioText(m.beta))+row('Correlation',ratioText(m.correlation))+
 row('Alpha per tick · zero risk-free',percentText(m.alpha))+'</div></div>';
}
