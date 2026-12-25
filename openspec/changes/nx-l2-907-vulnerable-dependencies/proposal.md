# Four transitive dependencies leave their vulnerable versions

## Why

GitHub reports six known vulnerabilities in the dependency graph of `main` (l2nx/nx-l2#907). All four libraries are transitive, so Renovate
does not move them:

| Library | Version | Comes through | Is in the server distributions |
| --- | --- | --- | --- |
| `com.google.guava:guava` | 33.6.0 | grpc of the Spring Boot BOM | yes |
| `org.bouncycastle:bcprov-jdk18on` | 1.84 | `io.netty:netty-pkitesting`, tests of `:libs:gslink` | no, the servers carry 1.87 |
| `org.codehaus.plexus:plexus-utils` | 3.6.0 | the plugins of the build | no |
| `org.apache.commons:commons-lang3` | 3.16.0 | the plugins of the build | no |

No code of the servers reaches the affected paths. The versions go all the same: a report that stays open hides the next one.

## What Changes

- Every classpath of the build resolves guava 33.7.2 or newer, plexus-utils 3.6.1 or newer and commons-lang3 3.18.0 or newer.
- The tests of `:libs:gslink` take the three Bouncy Castle modules at the version the catalog already names for the servers.

## Impact

- **Build:** `gradle/libs.versions.toml`, the Java conventions of `build-logic`, `build-logic/build.gradle.kts`, `libs/gslink/build.gradle.kts`.
- **Code, data, API, database, other repositories:** none. No behaviour of the servers changes.

## Out of scope

- A new major version of anything: each is a delivery of its own.
- A check of vulnerabilities in CI: GitHub reports them already.
