# SmartCampus — Assessment Policy & VTU Configuration Guide

- **Official Starting Point:** https://vtu.ac.in/be-btech/
- **Design Principle:** SmartCampus does not hardcode universal internal assessment splits (such as "out of 30", "best 2 of 3", or fixed pass marks).
- **Configurable Parameters:** Scheme code, academic year, optional department scope, subject type (`THEORY`, `LABORATORY`, `PROJECT`, `ELECTIVE`), calculation strategy (`SUM_OF_COMPONENTS`, `WEIGHTED_SUM`, `AVERAGE_OF_COMPONENTS`, `BEST_N_AVERAGE`, `SCALED_SUM`), absent handling (`TREAT_AS_ZERO_IN_AGGREGATE`, `EXCLUDE_FROM_AVERAGE`, `REQUIRE_ALL_COMPONENTS`), decimal scale (`0..2`), and effective dates.
- **Missing Policy Behavior:** When no active policy is configured for a subject's academic context, lecturers may still record raw marks and student dashboards clearly display **Assessment Policy Not Configured** without fabricating official totals.
