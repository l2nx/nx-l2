# The settings of the game server's host move to Spring Boot configuration

## Why

- The game server has two systems of configuration: `application.yaml` for its database, network and logs, and 62 `.ini` files with 1,374 keys for everything else. The login server has only the first.
- An `.ini` file hides mistakes. A bad value and a misspelt key are ignored with a line in the log, and 132 of 1,129 compared keys have another default in the code than in the file: whoever deletes a line gets another server.
- This change builds the frame and moves the first three files. The other 59 follow in it, one subsystem at a time.

## What Changes

- `Server.ini`, `GeoEngine.ini` and `Development.ini` go. Their 50 keys are properties under `l2nx.game.*`, `l2nx.geo.*` and `l2nx.development.*`, with the names of the login server where it has the same setting. The default is the value of the file we ship.
- A bad value, or a name under `l2nx` that no setting has, stops the start and is named.
- A file that has moved and still lies in `config/` stops the start. The message lists every value in it that differs from ours, with its new name.
- `//reload config` reads moved settings as well, all or none of them.

## Impact

- **Operators:** the three files are to be carried over by hand once; the message of the start says what. Any setting can come from an environment variable, which a container needs.
- **Code:** `ServerConfig` keeps what is no setting: the id the login server gave, the addresses of `ipconfig.xml`, the chat filter. `DevelopmentConfig` and `GeoEngineConfig` go.
- **Players, protocol, database:** none.

## Out of scope

- The other 59 files: a change of their own for each group ([#17](https://github.com/l2nx/nx-l2/issues/17)).
- `hexid.txt`, `ipconfig.xml`, `chatfilter.txt` and the XML files in `config/`: they hold state and lists, no settings.
- A program that converts the old files.
