# SmartCampus — Attendance Percentage Guide (VTU 85% Policy)

- Formula (`AttendanceCalculator.calculatePercentage`): `(presentSessions * 100) / totalSubmittedSessions` rounded to 2 decimal places (`RoundingMode.HALF_UP`).
- **VTU Minimum Requirement:** `85%` in each registered subject/course (`smartcampus.attendance.minimum-percentage`, default `85`, reference: `https://vtu.ac.in/wp-content/uploads/2026/05/B.E.B.Tech2025.pdf`).
- **Exact Eligibility Evaluation:** Eligibility checks use exact underlying counts (`present * 100 >= 85 * total`) rather than rounded display percentages (e.g., `84.995%` displays as `85.00%` but is classified as `Attendance Shortage`).
- **Individual Subject Requirement:** Overall aggregate attendance does not conceal an `Attendance Shortage` in an individual subject.
- **Recommended SmartCampus UI Bands** (UI recommendations, not separate university regulations):
  - `90%–100%`: Green — `Safe`
  - `85% to <90%`: Amber — `Eligible (Close to Minimum)`
  - `<85%`: Red — `Attendance Shortage`
- Only `SUBMITTED` sessions are counted; `DRAFT` registers, future classes, and pre-enrollment classes are excluded.
- Zero conducted sessions displays `"No Attendance Recorded"` without fabricating `0%` or `100%`.
- **Condonation Policy:** SmartCampus never automatically grants attendance condonation or reduces the `85%` requirement; any institutional condonation remains separate, formally authorized, and audited.
