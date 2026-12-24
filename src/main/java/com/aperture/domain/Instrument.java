package com.aperture.domain;

import java.util.List;

public record Instrument(String symbol, String name, String sector, long initialPrice, double volatility) {
    public static final List<Instrument> UNIVERSE = List.of(
      new Instrument("AAPL","Apple","Technology",19542,0.017),
      new Instrument("MSFT","Microsoft","Technology",42876,0.014),
      new Instrument("NVDA","NVIDIA","Technology",14283,0.031),
      new Instrument("JPM","JPMorgan Chase","Financials",23821,0.012),
      new Instrument("SPY","S&P 500 ETF","Broad market",59012,0.009),
      new Instrument("GLD","Gold ETF","Commodities",24718,0.011),
      new Instrument("TLT","Treasury Bond ETF","Fixed income",9234,0.008),
      new Instrument("XOM","Exxon Mobil","Energy",11267,0.016));
}
