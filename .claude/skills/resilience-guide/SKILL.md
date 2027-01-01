---
name: resilience-guide
description: "Use for Rabi network failure handling, cancellation, retry limits and offline fallbacks across Supabase, OSRM and map tiles."
department: architecture
ownerAgent: aragorn
triggerCommand: /resilience-guide
antiPatternsPrevented:
  - AP-1
  - AP-6
  - AP-26
  - AP-28
  - AP-45
---

# Rabi network resilience

Adapted from Sauron 5.0.0 architecture/resilience-guide.

1. Trace the failing call through the ViewModel, repository and client. Identify
   the critical user action, foreground lifetime, current timeouts and retry owners.
   Distinguish no signal, slow service, permission denial and empty results.
2. Bound each call and the entire operation. Retry transient failures only for
   safe, repeatable operations with a small explicit budget, backoff and jitter.
   Honor server retry hints. Avoid nested retries. Never retry a cancelled job,
   invalid input or permission denial. Preserve CancellationException and cancel
   in-flight work on replacement. Reject late responses for superseded requests.
3. Match fallback to the dependency. Preserve local first aid and manual town choice.
   For directory refresh failure keep valid prior rows clearly marked stale.
   Never infer vaccine availability from stale or missing data. Keep the overview
   usable without tiles. Offer retry or a user-initiated external map handoff
   if routing fails. Never automatically send a location to a fallback service.
4. Compare with OsrmClient.kt, CenterListViewModel.kt and the affected source.
   Add complexity such as a circuit breaker only for an observed failure pattern.
   Use English and Filipino resources for visible states.
5. Check timeout, cancellation, out-of-order replies, retry success and Back using
   fake sources or clocks. Start with OsrmClientTest and CenterListViewModelTest
   when relevant. Report the bounds, fallback, evidence and untested paths.
