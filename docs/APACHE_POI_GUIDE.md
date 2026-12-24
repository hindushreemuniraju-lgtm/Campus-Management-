# SmartCampus — Apache POI Excel Guide

- **Workbook & Sheet:** Uses `XSSFWorkbook(InputStream)` for `.xlsx` files inside `try-with-resources`.
- **Zip-Bomb Protection:** `ZipSecureFile.setMinInflateRatio(0.01d)` limits decompression ratio.
- **Preserving Leading Zeros & Phone Numbers:** Uses `DataFormatter.formatCellValue(cell)` instead of numeric `getNumericCellValue()` so USNs and `+91...` mobile numbers never turn into scientific notation.
- **Formula Rejection:** Rejects `CellType.FORMULA` cells to prevent spreadsheet formula injection.
