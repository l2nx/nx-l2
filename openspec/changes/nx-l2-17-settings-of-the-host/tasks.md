## 1. The frame

- [x] 1.1 `Setting<T>`: bind at the start, swap in one pass, an extension for tests that puts the value back.
- [x] 1.2 The start refuses an unknown name under `l2nx`, with a message by a `FailureAnalyzer`; a bad value Boot refuses by itself.
- [x] 1.3 The table of moved settings; the start refuses an old file and lists what differs.
- [x] 1.4 `//reload config` binds the moved settings together with the `.ini` files: all or none.

## 2. The host

- [x] 2.1 `Development.ini`; `//debug` keeps its switches as state.
- [ ] 2.2 `GeoEngine.ini`.
- [ ] 2.3 `Server.ini`; `ServerConfig` keeps the id, the addresses and the chat filter.
- [ ] 2.4 The test of equal values for all 50 keys.

## 3. Around it

- [ ] 3.1 Spec 002 §4, the page for operators in both languages, `Dockerfile`, the harness and the client stand.
- [ ] 3.2 The start of the packed distribution: as it is, with an old file, with an unknown name, and with a name of a library.
- [x] 3.3 That a reload no longer takes back `//debug` and the commands of the server list: the page for operators.
