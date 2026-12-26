// One active connection; an error, invalid message or stale stream re-enables REST polling.
export function createSnapshotTransport({onSnapshot,createSource=()=>new EventSource('/api/stream'),clock=()=>Date.now(),staleMs=7500}){
 let source=null,last=null;
 function stop(){
  const previous=source;source=null;last=null;
  if(previous)previous.close();
 }
 function start(){
  stop();
  let next;
  try{next=createSource();}catch{return;}
  source=next;
  next.addEventListener('snapshot',event=>{
   if(source!==next)return;
   try{
    const data=JSON.parse(event.data);
    if(!data||!Number.isSafeInteger(data.tick)||!Number.isSafeInteger(data.seq)||!Number.isSafeInteger(data.cash)||
       !data.quotes||!data.previous||!data.positions||!Array.isArray(data.history)||!Array.isArray(data.returns))
      throw Error('Invalid snapshot');
    if(onSnapshot(data)!==false)last=clock();
   }catch{last=null;}
  });
  next.addEventListener('error',()=>{if(source===next)last=null;});
 }
 return {start,stop,fresh:()=>last!==null&&clock()-last<staleMs};
}
