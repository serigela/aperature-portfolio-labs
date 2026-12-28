package com.aperture.domain;

/** Bounded, consistent snapshot of both reconciliation checks. Null means not checked. */
public record ReconciliationCheck(long asOfTick,long asOfSeq,Outcome outcome,
                                  Long fillCount,Long orderCount,Boolean ledgerReconciled,Boolean ordersReconciled) {
    public static final int MAX_FILLS=25_000;
    public enum Outcome { PASS,MISMATCH,CAPACITY }
    public static ReconciliationCheck capacity(long tick,long seq){
        return new ReconciliationCheck(tick,seq,Outcome.CAPACITY,null,null,null,null);
    }
    public static ReconciliationCheck examined(long tick,long seq,long fills,long orders,boolean ledgerOk,boolean ordersOk){
        return new ReconciliationCheck(tick,seq,ledgerOk&&ordersOk?Outcome.PASS:Outcome.MISMATCH,
            fills,orders,ledgerOk,ordersOk);
    }
}
