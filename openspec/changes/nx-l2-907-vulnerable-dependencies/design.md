# Design

## 1. A constraint, not a new dependency

A transitive version is raised by a dependency constraint of Gradle with a `because`: it adds no dependency, it only says "at least this
version" where the library is on a classpath anyway, and it does nothing once the library that brings it has moved on. The versions stand in
`gradle/libs.versions.toml`, so Renovate keeps them fresh.

Rejected: `resolutionStrategy.force` (it also wins against a newer version that comes later); excluding the library (grpc and the test PKI
need them); waiting for grpc and Netty (no date).

## 2. Where each constraint stands

| Library | Where | Why there |
| --- | --- | --- |
| guava | `nx-l2.java-conventions`, on `api` | every project that gets grpc gets the constraint; on `api`, because the test fixtures of a project see only its api side and would keep the old version on their compile classpath; the flavour is `-jre`: the login server has it already, the high-five server moves to it from `-android`, which grpc brings |
| `bcprov-jdk18on`, `bcpkix-jdk18on`, `bcutil-jdk18on` | `libs/gslink/build.gradle.kts`, on `testImplementation`, version `bouncycastle` of the catalog | only its tests bring the old ones; the three modules of Bouncy Castle are released together and stay at one version |
| plexus-utils, commons-lang3 | `build-logic/build.gradle.kts`, on `implementation` | they are on the classpath of the plugins only |

Before a constraint is written, the task looks whether a newer patch of the library that brings the version (grpc within the line of the
Spring Boot BOM, `netty-pkitesting`, a plugin) already solves it without a major step; if so, that update is taken instead and the constraint
is not written.

## 3. How it is checked

There is nothing a unit test can hold. The task shows, before and after, by `dependencyInsight` and `buildEnvironment`:

- `runtimeClasspath` of `:chronicles:high-five:boot` and `:login:boot`: guava;
- `testRuntimeClasspath` of `:libs:gslink`: the three Bouncy Castle modules, all at one version;
- `buildEnvironment` of the root project: plexus-utils and commons-lang3.

The tests of `:libs:gslink` stay green: they are the ones that use the test PKI. The licence check of the build (`licensee`) runs with the
whole check of the batch.

> 🤖 Machine decision, 2026-12-25: the constraint of guava stands in the conventions of every Java project, instead of only in the two
> projects that use grpc today: a third one would bring the old version back unnoticed. Not validated by a human.

## Open questions

None.
