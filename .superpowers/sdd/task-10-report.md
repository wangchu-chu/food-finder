# Task 10 Report: Android Location Helper

**File created:** `android/app/src/main/java/com/foodfinder/app/util/LocationHelper.kt`

**Description:** Singleton `LocationHelper` object with `getCurrentLocation()` suspend function that uses `FusedLocationProviderClient` via `suspendCancellableCoroutine`. Returns `Pair<Double, Double>?` of latitude/longitude, or null on failure.

**Commit:** `c8a64de` — "feat: add location helper with GPS provider"

**Update:** Added `geocode(address: String): Pair<Double, Double>?` suspend stub to `LocationHelper`. Returns null; geocoding is handled server-side by `AmapService`.

**Commit:** `2cf7957` — "fix: add geocode stub to LocationHelper"
