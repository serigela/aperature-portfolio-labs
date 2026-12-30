package com.aperture.domain;

import static java.lang.Math.addExact;
import static java.lang.Math.multiplyExact;
import com.aperture.domain.PortfolioMath.Side;

/** Lifetime observed journal totals; never substitute these for current account balances. */
public record EventProjection(long cursor,long processed,long buyFills,long sellFills,
    long buyNotionalCents,long sellNotionalCents,long submitted,long cancelled,long matched,
    long rejected,long resets,long lastResetId){
    public static EventProjection empty(){return new EventProjection(0,0,0,0,0,0,0,0,0,0,0,0);}
    public EventProjection apply(JournalEvent e){
        if(e.eventId()<=cursor)throw new IllegalArgumentException("Event IDs must advance");
        long buys=buyFills,sells=sellFills,buyCents=buyNotionalCents,sellCents=sellNotionalCents;
        long sub=submitted,can=cancelled,mat=matched,rej=rejected,rst=resets,last=lastResetId;
        switch(e.type()){
            case FILL_EXECUTED -> {
                if(e.side()==null||e.quantity()==null||e.priceCents()==null||e.quantity()<1||e.priceCents()<1)
                    throw new IllegalArgumentException("Invalid fill envelope");
                long notional=multiplyExact(e.quantity(),e.priceCents());
                if(e.side()==Side.buy){buys=addExact(buys,1);buyCents=addExact(buyCents,notional);}
                else{sells=addExact(sells,1);sellCents=addExact(sellCents,notional);}
            }
            case LIMIT_SUBMITTED -> sub=addExact(sub,1);
            case LIMIT_CANCELLED -> can=addExact(can,1);
            case LIMIT_FILLED -> mat=addExact(mat,1);
            case LIMIT_REJECTED -> rej=addExact(rej,1);
            case DEMO_RESET -> {rst=addExact(rst,1);last=e.eventId();}
        }
        return new EventProjection(e.eventId(),addExact(processed,1),buys,sells,buyCents,sellCents,sub,can,mat,rej,rst,last);
    }
}
