# SmartCampus — Marks Calculation Guide

- `MarksCalculator.scaleMarks` & `MarksCalculationService` use `BigDecimal` arithmetic with `RoundingMode.HALF_UP`.
- Supported strategies: `SUM_OF_COMPONENTS`, `WEIGHTED_SUM`, `AVERAGE_OF_COMPONENTS`, `BEST_N_AVERAGE`, `SCALED_SUM`.
- Missing policy returns `Assessment Policy Not Configured` rather than fabricating official internal marks.
