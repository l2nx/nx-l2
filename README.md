# nx-l2

An open-source Lineage 2 server built on [L2J Mobius](https://gitlab.com/MobiusDevelopment/l2j_mobius), with the
[L2NX](https://l2nx.dev) platform integration built in. One repository holds every chronicle (High Five first, then
Essence and Interlude), the login server, the network stack and the shared libraries.

> **Status: stage 3 done, stage 4 in progress.** High Five is imported from L2J Mobius; both servers run on Spring Boot with Actuator, metrics and a
> Docker image, on PostgreSQL with the schema managed by Liquibase. The design lives in
> [docs/specs/001-project-design.md](docs/specs/001-project-design.md); the stages in its §11, the import in
> [docs/provenance.md](docs/provenance.md). User documentation: [l2nx.dev/core](https://l2nx.dev/core/overview/), from
> [docs/public](docs/public) (English source, Russian translation).

## Quick start

Requirements: JDK 25, Docker. On Windows, clone with `git clone -c core.longpaths=true`: some script paths exceed
the default path limit.

```sh
cp .env.example .env                          # the password of the database roles
echo "L2NX_GSLINK_SECRET=$(openssl rand -base64 32)" >> .env   # shared by the two servers
docker compose up -d                          # PostgreSQL 18 `l2nx` with a schema and role per server, on 127.0.0.1:5432
set -a; . ./.env; set +a                      # in every terminal that starts a server
./gradlew :login:boot:run                     # login server, client port 2106
./gradlew :chronicles:high-five:boot:run      # High Five game server, registers on the login server
```

`./gradlew installDist` builds runnable distributions in `login/boot/build/install/login-server` and
`chronicles/high-five/boot/build/install/game-server`; configuration is in their `config/` directories: the game and
login settings in `.ini` files, the database and the management surface in `config/application.yaml` (or environment
variables such as `SPRING_DATASOURCE_PASSWORD`). Geodata is not shipped: put it into `data/geodata` of the game server
distribution.

Each server also serves Spring Boot Actuator (health, info, Prometheus metrics, loggers, thread dump) on a management
port bound to `127.0.0.1`: `8106` for login, `8777` for game. Docker images are built from the distributions:

```sh
./gradlew :chronicles:high-five:boot:installDist
docker build -t l2nx/game-server chronicles/high-five/boot   # login: :login:boot:installDist, login/boot
```

Operator guide: [docs/public/en/operations.md](docs/public/en/operations.md). A load-test stack (login, game, database,
Prometheus and the harness in containers) is the Compose profile `load`; see
[docs/runbooks/load-baseline.md](docs/runbooks/load-baseline.md).

## Goals

- **A ready-made build.** Anyone who wants to run a server gets one, with L2NX integration out of the box. Without
  platform credentials it runs as a plain emulator.
- **Community development.** The engine is maintained in the open.
- **A reference implementation for education and research,** as Mobius positions itself.

## Principles

**Minimum custom code, maximum reuse of industry standards.** Where an established library, framework default or
convention covers the job, nx-l2 uses it as is instead of writing its own: Spring Boot defaults, standard Actuator
endpoints and Micrometer metric names, Log4j2, Liquibase, Testcontainers. Custom code is written only for what is
specific to Lineage 2, and every departure from a standard is a recorded decision in the spec.

## Roadmap

Where the engine migration of [spec 003](docs/specs/003-engine-core/spec.md#6-migration) stands. States: **done**
(landed on `main`, its gate holds), **in progress** (partly landed, open issues listed), **next** (the next item of
the near-term track), **later** (not started), **frozen** (not started until its trigger is measured, dashed). Every step with its evidence and open issues:
[roadmap.md](docs/specs/003-engine-core/roadmap.md). Both are updated when a step changes state.

### Stages

Arrows are the dependencies of spec 003 §6; a dotted arrow is a conditional or acceptance dependency. Stages 3–10
are the project stages of [spec 001 §11](docs/specs/001-project-design.md#11-stages).

```mermaid
flowchart TB
    S3["Stage 3: PostgreSQL"]
    S4["Stage 4: Netty network, first slice"]
    E0["E0: load harness, E6 gate"]
    E1["E1: metrics, legacy baseline"]
    E2["E2: identity, UUIDv7 and wire handles"]
    E3["E3: value transactions, ledger, outbox"]
    E4["E4: JDBC off game threads, write-behind"]
    E5["E5: GameClock and RNG"]
    E6A["E6 part 1: cutover to the world loop"]
    E6B["E6 part 2: locks removed, single writer"]
    E6G["E6 acceptance: load-crowd-pvp gate"]
    E7["E7: subsystems on deadlines and periodic systems"]
    E8["E8: replication phase, view events"]
    E9["E9: global services, reflections and olympiad partitions"]
    E10["E10: feature slices, beans instead of getInstance"]
    E11["E11: data-oriented hot paths"]
    S5["Stage 5: L2NX built in"]
    S6["Stage 6: public test server"]
    S7["Stage 7: Geo SPI and nx-physics"]
    S8["Stage 8: the 557 client over HF content"]
    S9["Stage 9: Essence, shared core"]
    S10["Stage 10: Interlude"]
    X4["Edge gateway, scale-out"]
    X21["Parallel open world"]

    S3 --> E2
    E2 --> E3
    E2 --> E4
    S4 --> E0
    S3 --> E6A
    S4 --> E6A
    E1 --> E6A
    E5 --> E6A
    E6A --> E6B
    E0 -.-> E6G
    E6A -.-> E6G
    E4 -.->|"if the gate fails with JDBC on the loop"| E6G
    E6A --> E7
    E6A --> E8
    E6A --> E9
    S4 --> E10
    E7 --> E11
    E8 --> E11
    E7 -.->|"movement"| S7
    E8 --> S8
    E10 --> S8
    S5 --> S6
    S8 --> S9
    S9 --> S10
    E8 --> X4
    E6G -.->|"if one partition exceeds its budget"| X21

    classDef done fill:#d3f2dc,stroke:#2f8a4a,color:#14361f
    classDef progress fill:#fde9c4,stroke:#b7791f,color:#4a3006
    classDef next fill:#d6e6fb,stroke:#2f66b3,color:#0f2a52
    classDef later fill:#ececec,stroke:#8a8a8a,color:#3a3a3a
    classDef frozen fill:#ffffff,stroke:#8a8a8a,stroke-dasharray:4 3,color:#3a3a3a

    class S3,E1,E2,E5,E6A,E6G done
    class S4,E0,E3,E4,E6B,E7,E10,S7 progress
    class E8,E11,S5,S6,S8,S9,S10,X4,X21 later
    class E9 frozen
```

### Near-term track

The work in front of the public test server (stage 6), owner decision of 2026-12-20: what guards data and stability
goes first, the rest of the engine track waits until players are on it. E9 is frozen until a load run shows the world
pass over budget. Details: [roadmap.md](docs/specs/003-engine-core/roadmap.md#track-to-the-public-test-server).

```mermaid
flowchart TB
    A["#161: single writer D7–D9, static data, handlers, AI, scripts"]
    O["#261: ownership check at the entry points, assertion inside methods"]
    B["#69: E4 managers and runtime reads off the world loop"]
    C["#155: E3 trade, stores, warehouses, freight, auction, multisell, crafting"]
    D["#68: E0 closes"]
    H["#88, #89, #93, #94: login and network hardening"]
    S6["Stage 6: public test server"]
    L["After launch: one slice at a time, E10 + E8 + E7"]

    O --> A
    A --> S6
    B --> S6
    C --> S6
    D --> S6
    H --> S6
    S6 --> L

    classDef progress fill:#fde9c4,stroke:#b7791f,color:#4a3006
    classDef next fill:#d6e6fb,stroke:#2f66b3,color:#0f2a52
    classDef later fill:#ececec,stroke:#8a8a8a,color:#3a3a3a

    class A,B,D,O progress
    class C,H next
    class S6,L later
```

## Layout

The target layout; the repository has `libs/boot`, `libs/database`, `libs/gslink`, `libs/logging`,
`libs/network`, `libs/password`, `libs/protocol-p557`,
`engine/core`, `engine/geo`, `engine/mail`, `login/`, `chronicles/high-five/` and `tools/load/`. The wire protocols (opcodes, packet
codecs, keys, ciphers) are the `l2-protocol-*` artifacts of [nx-gs-adapter](https://github.com/l2nx/nx-gs-adapter).

```
libs/          infrastructure with no Lineage 2 knowledge: boot, database, gslink (login-link transport), logging, network, password hashing, telemetry
engine/        mechanics shared by every chronicle: geo, L2NX adapter host, shared core, mail
login/         one login server for every chronicle
chronicles/    one self-contained directory per chronicle: server, scripts, datapack, boot
tools/         data preparation from the operator's own client; load/: the load harness (spec 009)
```

Details: [spec 001 §4](docs/specs/001-project-design.md#4-module-layout).

## License

The project license is [Apache 2.0](LICENSE). Licenses are assigned per file, following the
[REUSE](https://reuse.software) specification; every license text in use is in [LICENSES/](LICENSES):

- new and rewritten files: Apache 2.0;
- files taken from L2J Mobius keep their upstream license, MIT or GPLv3.

While any GPLv3 file remains in a build, that build as a whole is distributed under GPLv3. GPLv3 files are rewritten
over time, so that the whole build becomes free to distribute and modify in any way. `libs/` and `engine/` hold no GPLv3
code at all.

## Disclaimer

nx-l2 is an independent, non-commercial project for education, research and interoperability testing. It is not
affiliated with, endorsed or sponsored by any game publisher; all trademarks belong to their owners. The repository
contains no game client, no client assets, no geodata and no decompiled or leaked code. See [LEGAL.md](LEGAL.md).

## Contact

- Questions: [n1rmata@l2nx.app](mailto:n1rmata@l2nx.app)
- Takedown and legal notices: [support@l2nx.app](mailto:support@l2nx.app), subject "Notice"
  ([procedure](LEGAL.md#7-notice-and-takedown))
- Security vulnerabilities: [security@l2nx.app](mailto:security@l2nx.app)

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).
