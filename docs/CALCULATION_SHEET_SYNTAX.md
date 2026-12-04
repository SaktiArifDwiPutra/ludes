# LUDES — Financial Calculation Sheet Syntax & Engine Rules

> **Status:** Implemented in Milestone **M6.1** (`CalculationSheetParser`, `CalculationSheetEngine`, Room v7).

## 1. Design Philosophy

Financial Calculation Sheets combine **freeform notes**, a **running-balance calculator**, and **date-aware planning blocks** while remaining **strictly isolated** from confirmed `transactions`, `accounts`, Home balances, and Analytics.

- Original `rawText` entered by the user is **always preserved verbatim**.
- Invalid or ambiguous lines **never corrupt** surrounding valid lines and never fabricate numbers.
- All monetary arithmetic uses signed 64-bit integer `Long` (`IDR`) wrapped in `MoneyRange(min, max)` with `Math.addExact` and `Math.subtractExact` overflow guards (`Double`/`Float` are never used).

## 2. Supported Line Syntax

| Form | Example | Parsed Kind | Effect on Running Balance |
| --- | --- | --- | --- |
| Opening balance (first non-empty line in an **unlinked** block) | `700000`, `Rp 700.000` | `OPENING_BALANCE` | Sets initial running balance (`[amount, amount]`) |
| Opening estimate range (first non-empty line in an unlinked block) | `700.000..900.000`, `Rp 700.000 - Rp 900.000` | `OPENING_BALANCE` | Sets initial running range (`[min, max]`) |
| Outgoing / expense | `-250000 (Abang)`, `-38.000 (TPYL)` | `NEGATIVE_OPERATION` | Subtracts from running balance |
| Incoming / addition | `+650000 (Income)`, `+Rp 650.000` | `POSITIVE_OPERATION` | Adds to running balance |
| Positive estimate range | `+800.000..1.000.000 (Bonus)`, `+Rp 800.000 - Rp 1.000.000` | `POSITIVE_OPERATION` | Adds `[min, max]` to running balance |
| Negative estimate range | `-200000..300000 (Bill)`, `-Rp 200.000 sd Rp 300.000` | `NEGATIVE_OPERATION` | Subtracts `[min, max]` using `[aMin - bMax, aMax - bMin]` |
| Empty / whitespace line | `""`, `"   "` | `EMPTY` | Ignored; carries running balance unchanged |

### Parenthetical Labels

- Trailing `(Label)` text is extracted as `label` without affecting the numeric expression.
- Example: `-250000 (Abang)` parses expression `-250000` and label `Abang`.

### Supported Amount & Range Formatting

- Optional currency prefix: `Rp`, `Rp.`, or `IDR` (case-insensitive).
- Whole integer digits (`700000`) or grouped Indonesian thousands (`700.000`, `1,250,000`).
- Optional trailing zero cents `.00` or `,00` stripped cleanly.
- Explicit range separators: `..`, `–`, `—`, `~`, ` sd `, ` s.d. `, ` to `, or ` - ` when paired with currency prefixes or thousands grouping on both sides.

## 3. Strict Ambiguity & Safety Guards

| Input Pattern | Flagged As | Why |
| --- | --- | --- |
| Bare amount after opening balance (`250000` on line 2+) | `AMBIGUOUS_BARE_NUMBER` | Requires explicit `+` or `-` so intermediate notes or missing signs are never silently treated as income |
| Bare amount on first line of a **linked** block (`sourceBlockId != null`) | `AMBIGUOUS_BARE_NUMBER` | Linked blocks inherit their opening balance from the referenced block's ending balance |
| Shorthand hyphen below 1,000 (`800-1`, `500-700`, `-1.5-1.7`) | `AMBIGUOUS_SHORTHAND` | Ambiguous unit shorthand or decimal; user must enter full rupiah values (`+800000..1000000`) |
| Unit suffixes (`1.5jt`, `500rb`, `200k`) | `AMBIGUOUS_SHORTHAND` | Disallowed ambiguous suffixes; use full rupiah digits |
| Inverted bounds (`+900000..700000`) | `AMBIGUOUS_SHORTHAND` | Range minimum exceeds maximum |
| 64-bit integer overflow | `OVERFLOW_ERROR` | Amount or cumulative total exceeds `Long.MAX_VALUE` / `Long.MIN_VALUE` |
| Malformed text (`-`, `(Only label)`, `abc`) | `INVALID` | Line is highlighted with warning message without disturbing valid lines |

## 4. Linked Blocks & Cycle Detection

- A block may optionally set `sourceBlockId` referencing another block in the same sheet (e.g., **Minggu 2** continuing from **Minggu 1**).
- Its inherited opening balance equals the referenced block's ending `MoneyRange`.
- `CalculationSheetEngine` performs topological evaluation with cycle detection:
  - Self-links or circular chains mark affected lines/blocks with `CIRCULAR_DEPENDENCY` without infinite recursion or crashes.
  - Missing upstream targets mark the dependent block cleanly without losing text.

## 5. Interval Range Arithmetic (`MoneyRange`)

When uncertain estimate ranges exist:

- **Addition:** `[aMin, aMax] + [bMin, bMax] = [aMin + bMin, aMax + bMax]`
- **Subtraction:** `[aMin, aMax] - [bMin, bMax] = [aMin - bMax, aMax - bMin]`

This guarantees conservative worst-case (`min`) and best-case (`max`) bounds at every running line and block ending balance.

## 6. Isolation from Real Ledger

- Calculation sheets, blocks, and lines live in `calculation_sheets`, `calculation_blocks`, and `calculation_lines` (Room v7).
- They never insert into `transactions`, never modify `accounts` or `balance_adjustments`, and never mutate Home or Analytics totals.
- Scheduled sheet blocks and lines appear in the Planner **Calendar** alongside existing M6 `PlannedItem` bills/income without creating duplicate records.

