/** Convert decimal percentages to integer bps without floating-point rounding. */
export function allocationRequest(draft,symbols){
 const weights={};let total=0;
 for(const [symbol,raw] of Object.entries(draft)){
  if(!symbols.includes(symbol))throw Error('Unknown allocation symbol');
  const text=String(raw).trim();
  if(!text)continue;
  if(!/^\d{1,3}(\.\d{1,2})?$/.test(text))throw Error('Use percentages with up to two decimal places');
  const [whole,decimal='']=text.split('.');
  const bps=Number(whole)*100+Number(decimal.padEnd(2,'0'));
  if(bps>10000)throw Error('Each target must be between 0% and 100%');
  total+=bps;weights[symbol]=bps;
 }
 if(total>10000)throw Error('Asset targets must not exceed 100%');
 return {weights};
}
export function allocationFreshness(plan,state){
 if(!plan||!state)return 'No current snapshot available.';
 return plan.tick===state.tick&&plan.seq===state.seq?'Preview matches latest observed snapshot.':'Historical preview: portfolio or marks changed. Recalculate to use current values.';
}
