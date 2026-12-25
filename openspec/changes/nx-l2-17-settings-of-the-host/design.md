# Design

> 🤖 Machine decision, 2026-12-25: decisions 1, 3, 4 and 5 are open questions of #17, answered here so that work can begin. Not validated by a human.

## Decisions

1. **New names in kebab-case, by what they set, not the Mobius names.** `GameserverPort` becomes `l2nx.game.client.port`, as `l2nx.login.client` has it. Rejected: the old names, since they do not say where a setting belongs, and a property cannot be grouped by them.
2. **One immutable record for each concern, checked by Bean Validation.** What a bean needs and only the start reads is an ordinary `@ConfigurationProperties` bean.
3. **What code asks for in play is held by a `Setting<T>`,** a constant next to its record: `HARDWARE_ID.get()` is one read of a field. The field is `volatile`: the world loop writes it at the start and at a reload, and Netty threads and background tasks read it as well. A reader that needs two values of one record takes the record once, or a reload may come between them.
   `Setting` is a passage, not the goal. A bean gets a record that only the start reads through its constructor. Of a reloadable one it would keep the old copy after a reload, so it takes a `Supplier` of the record there, and a rule forbids the record itself. The static constant is only for a reader that no bean reaches yet, and goes with the last such reader. Rejected: passing records through constructors at once (503 files); a map by type, which is a lookup in hot code; mutable static fields as now.
4. **A reload binds everything first and assigns afterwards,** in one pass of the world loop, through the `Reload` that shops and access rights use. A bad file changes nothing, and nothing has to be put back. Boot's `Binder` reads the files again. Rejected: Spring Cloud's refresh scope, a new dependency that replaces beans under running code.
   Reloadable is what is asked in play and could be reloaded before: templates of names, characters of an account, players online, hardware id, the entry in the server list, development. The rest needs a start: addresses, port, folders, geodata, the restart.
5. **An old file stops the start.** Rejected: a warning, since a server that runs with other rates than its owner has set is the worst outcome, and nobody reads the log of a start that worked; reading both, since then two places are true.
   The table of old and new names with our old values is one resource. The check, the message and the page for operators come from it. An entry goes when the major version after its move is out.
6. **An unknown name stops the start,** also in a group that nothing binds: every name under `l2nx` in the operator's file has to be claimed by a record. Environment variables are only checked within a known group, since a machine may have others. Our libraries and starters declare groups too (`l2nx.network`, `l2nx.persistence`, `l2nx.gslink`), so the check reads the metadata that Boot's annotation processor puts into every jar. Rejected: asking the context for its beans, since one behind a condition is missing and its settings would count as unknown; a list of our own. A setting read by `@Value` is described in `additional-spring-configuration-metadata.json`. What stands below a list or a map is the operator's and is not checked. Tried on the packed distribution, where the classpath is made of jars.
7. **A game master's switch is not a setting.** The commands of the server list keep what they change as state of their own, which a reload does not touch until the next start. `//debug packets` changes the level of the loggers `packets.*`, which an operator sets by `logging.level`: whether packets are written is a matter of the log and has no setting of ours. Rejected: a switch of our own, one more state that network threads read.
8. **A page that tells a number of a setting names the setting,** as `%l2nx.olympiad.match.buffs%`. The pages are filled when they are loaded and again in the pass in which a reload changes the settings, so showing a page costs nothing more. The names a page may use are a closed list, and an unknown one stops the start. Where a fixed text of the client tells the number, the setting stays and its description says so. Rejected: the number as a constant, since owners of servers do change such rules; values handed over by each script, since many pages are opened by code that knows nothing of them.
9. **One level of a clan for every clan hall that is fought for,** `l2nx.clan-hall-siege.min-clan-level`, at the registration and at the entry.
   > 🤖 Machine decision, 2026-12-25: "above Clan level 3" on the pages of Rainbow Springs is read as written, from level 4, as the entry worked already. Not validated by a human.
10. **A setting lives in the slice whose rule it changes,** not under the name of its old file: `Player.ini` became groups of `teleport`, `loot`, `party` and others. Such a file moves by parts. While it is read, only the keys that have moved from it stop the start.
11. **A default may differ from the file we shipped, and then the start says so** with the old value to keep. The first is the most adena one can hold.
    > 🤖 Machine decision, 2026-12-25: 99,900,000,000 as in the official game, instead of the 3,000,000,000,000,000 of the shipped file. Who holds more keeps it. Not validated by a human.
12. **A chance in the settings is the number of rolls out of a hundred.** `l2nx.combat.perfect-block: 10` stops 10 blows of 100; the old comparison made it 9.
    > 🤖 Machine decision, 2026-12-25: the comparison follows the setting, instead of the setting being told as 9. Not validated by a human.
13. **Times of single skills are one table, without a switch,** `l2nx.skill.times`: empty for none. The old file held 105 durations that were switched off. An owner who had switched them on is told at the start where they go now; the load stand has them in the profile `long-buffs`.
14. **Waits of a clan are times, not whole days,** `l2nx.clan`: `36h` is a value too. The client names some of them in its own messages (a day, 10 days, 15 members); the setting stays and its description says what the client says. The page of the clan master takes its numbers from the settings.
15. **Percentages of the strength of raid bosses and pets stay percentages.** As factors, a value of 150 copied from the old file would make a boss a hundred times stronger than meant.
16. **When the slaves, the prisoners and the servitors of Hellbound come back is data of their leaders.** The old file set it for 16 minions over data that said never. The setting `l2nx.monster.minions.respawn` is empty and still goes before the data.
17. **The patience of a raid boss is a number of turns.** The old file called it seconds; the server always counted turns.
18. **The first number of a list against higher monsters is for the smallest gap of levels.** The old code took the second one for a gap of 2, so the first was never used and players hit monsters of level 78 and above with less than the setting said: 60 percent instead of 70 at a gap of 2.
    > 🤖 Machine decision, 2026-12-25: the reason is the description of the setting in the old file; there is no official source for the numbers. Not validated by a human.
19. **Which changes of items are logged is one choice and a list,** `l2nx.audit.items` (none, valuable, all) and `l2nx.audit.listed-items`. Of the three switches of the old file two worked without the first one, against their description, and two at once meant both kinds. The list beside the choice can say all of that.
20. **Rights for everybody are set by the profile `load-seed` as a property,** no longer by a class that switched them on after the start.
21. **A server that goes down is a state of its own in the server list.** When the shutdown is called off, the list shows again what stood there before, by the settings or by a command. Before, the command had to write into the setting for that.
22. **Everybody may report bots again from noon on,** `l2nx.bot-reports.points-at: 12:00`. The client tells a player without points that they come back every day at noon (`YOU_HAVE_USED_ALL_AVAILABLE_POINTS_POINTS_ARE_RESET_EVERYDAY_AT_NOON`), and we cannot change its text. The shipped file said midnight.
    > 🤖 Machine decision, 2026-12-25: the word of the client goes before that of the file, which was no source. Not validated by a human.
23. **A row for each level is data, one rule of the server is a setting.** What a clan hall, a fortress and a castle rent and improve stands in `data/ResidenceFunctions.xml`: the fee beside what it gives, and the grades of the halls that offer it. The old file told the fee of "level 3", a `switch` in the code what that was, and the menus a third list. Read at the start only, as the castles are. Rejected: lists in the settings, where one number left out would shift all the others.

## Proof

- For each moved key a test reads the last shipped `.ini` by the old reader and the new defaults, and finds the same value. It goes with the old reader.
- The start is tried with an old file, a bad value and an unknown name; the reload with a good and a bad file.

## Open questions

None.
