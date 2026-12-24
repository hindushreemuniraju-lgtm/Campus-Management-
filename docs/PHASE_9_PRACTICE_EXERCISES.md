# Phase 9 Practice Exercises

1. Extend `BestNAssessmentStrategyLab.java` to handle `ABSENT` entries using `EXCLUDE_FROM_AVERAGE` vs `TREAT_AS_ZERO_IN_AGGREGATE`.
2. Modify `MarksValidationLab.java` to validate `2` decimal places using `BigDecimal.stripTrailingZeros().scale()`.
3. Inspect `MarksImportService.confirmUpload` and trace how `PESSIMISTIC_WRITE` + `MarksUploadBatchStatus.CONFIRMED` prevents double-import races.
