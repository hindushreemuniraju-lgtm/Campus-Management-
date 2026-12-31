# SmartCampus — Frontend Performance Report (Phase 11)

## 1. Bundle Optimization (`frontend/vite.config.ts`)
Added `build.rollupOptions.output.manualChunks` separating `react-vendor`, `motion-vendor`, `charts-vendor` (`recharts`), and `icons-vendor` (`lucide-react`):

| Chunk | Before | After | Gzip (After) |
| :--- | :--- | :--- | :--- |
| Main entry (`index.js`) | `1,171.32 kB` | `616.49 kB` | `140.71 kB` |
| `charts-vendor` (`recharts`) | bundled | `388.32 kB` | `106.93 kB` |
| `motion-vendor` (`motion`) | bundled | `94.97 kB` | `31.38 kB` |
| `react-vendor` | bundled | `51.04 kB` | `17.98 kB` |
| `icons-vendor` | bundled | `19.55 kB` | `6.44 kB` |

## 2. Runtime Optimizations
- `AuthenticatedShell.tsx`: Notification polling (`30s`) only runs while `user` is authenticated and aborts in-flight requests on unmount/logout.
- `apiClient.ts`: Deduplicates concurrent `/auth/csrf` refreshes via a shared `inflightCsrfPromise`.
- **Note:** Real-browser Core Web Vitals (`LCP`, `CLS`) remain **PENDING** manual/Playwright browser measurement.
