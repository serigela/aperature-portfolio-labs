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

## Bootstrap Monte Carlo projection

For each simulated path, sample H retained observed account tick returns independently and uniformly with replacement. Compound the sampled returns: terminal return = product(1 + sampled return) − 1. Sort N terminal returns. The fifth, fiftieth and ninety-fifth percentiles use nearest ranks (ceil(p × N)); the median is the nearest-rank fiftieth percentile rather than an interpolated median.

- Projected 95% VaR = max(0, −fifth percentile).
- Projected 95% expected shortfall = max(0, −mean of the worst ceil(0.05 × N) paths). This finite-sample tail convention may include ties and rounds the tail count up.
- Loss frequency = number of paths ending strictly below starting equity / N.

For example, if all observed tick returns equal −2%, a five-tick path returns 0.98^5 − 1 ≈ −9.61%. Every simulated path has this same return; VaR and expected shortfall both equal 9.61%, with loss frequency 100%.

Settings are bounded to 30 ticks and 10,000 paths (at most 300,000 draws per call). The service obtains a consistent historical sample and current equity inside a short database transaction, releases its lock, then performs the pure deterministic calculation. Seeded random sampling is reproducible for the same ordered input history and settings.

**Model limitations:** simulated tick returns are not daily returns, are not annualized, and reflect past account holdings and cash that may differ from today's positions. Resampling assumes independent, identically distributed returns; it ignores autocorrelation, volatility regimes, liquidity, fat-tail behavior outside the observed sample, and changes to current holdings. No results should be interpreted as predictions or recommendations. 

## FIFO versus average-cost realization

Buy 3 shares at $1.00 and then 2 shares at $2.00 ($7 total basis). Sell 4 at $3.00, receiving $12.

| Metric | Average cost | FIFO |
|---|---:|---:|
| Released cost basis | $5.60 | $5.00 |
| Realized gain | $6.40 | $7.00 |
| Remaining basis | $1.40 | $2.00 |
| Remaining marked value at $2.50 | $2.50 | $2.50 |
| Unrealized gain | $1.10 | $0.50 |
| Total P&L | $7.50 | $7.50 |

FIFO consumes the three oldest $1.00 shares plus one $2.00 share; the second lot retains one share. The average-cost policy apportions the $7 basis across all five shares. Both approaches conserve proceeds, cash, quantity and total P&L; they differ in when cost is recognized. Full liquidation releases all remaining basis and makes cumulative realized gains converge under the same execution history.

The replay stores a FIFO deque for each symbol, with buy sequence and original unit price. Each sale removes or splits its oldest lot until its quantity is satisfied. Integer cents avoid rounding a FIFO lot's cost. Average-cost realization uses the project's existing exact rounding rules. Aggregate replay is linear in fills and lots, with a sorted symbol aggregation; the endpoint refuses ledgers over 25,000 fills and caps lot previews at 100 per symbol. This is an analytical comparison, not a tax model or the actual execution accounting policy.

## Performance report

The retained tick return series is compounded as product(1 + r) - 1, not summed. Mean return is arithmetic; volatility is the sample standard deviation. Downside deviation is the root mean square of min(r,0) across all observations. Sharpe is mean / sample volatility with a zero risk-free proxy; Sortino is mean / downside deviation relative to a zero target. A zero denominator produces null, not infinity. All are unannualized simulated tick statistics, not daily estimates. Positive frequency is the fraction of strictly positive returns. Historical expected shortfall is the nonnegative magnitude of the mean worst ceil(5% × N) observations; requires 20 samples.

Rolling windows (10, 30, 100 and 300 ticks) use the most recent complete sample; incomplete windows report available observations with null returns and volatility. Drawdown duration counts consecutive observations below the retained running peak; ties are recoveries. HHI sums squared current weights, including cash as a separate bucket; effective buckets = 1 / HHI. Sector concentration aggregates instruments by synthetic sector first. These summaries are descriptive, not predictions, tax reporting or investment advice.
