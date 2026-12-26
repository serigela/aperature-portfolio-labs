package com.aperture.domain;

import java.util.*;
import com.aperture.domain.LimitOrder.Status;
import com.aperture.domain.PortfolioMath.Side;

/** Cross-check each durable conditional order against the immutable executed fill ledger. */
public final class LimitOrderAudit {
    private LimitOrderAudit(){}
    public record Fill(String id,long seq,String symbol,Side side,long quantity,long price){}
    public record Result(boolean reconciled,long orders,long open,long filled,long cancelled,long rejected,long mismatchCount,List<String> discrepancies){}
    public static Result reconcile(List<LimitOrder.View> orders,List<Fill> fills){
        var byId=new HashMap<String,Fill>();for(var f:fills)byId.put(f.id(),f);
        long open=0,filled=0,cancelled=0,rejected=0,mismatch=0;
        var issues=new ArrayList<String>();
        for(var o:orders){
            switch(o.status()){case OPEN->open++;case FILLED->filled++;case CANCELLED->cancelled++;case REJECTED->rejected++;}
            Fill f=byId.remove(o.id());String issue=null;
            if(o.status()==Status.FILLED){
                if(f==null||o.fillSeq()==null||o.fillSeq()!=f.seq()||!o.symbol().equals(f.symbol())||o.side()!=f.side()||o.quantity()!=f.quantity()||
                    !LimitOrder.marketable(o.side(),f.price(),o.limitPrice()))issue="Filled order does not match ledger or limit";
            }else if(f!=null||o.fillSeq()!=null)issue="Nonfilled order has execution";
            if(issue!=null){mismatch++;if(issues.size()<100)issues.add(o.id()+": "+issue);}
        }
        for(var id:byId.keySet()){mismatch++;if(issues.size()<100)issues.add(id+": execution does not have order");}
        return new Result(mismatch==0,orders.size(),open,filled,cancelled,rejected,mismatch,List.copyOf(issues));
    }
}
