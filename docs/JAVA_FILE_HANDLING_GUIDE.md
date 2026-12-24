# SmartCampus — Java File Handling & CSV Guide

- **Streams & `try-with-resources`:** `BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))` ensures UTF-8 decoding and automatic stream closure.
- **Why Not `String.split(",")`:** Quoted fields with embedded commas (`"Kumar, Rahul"`) break naive splitting. SmartCampus uses **Apache Commons CSV** (`CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true)...`).
- **Path & Formula Safety:** Uploaded filenames are sanitized (`sanitizeFilename`) and formula prefixes (`=`, `@`) are rejected.
