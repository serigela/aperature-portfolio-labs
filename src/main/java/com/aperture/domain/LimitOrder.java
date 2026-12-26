package com.aperture.domain;

import com.aperture.domain.PortfolioMath.Side;

/** A whole-share conditional order; funds are checked at execution, not reserved. */
public final class LimitOrder {
    public static final int MAX_OPEN=200, MAX_RETAINED=25_000;
    public static final long MAX_LIMIT_PRICE=1_000_000_000_000L;
    private LimitOrder(){}
    public enum Status { OPEN,FILLED,CANCELLED,REJECTED }
    public record Request(String id,String symbol,Side side,long quantity,long limitPrice){
        public Request {
            if(id==null||!id.matches("[A-Za-z0-9_-]{1,80}")||side==null||
                Instrument.UNIVERSE.stream().noneMatch(i->i.symbol().equals(symbol))||
                !OrderConstraints.validQuantity(quantity)||limitPrice<1||limitPrice>MAX_LIMIT_PRICE)
                throw new IllegalArgumentException("Invalid limit order request");
        }
    }
    public record View(String id,long orderSeq,String symbol,Side side,long quantity,long limitPrice,
                       Status status,long createdTick,long createdAt,long updatedAt,Long fillSeq,String reason){
        public boolean matches(Request r){return id.equals(r.id())&&symbol.equals(r.symbol())&&side==r.side()&&quantity==r.quantity()&&limitPrice==r.limitPrice();}
        public Request request(){return new Request(id,symbol,side,quantity,limitPrice);}
    }
    public record Page(java.util.List<View> items,Long nextBeforeSeq){}
    public static boolean marketable(Side side,long mark,long limit){
        if(side==null||mark<1||limit<1)throw new IllegalArgumentException("Invalid limit comparison");
        return side==Side.buy?mark<=limit:mark>=limit;
    }
}
