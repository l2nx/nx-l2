## Purpose

Where the settings of a server come from, which source wins, and what happens when one is wrong. What a single setting does belongs to the capability it changes.

Parent: `game/configuration`

## ADDED Requirements

### Requirement: One order of sources

A setting SHALL have a default in the distribution. A value in `config/application.yaml` SHALL win over the default, and an environment variable over both.

#### Scenario: Nothing is set

- **WHEN** the operator has written nothing
- **THEN** the server runs with the defaults, and they are the values the documentation gives

#### Scenario: Set twice

- **WHEN** the port for clients stands in `config/application.yaml` and in an environment variable
- **THEN** the server listens on the port of the environment variable

### Requirement: A mistake stops the start

The server MUST NOT start with a setting it does not understand. It SHALL name the setting, the value and what is expected before it opens a port or touches the database.

#### Scenario: A bad value

- **WHEN** a setting has a value outside of what it allows
- **THEN** the server does not start and names the setting and the value

#### Scenario: A misspelt name

- **WHEN** `config/application.yaml` holds a name under `l2nx` that no setting has
- **THEN** the server does not start and names it

### Requirement: A file that has moved is not ignored

While a settings file whose keys have moved lies in `config/`, the server MUST NOT start. It SHALL list each value of the file that differs from the one we shipped, with the new name of the setting.

#### Scenario: An old file with a value of the operator

- **WHEN** `config/Server.ini` lies there and `MaximumOnlineUsers` differs from the shipped value
- **THEN** the server does not start, and the message gives the new name and the value to write there

#### Scenario: An old file as we shipped it

- **WHEN** the old file holds only shipped values
- **THEN** the server does not start, and the message says that the file can be deleted

### Requirement: A reload takes all or nothing

When a game master reloads the configuration, the server SHALL put all reloadable settings in place at one moment, or none of them when one is wrong. A setting that only the start reads SHALL keep its value, and the game master SHALL be told that it needs a start.

#### Scenario: One bad value

- **WHEN** two settings are changed and one of them has a bad value
- **THEN** both keep their old values, and the game master reads which one is wrong

#### Scenario: A setting of the start

- **WHEN** the port for clients is changed and the configuration is reloaded
- **THEN** the port stays, and the game master reads that it needs a start
