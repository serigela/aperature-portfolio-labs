package com.aperture.domain;

import com.aperture.domain.PortfolioMath.Side;

/** Inclusive sequence window with optional instrument and side filters. */
public record ExecutionFilter(Long fromSeq,Long toSeq,String symbol,Side side) {
    public static final int MAX_MATCHES=25_000;
    public ExecutionFilter {
        if((fromSeq!=null&&fromSeq<1)||(toSeq!=null&&toSeq<1)||(fromSeq!=null&&toSeq!=null&&fromSeq>toSeq))
            throw new IllegalArgumentException("Execution sequence range must be positive and ordered");
        if(symbol!=null&&Instrument.UNIVERSE.stream().noneMatch(i->i.symbol().equals(symbol)))
            throw new IllegalArgumentException("Unknown instrument");
    }
}
