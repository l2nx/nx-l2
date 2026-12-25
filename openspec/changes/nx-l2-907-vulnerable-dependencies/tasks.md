# Tasks

## 1. Versions without the reported vulnerabilities

- [ ] 1.1 guava: 33.7.2 or newer on every classpath of the servers (design §2)
- [ ] 1.2 The tests of `:libs:gslink`: `bcprov-jdk18on`, `bcpkix-jdk18on` and `bcutil-jdk18on` at the version of the catalog
- [ ] 1.3 The classpath of the build plugins: plexus-utils 3.6.1 or newer, commons-lang3 3.18.0 or newer
- [ ] 1.4 The resolved versions before and after, by `dependencyInsight` and `buildEnvironment`, in the report of the task (design §3)
