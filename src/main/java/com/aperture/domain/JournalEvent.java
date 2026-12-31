package com.aperture.domain;

import com.aperture.domain.PortfolioMath.Side;

/** Version-one local event envelope. Monetary fields are integer cents. */
public record JournalEvent(long eventId, Type type, String requestId, String symbol, Side side,
                           Long quantity, Long priceCents, Long ledgerSeq, Long orderSeq,
                           String reason, long occurredAt) {
    public JournalEvent {
        if(eventId<1)throw new IllegalArgumentException("Invalid persisted event ID");
        // Validate stored envelopes at the read boundary as well as at append time.
        new Draft(type,requestId,symbol,side,quantity,priceCents,ledgerSeq,orderSeq,reason,occurredAt);
    }
    public enum Type { FILL_EXECUTED, LIMIT_SUBMITTED, LIMIT_CANCELLED, LIMIT_FILLED, LIMIT_REJECTED, DEMO_RESET }

    public record Draft(Type type, String requestId, String symbol, Side side, Long quantity,
                        Long priceCents, Long ledgerSeq, Long orderSeq, String reason, long occurredAt) {
        public Draft {
            if(type==null||occurredAt<0)throw new IllegalArgumentException("Invalid journal event");
            if(type==Type.DEMO_RESET){
                if(requestId!=null||symbol!=null||side!=null||quantity!=null||priceCents!=null||orderSeq!=null||
                    ledgerSeq==null||ledgerSeq<0||reason!=null)
                    throw new IllegalArgumentException("Invalid reset event");
            }else{
                if(requestId==null||!requestId.matches("[A-Za-z0-9_-]{1,80}")||
                    Instrument.UNIVERSE.stream().noneMatch(i->i.symbol().equals(symbol))||side==null||
                    quantity==null||!OrderConstraints.validQuantity(quantity)||priceCents==null||priceCents<1)
                    throw new IllegalArgumentException("Invalid order event");
                if(type==Type.FILL_EXECUTED){
                    if(ledgerSeq==null||ledgerSeq<1||orderSeq!=null||reason!=null)
                        throw new IllegalArgumentException("Invalid fill event");
                }else if(orderSeq==null||orderSeq<1||
                    (type==Type.LIMIT_FILLED?(ledgerSeq==null||ledgerSeq<1):ledgerSeq!=null))
                    throw new IllegalArgumentException("Invalid limit event");
                if(reason!=null&&reason.length()>200)throw new IllegalArgumentException("Event reason too long");
            }
        }
        public static Draft fill(String requestId,String symbol,Side side,long qty,long price,long seq,long time){
            return new Draft(Type.FILL_EXECUTED,requestId,symbol,side,qty,price,seq,null,null,time);
        }
        public static Draft limit(Type type,LimitOrder.View order){
            if(type==Type.FILL_EXECUTED||type==Type.DEMO_RESET||type==null)
                throw new IllegalArgumentException("Expected limit event type");
            Type expected=switch(order.status()){
                case OPEN -> Type.LIMIT_SUBMITTED;
                case CANCELLED -> Type.LIMIT_CANCELLED;
                case FILLED -> Type.LIMIT_FILLED;
                case REJECTED -> Type.LIMIT_REJECTED;
            };
            if(type!=expected)throw new IllegalArgumentException("Event does not match order status");
            return new Draft(type,order.id(),order.symbol(),order.side(),order.quantity(),order.limitPrice(),
                order.fillSeq(),order.orderSeq(),order.reason(),order.updatedAt());
        }
        public static Draft reset(long seededSeq,long time){
            return new Draft(Type.DEMO_RESET,null,null,null,null,null,seededSeq,null,null,time);
        }
    }
}
