# Load testing animations

Sources of the animated diagrams on the load testing page. The outputs are
`docs/public/{en,ru}/load-testing-{capacity,flow}.svg`.

**Never hand-edit the outputs.** Change a template, a strings file or `generate.py`, then regenerate; `--check`
catches outputs that drifted from their sources.

| File                | Role                                                                                  |
| ------------------- | ------------------------------------------------------------------------------------- |
| `capacity.svg.tmpl` | capacity run: world loop pass p99 per level against the pass budget, two runs         |
| `flow.svg.tmpl`     | a load run: load bots, the real client protocol, the servers, meters, report and gate |
| `strings.en.json`   | English texts, including `<title>` and `<desc>`                                       |
| `strings.ru.json`   | Russian texts, same keys                                                              |
| `generate.py`       | the measured values, timelines and layout checks of these scenes                      |
| `../svgkit.py`      | shared with the other generators: tokens, font subsetting, chips, output checks, CLI  |

## Regenerate

Same requirements as the [Zero-Tick generator](../zero-tick/README.md#regenerate): Python 3.10+ with the packages
of `../zero-tick/requirements.txt` and a `node_modules` holding the two fontsource packages.

```sh
.venv/bin/python -I docs/diagrams/load-testing/generate.py --fonts ../nx-dev-web/node_modules
.venv/bin/python -I docs/diagrams/load-testing/generate.py --fonts ../nx-dev-web/node_modules --check
```

The checks are those of the Zero-Tick generator plus a width check of every label against its slot.

## Design decisions

Palette, fonts and motion follow the [Zero-Tick generator](../zero-tick/README.md#design-decisions); the subsets are
exposed under the neutral family names `LT Head` and `LT Text`. The chart values are the measured ones of
[load-baseline-log.md](../../runbooks/load-baseline-log.md#results) and change only with a new measured run there. Colours:
grey is the earlier run, turquoise the later run and the load bots, amber the pass budget, violet the meters, green
the capacity and a passed gate.

| Animation | Loop | Timeline                                                                                                                                                                        | Reduced motion                     |
| --------- | ---- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------- |
| capacity  | 9 s  | the 2026-11-09 levels appear one every 0.45 s from 0.4 s, the 2026-11-10 levels one every 0.5 s from 4.05 s, the capacity marker at 5.75 s                                      | 7.5 s: both runs and the capacity  |
| flow      | 9 s  | load bots act on seeded schedules, actions and broadcasts travel the lanes, passes light, meters reach Prometheus at 2.2, 3.7 and 5.2 s, the report at 6.0 s, the gate at 6.7 s | 7.6 s: the whole run with its gate |
