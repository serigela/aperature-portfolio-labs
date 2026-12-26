export const MAX_ORDER_QUANTITY=100000;
export function validOrderQuantity(qty){
 return Number.isSafeInteger(qty)&&qty>=1&&qty<=MAX_ORDER_QUANTITY;
}
export function previewPath({symbol,side,quantity}){
 if(!symbol||!['buy','sell'].includes(side)||!validOrderQuantity(quantity))throw Error('Enter a valid whole-share quantity (1–100000)');
 return '/orders/preview?'+new URLSearchParams({symbol,side,qty:String(quantity)}).toString();
}
export function estimatedMaximum({cash,held,price,side}){
 if(![cash,held,price].every(Number.isSafeInteger)||cash<0||held<0||price<=0||!['buy','sell'].includes(side))return 0;
 return Math.min(MAX_ORDER_QUANTITY,side==='buy'?Math.floor(cash/price):held);
}
export function previewStatus(p,draft,state){
 if(!p||p.symbol!==draft.symbol||p.side!==draft.side||p.quantity!==draft.quantity)return 'missing';
 if(p.asOfSeq!==state.seq||p.asOfTick!==state.tick||p.result.quoteCents!==state.quotes[draft.symbol])return 'stale';
 return p.result.eligible?'eligible':'rejected';
}
