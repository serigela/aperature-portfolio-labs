package com.aperture.domain;

import com.aperture.domain.PortfolioMath.Side;

/** Whole-share, long-only order sizing rules. All prices and cash are integer cents. */
public final class OrderConstraints {
    public static final long MAX_QUANTITY=100_000;
    private OrderConstraints(){}
    public static boolean validQuantity(long quantity){return quantity>=1&&quantity<=MAX_QUANTITY;}
    public static long maximum(long cash,long held,long price,Side side){
        if(cash<0||held<0||price<1||side==null)throw new IllegalArgumentException("Invalid order sizing inputs");
        return Math.min(MAX_QUANTITY,side==Side.buy?cash/price:held);
    }
}
