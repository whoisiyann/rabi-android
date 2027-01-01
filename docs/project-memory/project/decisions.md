# Decisions

Dates below indicate when the evidence was checked.

## 2027-01-01 · Existing project constraints

- Preserve Kotlin and XML Views in one Android module to fit the existing navigation,
  resources and test layout. See [workflow](../../AGENT.md) and
  [Gradle configuration](../../../app/build.gradle.kts).
- Keep reviewed first aid available while assessment rules await approval.
  See clinical policy ([ClinicalSafety.md](../../ClinicalSafety.md)) and release FirstAidFallback.kt.
- Keep public directories separate from staff authorization and vaccine reporting.
  See [database publication migration](../../../supabase/migrations/20261231120000_secure_clinic_publication.sql).

## 2027-01-01 · Shared local memory

The owner requested persistent memory and development rules for the four configured tools.
Use one [root guide](../../../AGENTS.md) and one [index](../index.md) to avoid conflicting copies.
Editing local notes does not sync conversations, upload files or change the roadmap.

## 2027-01-01 · Selective Git integration

Review shared instructions, agent definitions, skill mirrors, runtime defaults and
curated notes as source files. Keep local credentials, sessions and Sauron state
out of Git. Changes to the allowlist do not stage, commit or publish files.
