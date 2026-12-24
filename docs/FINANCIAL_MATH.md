# Financial math: worked examples

Every ledger money value is an integer number of cents. Floating point is used only for synthetic price shocks and presentation ratios.

## Average-cost accounting

Buy 3 shares at $1.01, then 2 at $1.49. Cost basis = $3.03 + $2.98 = $6.01. Average cost = $1.202/share. Sell 2 at $2.00. Proportional released basis = round(601 × 2 / 5) = 240 cents. Proceeds = 400 cents, realized gain = 160 cents. Remaining basis = 361 cents. Selling the final three shares at $2.00 releases exactly the residual 361 cents (no basis left over).

An average-cost approach is used for teaching only, not tax reporting. Stored basis is authoritative; never reconstruct it from rounded display prices.

## Reconciliation identity

Marked equity = cash + sum(quantity × last mark).

Total lifetime P&L = marked equity − initial capital = realized + unrealized (no deposits, withdrawals, fees, or dividends). Buying or selling at the same market mark changes exposure and cash but leaves equity unchanged.

## Risk metrics

- Position concentration: position market value / marked equity.
- Cash weight: cash / marked equity.
- Sector exposure: sum of marked position values grouped by instrument sector. SPY is represented as a broad-market ETF, not decomposed into constituent holdings.
- Tick return: change in equity attributable to the synthetic market tick divided by pre-tick equity.
- Sample volatility: standard deviation of retained tick returns using n−1 degrees of freedom; zero before two observations.
- Drawdown: maximum (prior peak − subsequent equity) / prior peak within retained history.
- Historical VaR (95%): empirical 5th percentile of retained returns, converted to nonnegative loss fraction. The UI waits for 20 observations before displaying it. Small samples and synthetic tick intervals make it unsuitable for forecasts.
- Uniform stress scenario: estimated loss = invested equity × shock. Cash is unchanged. It ignores correlations and nonlinear instruments.

## Why cents?

Binary floating-point cannot exactly represent every decimal cent. Integer cents and exact arithmetic make ledger invariants testable. Real systems may need additional decimal scales for fractional shares, rates and FX, multi-currency accounting, rounding policies and explicit monetary types.

## Sector-specific stress

Apply a basis-point shock to each sector mark, rounding the resulting value half-up to cents, then sum with unchanged cash. A default shock applies to sectors without an explicit override. For example, a $200 technology exposure with −10% loses $20; a $100 financial exposure with +5% gains $5. With $100 cash, total equity falls from $400 to $385. These shocks are scenarios, not estimated probabilities.
