---
name: optimize-postgres-queries
description: "Use for slow Rabi PostgreSQL queries and Supabase RPCs when query plan evidence or index evaluation is needed."
department: database
ownerAgent: aragorn
triggerCommand: /optimize-postgres-queries
antiPatternsPrevented:
  - AP-1
  - AP-4
  - AP-6
  - AP-18
  - AP-26
  - AP-28
  - AP-45
---

# Rabi PostgreSQL query tuning

Adapted from Sauron 5.0.0 database/optimize-postgres-queries.

1. Separate client, transfer and database latency. Locate the latest function
   definition in supabase/migrations and the Android caller. For list_centers,
   list_posts or list_guides, capture the filter, page size, cursor, ordering
   and expected access role with synthetic parameters.
2. Use an isolated migrated local database with representative synthetic data
   or a supplied sanitized plan. Start with EXPLAIN. ANALYZE executes the query.
   Use EXPLAIN (ANALYZE, BUFFERS) only for confirmed side-effect-free local reads.
   Avoid running unknown RPCs. If a function wrapper hides the plan, inspect the
   underlying SELECT under equivalent role and policy conditions. State limitations.
3. Compare estimated and actual rows, loops, buffer reads, sort costs and filter
   selectivity. Check statistics and existing indexes first. A sequential scan
   can be appropriate for a small directory. Compare predicate rewrites or a
   targeted index against write and storage costs. Avoid fixed speedup targets.
4. Preserve RLS, grants, RPC signatures, stable pagination and row visibility.
   Propose a new migration only when justified and in scope. Never apply hosted
   changes as part of analysis. Recheck identical inputs and access cases locally.
5. Report baseline, proposed change, before/after evidence and regressions.
   Label hypotheses when no plan is available. Use supabase test db for contract
   changes and relevant repository tests for paging. Keep private data out of reports.
