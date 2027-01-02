---
title: Settings of the game server
description: Every setting of the nx-l2 game server under l2nx, its default and what it does.
---

All settings of the game server that stand in `config/application.yaml`; where else one can be set, and what a mistake
does, is told in [operations](/core/operations/#configuration). Whoever sets nothing gets the defaults.

Each group has the beginning of the names as its title: `client.port` under `l2nx.game` is `l2nx.game.client.port`. A
time has its unit, such as `500ms`, `30s`, `5m`, `6h` or `7d`. A list is written with commas or as a list of YAML.

## l2nx.admin

`//reload config` changes these while the server runs.

What game masters may do.

| Setting                  | Default | Meaning                                                                                                                                             |
| ------------------------ | ------- | --------------------------------------------------------------------------------------------------------------------------------------------------- |
| `rights-for-everybody`   | `false` | whether every character has all the rights of the highest access level. Never on a server that others can reach: any player could then take it over |
| `hero-glow`              | `false` | whether they glow like heroes                                                                                                                       |
| `item-conditions`        | `true`  | whether the conditions of an item hold for them too                                                                                                 |
| `skill-conditions`       | `true`  | whether the conditions of a skill hold for them too                                                                                                 |
| `bound-items`            | `false` | whether they may drop and exchange items that are bound to their owner                                                                              |
| `leaving-fights`         | `true`  | whether they may restart or leave the game in the middle of a fight                                                                                 |
| `named-in-announcements` | `false` | whether an announcement ends with the name of who made it                                                                                           |
| `target-skills`          | `false` | whether they have the special skills for one target from the entry on                                                                               |
| `aura-skills`            | `false` | whether they have the special skills for everybody around from the entry on; with one of the two `//switch_gm_buffs` changes between them           |
| `dialog-paths`           | `true`  | whether the chat tells them which file a dialog comes from                                                                                          |
| `speed-by-haste`         | `false` | whether `//gmspeed` does the same as `//superhaste`                                                                                                 |

### entry

What one has from the first moment, each only if the access level allows the command for it.

| Setting              | Default | Meaning                                                                                                                         |
| -------------------- | ------- | ------------------------------------------------------------------------------------------------------------------------------- |
| `entry.hidden`       | `true`  | invisible, invulnerable and silent at once, whatever the next three say; the answers to commands come as lines of the chat then |
| `entry.invulnerable` | `true`  | nothing hurts one                                                                                                               |
| `entry.invisible`    | `true`  | nobody sees one                                                                                                                 |
| `entry.silent`       | `false` | nobody can whisper to one                                                                                                       |
| `entry.weightless`   | `false` | the bag never slows one down; not together with hidden                                                                          |
| `entry.listed`       | `false` | in the list of game masters that players can ask for                                                                            |

## l2nx.ai

Read at the start.

What monsters do by themselves.

| Setting         | Default | Meaning                                            |
| --------------- | ------- | -------------------------------------------------- |
| `think-cadence` | `1s`    | how often each of them thinks, a multiple of 50 ms |

## l2nx.attribute

`//reload config` changes these while the server runs.

Elemental attributes of weapons and armor. What `//setconfig` has set holds until the server stops, whatever is written here.

### chance

In percent, for one of each kind.

| Setting          | Default | Meaning               |
| ---------------- | ------- | --------------------- |
| `chance.stone`   | `50`    | also of a rough ore   |
| `chance.crystal` | `30`    | the next better kind  |
| `chance.jewel`   | `20`    | better than a crystal |
| `chance.energy`  | `10`    | the best              |

## l2nx.audit

`//reload config` changes these while the server runs.

What the server writes to the files of `log` besides what it always writes.

| Setting          | Default | Meaning                                                                                                                                                                 |
| ---------------- | ------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `chat`           | `false` | what players say, to `chat.log`                                                                                                                                         |
| `items`          | `none`  | the items whose every change goes to `item.log`; valuable are Adena and what can be worn (`none`, `valuable`, `all`)                                                    |
| `listed-items`   | none    | ids of items whose changes go there as well                                                                                                                             |
| `item-enchants`  | `false` | every scroll used on an item, to `enchant-items.log`                                                                                                                    |
| `skill-enchants` | `false` | every enchantment of a skill, to `enchant-skills.log`                                                                                                                   |
| `game-masters`   | `false` | every command of a game master and every item one makes, changes or destroys, to `gmaudit.log`; commands that give or take values are always written, to `gmvalues.log` |

## l2nx.augmentation

`//reload config` changes these while the server runs.

Augmenting: a life stone gives an item options.

| Setting            | Default                                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | Meaning                                                                                                                                                |
| ------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `weapons-by-table` | `true`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             | whether the chances for weapons are those of `retailchances.xml` and of `colors`, as in the official game, or those of `own`; a change needs a restart |
| `jewelry-by-table` | `true`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             | whether the chances for jewelry are those of `retailchances_accessory.xml`; a change needs a restart                                                   |
| `refused-items`    | `6656, 6657, 6658, 6659, 6660, 6661, 6662, 8191, 10170, 10314, 13740, 13741, 13742, 13743, 13744, 13745, 13746, 13747, 13748, 14592, 14593, 14594, 14595, 14596, 14597, 14598, 14599, 14600, 14664, 14665, 14666, 14667, 14668, 14669, 14670, 14671, 14672, 14801, 14802, 14803, 14804, 14805, 14806, 14807, 14808, 14809, 15282, 15283, 15284, 15285, 15286, 15287, 15288, 15289, 15290, 15291, 15292, 15293, 15294, 15295, 15296, 15297, 15298, 15299, 16025, 16026, 21712, 22173, 22174, 22175` | ids of items nobody can augment, besides hero, shadow, common and time-limited ones                                                                    |
| `pvp-items`        | `false`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | whether PvP items can be augmented                                                                                                                     |
| `tradable`         | `false`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | whether an augmented item can be traded, sold and dropped                                                                                              |
| `destroyable`      | `true`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             | whether an augmented item can be destroyed and crystallized                                                                                            |

### colors

How often the second option is yellow, blue, purple or red, in this order, in percent: 100 together. Purple and red ones always give a skill.

| Setting             | Default        | Meaning                      |
| ------------------- | -------------- | ---------------------------- |
| `colors.no-grade`   | `55, 35, 7, 3` | for a life stone of no grade |
| `colors.mid-grade`  | `55, 35, 7, 3` | for one of the middle grade  |
| `colors.high-grade` | `55, 35, 7, 3` | for one of the high grade    |
| `colors.top-grade`  | `55, 35, 7, 3` | for one of the top grade     |

### own

In percent.

| Setting             | Default | Meaning                                                 |
| ------------------- | ------- | ------------------------------------------------------- |
| `own.base-stat`     | `1`     | that a weapon without a skill gets STR, CON, INT or MEN |
| `own.jewelry-skill` | `0`     | that jewelry gets a skill                               |

### own.skill

That a weapon gets a skill.

| Setting                | Default | Meaning                      |
| ---------------------- | ------- | ---------------------------- |
| `own.skill.no-grade`   | `15`    | for a life stone of no grade |
| `own.skill.mid-grade`  | `30`    | for one of the middle grade  |
| `own.skill.high-grade` | `45`    | for one of the high grade    |
| `own.skill.top-grade`  | `60`    | for one of the top grade     |

### own.glow

That a weapon glows.

| Setting               | Default | Meaning                      |
| --------------------- | ------- | ---------------------------- |
| `own.glow.no-grade`   | `0`     | for a life stone of no grade |
| `own.glow.mid-grade`  | `40`    | for one of the middle grade  |
| `own.glow.high-grade` | `70`    | for one of the high grade    |
| `own.glow.top-grade`  | `100`   | for one of the top grade     |

## l2nx.autoplay

Read at the start.

A character hunts by itself while its player is there: `.play` opens the menu.

| Setting          | Default      | Meaning                                                                  |
| ---------------- | ------------ | ------------------------------------------------------------------------ |
| `enabled`        | `false`      | whether it can                                                           |
| `uses-potions`   | `true`       | whether it drinks the potion the player has chosen                       |
| `uses-skills`    | `true`       | whether it uses the skills the player has chosen                         |
| `uses-items`     | `true`       | whether it uses the items the player has chosen                          |
| `resumes`        | `false`      | whether who left the game while hunting goes on at the next entry        |
| `assists-leader` | `false`      | whether a member of a party attacks what its leader attacks              |
| `short-range`    | `600`        | in which it looks for monsters, when the player has chosen the short one |
| `long-range`     | `1400`       | the other one                                                            |
| `premium-only`   | `false`      | whether only premium accounts may; needs the premium system              |
| `never-skills`   | `42`         | ids of skills the menu does not offer                                    |
| `never-items`    | none         | ids of items the menu does not offer                                     |
| `left-items`     | `8190, 8689` | ids of items it does not pick up; as shipped the two cursed weapons      |
| `greeting`       | none         | a line for who enters the game, nothing for none                         |

## l2nx.autoplay.potions

Read at the start.

A character drinks potions by itself: `.apon` and `.apoff`.

| Setting       | Default | Meaning                                 |
| ------------- | ------- | --------------------------------------- |
| `enabled`     | `false` | whether it can                          |
| `in-olympiad` | `false` | whether also in a match of the Olympiad |
| `min-level`   | `1`     | of a character that may                 |

### hp

When its HP are low.

| Setting    | Default                  | Meaning                                                                 |
| ---------- | ------------------------ | ----------------------------------------------------------------------- |
| `hp.below` | `70`                     | so many percent                                                         |
| `hp.items` | `1540, 1539, 1061, 1060` | ids of the potions, the first one that is in the bag; none turns it off |

### cp

When its CP are low.

| Setting    | Default      | Meaning                                                                 |
| ---------- | ------------ | ----------------------------------------------------------------------- |
| `cp.below` | `70`         | so many percent                                                         |
| `cp.items` | `5592, 5591` | ids of the potions, the first one that is in the bag; none turns it off |

### mp

When its MP are low.

| Setting    | Default | Meaning                                                                 |
| ---------- | ------- | ----------------------------------------------------------------------- |
| `mp.below` | `70`    | so many percent                                                         |
| `mp.items` | `728`   | ids of the potions, the first one that is in the bag; none turns it off |

## l2nx.birthday

`//reload config` changes these while the server runs.

The mail a character gets on the day it was made, each year.

| Setting   | Default                                                                                                                                                                                                                                          | Meaning                                                                   |
| --------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------- |
| `gift`    | `22187`                                                                                                                                                                                                                                          | the id of the item in it                                                  |
| `subject` | `Happy Birthday!`                                                                                                                                                                                                                                | of the mail                                                               |
| `text`    | `Hello Adventurer!! Seeing as you're one year older now, I thought I would send you some birthday cheer :) Please find your birthday pack attached. May these gifts bring you joy and happiness on this very special day.\n\nSincerely, Alegria` | of the mail; $c1 stands for the name of the character and $s1 for its age |

## l2nx.block-checker

`//reload config` changes these while the server runs.

Handy's Block Checker on Fantasy Isle.

| Setting    | Default | Meaning                                                         |
| ---------- | ------- | --------------------------------------------------------------- |
| `enabled`  | `true`  | whether it is played; read at the start                         |
| `min-team` | `2`     | players each side needs at least                                |
| `fair`     | `true`  | whether players are moved until both sides have the same number |

## l2nx.bot-reports

`//reload config` changes these while the server runs.

The button by which players report a bot.

| Setting     | Default | Meaning                                                                                                                                                    |
| ----------- | ------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `enabled`   | `true`  | whether it works; one that begins needs a restart                                                                                                          |
| `points-at` | `12:00` | so late in the day everybody may report again as often as a day allows; a new time holds from the next day on. The client tells players that it is at noon |
| `pause`     | `30m`   | between two reports of a player, and of an address                                                                                                         |
| `own-clan`  | `false` | whether players may report members of their own clan                                                                                                       |

## l2nx.captcha

Read at the start.

Against bots: who has killed enough monsters reads a code from a picture and types it in.

| Setting                 | Default | Meaning                                                   |
| ----------------------- | ------- | --------------------------------------------------------- |
| `enabled`               | `false` | whether anybody is asked                                  |
| `kills`                 | `100`   | more than so many monsters                                |
| `kills-spread`          | `50`    | so many kills later at most, by chance                    |
| `kills-forgotten-after` | `1d`    | without a kill the count begins again                     |
| `answer-within`         | `1m`    | the time for the answer, all attempts together            |
| `attempts`              | `2`     | with a wrong code, the last of them brings the punishment |
| `punishment`            | `town`  | of who fails (`town`, `kick`, `jail`, `ban`)              |

### jail

When that is the punishment.

| Setting        | Default | Meaning                                                                                 |
| -------------- | ------- | --------------------------------------------------------------------------------------- |
| `jail.length`  | `2m`    | 0 for ever                                                                              |
| `jail.doubles` | `false` | whether each further time within 24 hours of the last one is twice as long, up to a day |

## l2nx.character.creation

`//reload config` changes these while the server runs.

New characters.

| Setting | Default                                    | Meaning                        |
| ------- | ------------------------------------------ | ------------------------------ |
| `races` | `human, elf, dark-elf, orc, dwarf, kamael` | that a new character may be of |
| `adena` | `0`                                        | it begins with                 |
| `level` | `1`                                        | it begins at                   |
| `sp`    | `0`                                        | skill points it begins with    |

### place

One place for all of them, in the coordinates of the world. As shipped it is Giran.

| Setting         | Default  | Meaning                             |
| --------------- | -------- | ----------------------------------- |
| `place.enabled` | `false`  | whether new characters appear there |
| `place.x`       | `83020`  | to the east                         |
| `place.y`       | `147880` | to the south                        |
| `place.z`       | `-3469`  | height                              |

## l2nx.character.deletion

`//reload config` changes these while the server runs.

What becomes of a character its player deletes.

| Setting | Default | Meaning                                                                    |
| ------- | ------- | -------------------------------------------------------------------------- |
| `after` | `7d`    | it is gone for good, until then the player can take it back; 0 for at once |

## l2nx.character.offline-play

Read at the start.

A character goes on hunting by itself after its player has left: `.offlineplay`. Needs `l2nx.autoplay`.

| Setting         | Default | Meaning                                                                 |
| --------------- | ------- | ----------------------------------------------------------------------- |
| `enabled`       | `false` | whether it can                                                          |
| `restored`      | `true`  | whether it is back after a restart of the server                        |
| `premium-only`  | `false` | whether only premium accounts may; needs the premium system             |
| `ends-at-death` | `true`  | whether it leaves the game when it dies                                 |
| `ends-at-login` | `false` | whether it leaves the game when another character of the account enters |
| `greeting`      | none    | a line for who enters the game, nothing for none                        |

### look

How others know it.

| Setting                   | Default  | Meaning                                                           |
| ------------------------- | -------- | ----------------------------------------------------------------- |
| `look.changes-name-color` | `true`   | whether the name gets another color                               |
| `look.name-color`         | `808080` | in hexadecimal, blue first, then green and red                    |
| `look.visual-effects`     | none     | one of them by chance is shown on the character, nothing for none |

## l2nx.chat

`//reload config` changes these while the server runs.

What players say to each other.

| Setting     | Default  | Meaning                                                                                                 |
| ----------- | -------- | ------------------------------------------------------------------------------------------------------- |
| `min-level` | `0`      | the lowest level that may speak in the general channel and shout; 0 for everybody. Trade takes level 20 |
| `shout`     | `region` | whom a shout reaches (`region`, `server`, `game-masters-only`, `nobody`)                                |
| `trade`     | `region` | whom the trade channel reaches (`region`, `server`, `game-masters-only`, `nobody`)                      |

### word-filter

The words of `config/chatfilter.txt` are replaced in what is said.

| Setting                   | Default | Meaning                   |
| ------------------------- | ------- | ------------------------- |
| `word-filter.enabled`     | `false` | whether it is done        |
| `word-filter.replacement` | `^_^`   | what stands there instead |

## l2nx.chat.commands

Read at the start.

Commands of players that the official game does not have.

| Setting       | Default | Meaning                                                                                                               |
| ------------- | ------- | --------------------------------------------------------------------------------------------------------------------- |
| `online`      | `false` | `.online` tells how many players are in the game                                                                      |
| `experience`  | `false` | `.expoff` and `.expon`: a player gains no experience for a while. While this is off, nobody's experience is held back |
| `server-time` | `false` | `/time` tells the time of the server too, and not only that of the game                                               |

## l2nx.chat.moderation

`//reload config` changes these while the server runs.

Chat bans by voiced commands.

| Setting    | Default | Meaning                                                            |
| ---------- | ------- | ------------------------------------------------------------------ |
| `commands` | `true`  | `.banchat` and `.unbanchat`, for those whose access level has them |

## l2nx.clan

`//reload config` changes these while the server runs.

Clans and what they wait for.

| Setting                       | Default | Meaning                                                                                                                     |
| ----------------------------- | ------- | --------------------------------------------------------------------------------------------------------------------------- |
| `join-after`                  | `1d`    | for who has left a clan or was expelled, and for a clan that has expelled until it takes somebody in; the client says a day |
| `create-after`                | `10d`   | for who has led a clan that is dissolved; the client says 10 days                                                           |
| `dissolved-after`             | `7d`    | from the request of the leader on, who can take it back until then                                                          |
| `dissolution-again-after`     | `7d`    | from one request of the leader until the next one, also when the first was taken back; the client says seven days           |
| `members-for-war`             | `15`    | in each of the two clans at least; the client says 15                                                                       |
| `war-again-after`             | `5d`    | from the end of a war until either of the two clans can declare one on the other; the client says 5 days                    |
| `new-leader-at-once`          | `false` | whether a new leader takes over when named, or with the daily reset of Wednesday                                            |
| `members-take-from-warehouse` | `false` | whether others than the leader may, if they have the right to use the warehouse                                             |
| `takes-circlets-back`         | `true`  | whether the circlet of a castle goes when the clan loses the castle or the player leaves the clan                           |

### alliance

Alliances of clans. The client says a day for each of the waits.

| Setting                            | Default | Meaning                                                                  |
| ---------------------------------- | ------- | ------------------------------------------------------------------------ |
| `alliance.clans`                   | `3`     | at most, with the one that leads it                                      |
| `alliance.join-after-leaving`      | `1d`    | for a clan that has left one                                             |
| `alliance.join-after-expulsion`    | `1d`    | for a clan that was expelled from one                                    |
| `alliance.accept-after-expelling`  | `1d`    | for the alliance that has expelled a clan, until it takes another one in |
| `alliance.create-after-dissolving` | `1d`    | for the clan that has led one                                            |

### reputation

Points of reputation, which a clan has from level 5 on. The village masters tell their players most of these numbers.

| Setting                         | Default | Meaning                                                                         |
| ------------------------------- | ------- | ------------------------------------------------------------------------------- |
| `reputation.castle-taken`       | `1500`  | in a siege; from another clan no more than that one had                         |
| `reputation.castle-lost`        | `3000`  | in a siege                                                                      |
| `reputation.castle-defended`    | `750`   | in a siege                                                                      |
| `reputation.fortress-taken`     | `200`   | in a siege                                                                      |
| `reputation.fortress-lost`      | `0`     | in a siege                                                                      |
| `reputation.ballista`           | `30`    | for each one destroyed in a fortress                                            |
| `reputation.kill`               | `1`     | in a war, taken from the other clan                                             |
| `reputation.hero`               | `1000`  | for each member who becomes one                                                 |
| `reputation.festival-won`       | `200`   | for each member of the party with the highest score in the Festival of Darkness |
| `reputation.blood-alliance`     | `500`   | for one of them                                                                 |
| `reputation.ten-blood-oaths`    | `200`   | for ten of them                                                                 |
| `reputation.hundred-epaulettes` | `20`    | for a hundred Knight's Epaulettes                                               |
| `reputation.royal-guard`        | `5000`  | what the clan pays for one                                                      |
| `reputation.order-of-knights`   | `10000` | what the clan pays for one                                                      |
| `reputation.order-reinforced`   | `5000`  | what the clan pays for 25 members in an order instead of 10                     |

### reputation.academy

The earlier a member has joined the academy, the more it brings.

| Setting                    | Default | Meaning                         |
| -------------------------- | ------- | ------------------------------- |
| `reputation.academy.most`  | `650`   | who joined at level 16 or below |
| `reputation.academy.least` | `190`   | who joined at level 39          |

## l2nx.clan-hall

`//reload config` changes these while the server runs.

Clan halls. What their functions cost stands in `data/ResidenceFunctions.xml`.

| Setting             | Default | Meaning                                                                         |
| ------------------- | ------- | ------------------------------------------------------------------------------- |
| `magic-costs-no-mp` | `false` | whether the manager of a hall gives its supplementary magic without spending MP |

## l2nx.clan-hall-siege

`//reload config` changes these while the server runs.

The battle for a clan hall that is won and not bought.

| Setting          | Default | Meaning                            |
| ---------------- | ------- | ---------------------------------- |
| `min-clan-level` | `4`     | for a clan that wants to take part |
| `max-attackers`  | `500`   | clans that may register            |
| `flags-per-clan` | `1`     | headquarters a clan may put up     |

### fame

For who stands in the battle.

| Setting         | Default | Meaning                        |
| --------------- | ------- | ------------------------------ |
| `fame.enabled`  | `false` | whether there is any           |
| `fame.amount`   | `0`     | each time                      |
| `fame.interval` | `0s`    | between two times, 0 for never |

## l2nx.class-balance

`//reload config` changes these while the server runs.

Factors for single classes of players. Each setting takes a line for each class, such as `archmage: 1.1`; a class that is not named has 1. The servitors and pets of a player count for its class.

| Setting         | Default | Meaning                                                      |
| --------------- | ------- | ------------------------------------------------------------ |
| `healing`       | none    | how much a skill of the class heals, unless it takes an item |
| `skill-mastery` | none    | the chance of a skill mastery                                |
| `reuse`         | none    | the time until a skill can be cast again                     |
| `xp`            | none    | experience for a kill                                        |
| `sp`            | none    | skill points for a kill                                      |

### pvp

Against players, their servitors and their pets.

### pvp.magic

Spells.

| Setting                     | Default | Meaning                                  |
| --------------------------- | ------- | ---------------------------------------- |
| `pvp.magic.damage`          | none    | the class does                           |
| `pvp.magic.defence`         | none    | of the class against it                  |
| `pvp.magic.critical-chance` | none    | how often a hit of the class is critical |
| `pvp.magic.critical-damage` | none    | the class does with a critical hit       |

### pvp.physical-skill

Other skills.

| Setting                              | Default | Meaning                                  |
| ------------------------------------ | ------- | ---------------------------------------- |
| `pvp.physical-skill.damage`          | none    | the class does                           |
| `pvp.physical-skill.defence`         | none    | of the class against it                  |
| `pvp.physical-skill.critical-chance` | none    | how often a hit of the class is critical |
| `pvp.physical-skill.critical-damage` | none    | the class does with a critical hit       |

### pvp.attack

Blows without a skill.

| Setting                      | Default | Meaning                                  |
| ---------------------------- | ------- | ---------------------------------------- |
| `pvp.attack.damage`          | none    | the class does                           |
| `pvp.attack.defence`         | none    | of the class against it                  |
| `pvp.attack.critical-chance` | none    | how often a hit of the class is critical |
| `pvp.attack.critical-damage` | none    | the class does with a critical hit       |

### pvp.blow

The deadly skills of a dagger, such as Mortal Blow; Backstab is one of the other skills.

| Setting            | Default | Meaning                 |
| ------------------ | ------- | ----------------------- |
| `pvp.blow.damage`  | none    | the class does          |
| `pvp.blow.defence` | none    | of the class against it |

### pvp.energy

Skills that spend Force.

| Setting              | Default | Meaning                 |
| -------------------- | ------- | ----------------------- |
| `pvp.energy.damage`  | none    | the class does          |
| `pvp.energy.defence` | none    | of the class against it |

### pve

Against monsters.

### pve.magic

Spells.

| Setting                     | Default | Meaning                                  |
| --------------------------- | ------- | ---------------------------------------- |
| `pve.magic.damage`          | none    | the class does                           |
| `pve.magic.defence`         | none    | of the class against it                  |
| `pve.magic.critical-chance` | none    | how often a hit of the class is critical |
| `pve.magic.critical-damage` | none    | the class does with a critical hit       |

### pve.physical-skill

Other skills.

| Setting                              | Default | Meaning                                  |
| ------------------------------------ | ------- | ---------------------------------------- |
| `pve.physical-skill.damage`          | none    | the class does                           |
| `pve.physical-skill.defence`         | none    | of the class against it                  |
| `pve.physical-skill.critical-chance` | none    | how often a hit of the class is critical |
| `pve.physical-skill.critical-damage` | none    | the class does with a critical hit       |

### pve.attack

Blows without a skill.

| Setting                      | Default | Meaning                                  |
| ---------------------------- | ------- | ---------------------------------------- |
| `pve.attack.damage`          | none    | the class does                           |
| `pve.attack.defence`         | none    | of the class against it                  |
| `pve.attack.critical-chance` | none    | how often a hit of the class is critical |
| `pve.attack.critical-damage` | none    | the class does with a critical hit       |

### pve.blow

The deadly skills of a dagger, such as Mortal Blow; Backstab is one of the other skills.

| Setting            | Default | Meaning                 |
| ------------------ | ------- | ----------------------- |
| `pve.blow.damage`  | none    | the class does          |
| `pve.blow.defence` | none    | of the class against it |

### pve.energy

Skills that spend Force.

| Setting              | Default | Meaning                 |
| -------------------- | ------- | ----------------------- |
| `pve.energy.damage`  | none    | the class does          |
| `pve.energy.defence` | none    | of the class against it |

## l2nx.combat

`//reload config` changes these while the server runs.

How blows and spells are reckoned.

| Setting                        | Default | Meaning                                                                                                                                          |
| ------------------------------ | ------- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| `hit-interrupts`               | `cast`  | the drawing of a bow, the casting of a skill, or both (`bow`, `cast`, `all`)                                                                     |
| `magic-can-fail`               | `true`  | whether a spell does less, or nothing, to who resists it                                                                                         |
| `magic-success-by-skill-level` | `true`  | whether the level of the skill counts for that, where it has one, or that of its caster                                                          |
| `shield-takes-from-damage`     | `false` | whether a shield takes its defence off the damage, or adds it to the defence                                                                     |
| `perfect-block`                | `10`    | in percent, of the blows a shield can stop; such a blow does nothing                                                                             |
| `bow-by-distance`              | `false` | whether a bow does less from up close and more from afar                                                                                         |
| `falling-hurts`                | `true`  | whether a deep fall takes HP                                                                                                                     |
| `drowning`                     | `true`  | whether players run out of breath under water                                                                                                    |
| `debuffs-resisted`             | `true`  | whether what the target has against a debuff makes it shorter, down to half of its time, or it always lasts as long as the data of the skill say |

### random-damage

What does a little more or less damage each time, as the weapon says, or always the same.

| Setting                         | Default | Meaning         |
| ------------------------------- | ------- | --------------- |
| `random-damage.blows`           | `true`  | without a skill |
| `random-damage.physical-skills` | `true`  | by weapon       |
| `random-damage.spells`          | `true`  | magic           |

### landing-chance

The limits for debuffs and other effects on an enemy, of skills whose data say none.

| Setting                | Default | Meaning    |
| ---------------------- | ------- | ---------- |
| `landing-chance.least` | `10`    | in percent |
| `landing-chance.most`  | `90`    | in percent |

## l2nx.combat.higher-monsters

`//reload config` changes these while the server runs.

What a player loses against a monster of the upper levels that is above its own level. Each list is by the gap of levels, and its last number holds for every larger gap. Raid bosses and their minions are left out.

| Setting                 | Default                 | Meaning                                                         |
| ----------------------- | ----------------------- | --------------------------------------------------------------- |
| `damage-from-level`     | `78`                    | of the monster on; 99 for no such rule                          |
| `damage`                | `0.7, 0.6, 0.6, 0.55`   | of a blow, 0.7 for 70 percent                                   |
| `critical-damage`       | `0.75, 0.65, 0.6, 0.58` | of a critical blow                                              |
| `skill-damage`          | `0.8, 0.7, 0.65, 0.62`  | of a skill, also of a spell                                     |
| `resistance-from-level` | `78`                    | of the monster on; 99 for no such rule                          |
| `resistance`            | `2.5, 3.0, 3.25, 3.5`   | so many times as often a spell fails, from a gap of 3 levels on |

## l2nx.community-board

`//reload config` changes these while the server runs.

The community board of the client.

| Setting               | Default    | Meaning                                                                                                                           |
| --------------------- | ---------- | --------------------------------------------------------------------------------------------------------------------------------- |
| `enabled`             | `true`     | whether it opens                                                                                                                  |
| `first-page`          | `_bbshome` | the command of the page it opens with                                                                                             |
| `in-peace-zones-only` | `false`    | whether it opens only in towns and other zones of peace                                                                           |
| `never-in-combat`     | `true`     | whether its services and shops refuse who fights, duels, casts, is dead, has a private store or plays in the Olympiad or an event |
| `never-with-karma`    | `true`     | whether it opens for nobody with karma                                                                                            |

### custom

Another first page, with shops and services. All of them need `custom.enabled`.

| Setting           | Default | Meaning                                          |
| ----------------- | ------- | ------------------------------------------------ |
| `custom.enabled`  | `false` | whether there is one                             |
| `custom.currency` | `57`    | the item that pays for the services; 57 is adena |
| `custom.shops`    | `true`  | whether it has shops                             |

### custom.teleports

Takes a player to a place.

| Setting                    | Default                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | Meaning                                                                              |
| -------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------ |
| `custom.teleports.enabled` | `true`                                                                                                                                                                                                                                                                                                                                                                                                                                                                             | whether it does                                                                      |
| `custom.teleports.price`   | `0`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                | of one, 0 for free                                                                   |
| `custom.teleports.places`  | `Giran 82698 148638 -3473, Aden 147450 27064 -2208, Goddard 147725 -56517 -2780, Rune 44070 -50243 -796, Dion 18748 145437 -3132, Oren 82321 55139 -1529, Gludio -14225 123540 -3121, Schuttgart 87358 -141982 -1341, Heine 111115 219017 -3547, Gludin -83063 150791 -3133, Hunters 116589 76268 -2734, TalkingIsland -82687 243157 -3734, Dwarven 116551 -182493 -1525, Orc -44211 -113521 -241, DarkElven 12428 16551 -4588, Elven 45873 49288 -3064, Kamael -116934 46616 368` | `Giran 82698 148638 -3473`: the name that the page has in its links, then x, y and z |

### custom.buffs

Gives buffs to a player and its servitor.

| Setting                   | Default                                                                                                                  | Meaning                                            |
| ------------------------- | ------------------------------------------------------------------------------------------------------------------------ | -------------------------------------------------- |
| `custom.buffs.enabled`    | `true`                                                                                                                   | whether it does                                    |
| `custom.buffs.price`      | `0`                                                                                                                      | of each, 0 for free                                |
| `custom.buffs.skills`     | `1077, 1240, 1086, 1032, 1073, 1036, 1035, 1068, 1040, 1044, 1182, 1191, 1033, 1189, 1392, 1393, 1303, 1059, 1242, 1268` | it can give, and no others, whatever a page offers |
| `custom.buffs.shows-cast` | `false`                                                                                                                  | whether the client shows how each is cast          |

### custom.heal

Restores the HP, MP and CP of a player and its servitor.

| Setting               | Default | Meaning            |
| --------------------- | ------- | ------------------ |
| `custom.heal.enabled` | `true`  | whether it does    |
| `custom.heal.price`   | `0`     | of one, 0 for free |

### custom.premium

Sells days of premium.

| Setting                        | Default   | Meaning                                       |
| ------------------------------ | --------- | --------------------------------------------- |
| `custom.premium.enabled`       | `false`   | whether it does; needs `l2nx.premium.enabled` |
| `custom.premium.currency`      | `57`      | the item that pays for them; 57 is adena      |
| `custom.premium.price-per-day` | `1000000` | how many of it                                |

## l2nx.couple

Read at the start.

Two players become engaged by `.engage`, marry at the wedding priest in Goddard and part by `.divorce`.

| Setting               | Default     | Meaning                                                                              |
| --------------------- | ----------- | ------------------------------------------------------------------------------------ |
| `enabled`             | `false`     | whether they can                                                                     |
| `price`               | `250000000` | of a wedding in Adena, for each of the two                                           |
| `punishes-infidelity` | `true`      | whether somebody who is married and proposes to another one is punished              |
| `same-sex`            | `false`     | whether two of the same sex can marry                                                |
| `formal-wear`         | `true`      | whether both have to wear it at the wedding                                          |
| `divorce-percent`     | `20`        | of the Adena in the bag, which goes to the other one when somebody leaves a marriage |

### teleport

To the other one, by `.gotolove`.

| Setting              | Default | Meaning                       |
| -------------------- | ------- | ----------------------------- |
| `teleport.enabled`   | `true`  | whether there is one          |
| `teleport.price`     | `50000` | in Adena                      |
| `teleport.cast-time` | `1m`    | during which one stands still |

## l2nx.crafting

`//reload config` changes these while the server runs.

Making things by recipes.

| Setting             | Default | Meaning                                                                  |
| ------------------- | ------- | ------------------------------------------------------------------------ |
| `enabled`           | `true`  | whether players can                                                      |
| `in-combat`         | `false` | whether they can while they fight                                        |
| `masterwork`        | `true`  | whether something rare can come out instead; more of the same always can |
| `masterwork-chance` | `1`     | so many times the chance of the recipe                                   |
| `dwarven-recipes`   | `50`    | the most a dwarf knows; skills add to them                               |
| `common-recipes`    | `50`    | the most common ones a player knows; skills add to them                  |
| `offers-kept`       | `false` | whether a workshop still knows its offers after a logout                 |

## l2nx.cursed-weapon

`//reload config` changes these while the server runs.

Zariche and Akamanah.

| Setting   | Default | Meaning                                         |
| --------- | ------- | ----------------------------------------------- |
| `enabled` | `true`  | whether they are in the game; read at the start |

## l2nx.death

`//reload config` changes these while the server runs.

What becomes of a player that has died.

| Setting                     | Default | Meaning                                                               |
| --------------------------- | ------- | --------------------------------------------------------------------- |
| `disconnects-after-an-hour` | `false` | of lying there                                                        |
| `costs-xp`                  | `true`  | whether a death costs experience, and a level when too little is left |

## l2nx.death-penalty

`//reload config` changes these while the server runs.

The Death Penalty, which weakens a player until it is taken away.

| Setting  | Default | Meaning                                                                                            |
| -------- | ------- | -------------------------------------------------------------------------------------------------- |
| `chance` | `20`    | in percent, that a death by a monster, or by a player while the dead one has karma, makes it worse |

## l2nx.development

`//reload config` changes these while the server runs.

For whoever works on the server, never for one with players.

| Setting          | Default | Meaning                                                  |
| ---------------- | ------- | -------------------------------------------------------- |
| `log-load-times` | `false` | how long each part of the start has taken                |
| `without-quests` | `false` | no script is loaded, the sieges of clan halls among them |
| `without-spawns` | `false` | no NPC appears                                           |
| `log-quests`     | `false` | each quest as it is loaded                               |
| `log-scripts`    | `false` | each script as it is loaded                              |

## l2nx.enchant

`//reload config` changes these while the server runs.

Enchanting weapons and armor.

| Setting                     | Default                                                                                                               | Meaning                                                                                                             |
| --------------------------- | --------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------- |
| `refused-items`             | `7816, 7817, 7818, 7819, 7820, 7821, 7822, 7823, 7824, 7825, 7826, 7827, 7828, 7829, 7830, 7831, 13293, 13294, 13296` | ids of items no scroll works on, besides those whose data say so                                                    |
| `over-enchanted-taken-away` | `true`                                                                                                                | whether players lose an item enchanted higher than any scroll can, with a line in the audit log; never game masters |

## l2nx.engine

Read at the start.

The world loop, on which the game runs.

| Setting                | Default | Meaning                                                                                                                                                                |
| ---------------------- | ------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `pass-min`             | `5ms`   | minimum distance from a pass to the next one run for queued input, which joins that pass; a due timer or periodic system runs on time and takes the queued input along |
| `pass-budget`          | `50ms`  | a pass longer than this is counted and logged with its phase breakdown                                                                                                 |
| `trigger-depth`        | `8`     | generations of same-pass work drained in the side-effect phase                                                                                                         |
| `packets-per-pass`     | `16`    | items one ready input source gives per pass                                                                                                                            |
| `deadline-budget`      | `25ms`  | timers fired in one pass may take this long together; the rest waits for the next pass, so a backlog of timers cannot hold back client input                           |
| `input-budget`         | `10ms`  | input run in one pass may take this long together, at least one item runs; the rest waits for the next pass                                                            |
| `blocked-pass-warning` | `2s`    | a pass running longer than this gets the loop thread's stack logged, once per multiple of this duration                                                                |
| `blocked-pass-exit`    | none    | a pass running longer than this exits the process; `null` keeps a blocked loop running                                                                                 |

## l2nx.entry-news

`//reload config` changes these while the server runs.

What a player reads first.

| Setting   | Default | Meaning                                                                                                |
| --------- | ------- | ------------------------------------------------------------------------------------------------------ |
| `enabled` | `false` | whether `data/html/servnews.htm` opens for everybody who enters the game, unless its clan has a notice |

## l2nx.experience

`//reload config` changes these while the server runs.

What players gather.

| Setting                  | Default      | Meaning                                                                                                     |
| ------------------------ | ------------ | ----------------------------------------------------------------------------------------------------------- |
| `most-sp`                | `2000000000` | skill points one can have, -1 for no limit; who has more keeps them, and gets no more                       |
| `most-xp-bonus`          | `3.5`        | vitality, recommendations and skills together multiply experience at most so many times, 0 for no limit     |
| `most-sp-bonus`          | `3.5`        | the same for skill points                                                                                   |
| `raid-bosses-with-bonus` | `false`      | whether vitality, recommendations and skills also raise what a raid boss gives; never for the greatest ones |

## l2nx.fake-death

`//reload config` changes these while the server runs.

A player that plays dead.

| Setting           | Default | Meaning                                                                      |
| ----------------- | ------- | ---------------------------------------------------------------------------- |
| `spared-after`    | `0s`    | it has got up: monsters do not attack it on sight for so long, 0 for no time |
| `loses-attackers` | `false` | whether those who had it as their target have none when it lies down         |
| `ends-when-hurt`  | `true`  | whether a blow makes it get up                                               |

## l2nx.fame

`//reload config` changes these while the server runs.

Fame of a player.

| Setting        | Default  | Meaning                                                  |
| -------------- | -------- | -------------------------------------------------------- |
| `enabled`      | `true`   | whether a siege gives any                                |
| `most`         | `100000` | a player can have; what is more is lost                  |
| `for-the-dead` | `true`   | whether who lies dead in the zone of a siege gets it too |

### castle

At the siege of a castle and in a territory war.

| Setting           | Default | Meaning           |
| ----------------- | ------- | ----------------- |
| `castle.interval` | `5m`    | between two times |
| `castle.amount`   | `125`   | each time         |

### fortress

At the battle for a fortress.

| Setting             | Default | Meaning           |
| ------------------- | ------- | ----------------- |
| `fortress.interval` | `5m`    | between two times |
| `fortress.amount`   | `31`    | each time         |

## l2nx.fishing

`//reload config` changes these while the server runs.

Fishing.

| Setting   | Default | Meaning                                           |
| --------- | ------- | ------------------------------------------------- |
| `enabled` | `true`  | whether players can fish; game masters always can |

### championship

The five who have the biggest fish of the week win a prize.

| Setting                   | Default                                  | Meaning                                             |
| ------------------------- | ---------------------------------------- | --------------------------------------------------- |
| `championship.enabled`    | `true`                                   | whether it is held; one that begins needs a restart |
| `championship.prize-item` | `57`                                     | the id of the item they win, 57 for Adena           |
| `championship.prizes`     | `800000, 500000, 300000, 200000, 100000` | how many of it, for the first to the fifth place    |

## l2nx.flood-protection

`//reload config` changes these while the server runs.

How long a client waits at least before it does the same again, 0 for no limit. What comes sooner is refused; game masters are not held back. Counted in ticks of 100 ms, a part of one as a whole.

| Setting            | Default   | Meaning                                                         |
| ------------------ | --------- | --------------------------------------------------------------- |
| `roll-dice`        | `4200ms`  | a throw of the dice                                             |
| `summon-by-item`   | `1600ms`  | a pet or a mount called by an item                              |
| `hero-voice`       | `10000ms` | a line of a hero to everybody                                   |
| `global-chat`      | `500ms`   | the shout and trade chat when it reaches everybody online       |
| `subclass`         | `2000ms`  | a change of the subclass                                        |
| `drop-item`        | `1000ms`  | an item laid on the ground                                      |
| `follow-link`      | `300ms`   | a link of a dialog or of the community board                    |
| `multisell`        | `1000ms`  | a list of a multisell                                           |
| `transaction`      | `1000ms`  | whatever else moves items or adena                              |
| `craft`            | `300ms`   | an item made by a recipe                                        |
| `character-select` | `3000ms`  | a character that enters the game                                |
| `item-auction`     | `900ms`   | a look at the item auction                                      |
| `player-action`    | `100ms`   | a click on an object, an attack, a skill to learn or to enchant |

## l2nx.fort-siege

Read at the start.

The battle for a fortress. The commanders and the flags of a fortress stand in `data/Forts.xml`.

| Setting                   | Default | Meaning                                                                                 |
| ------------------------- | ------- | --------------------------------------------------------------------------------------- |
| `length`                  | `1h`    | after which the fortress stays with who holds it                                        |
| `min-clan-level`          | `4`     | for a clan that registers                                                               |
| `max-attackers`           | `500`   | clans that may register                                                                 |
| `flags-per-clan`          | `1`     | headquarters an attacker may put up                                                     |
| `own-territory-only`      | `true`  | whether the owner of a castle may attack only the fortresses of its territory           |
| `barracks-restored-after` | `10m`   | the first commander has fallen, unless all of them have                                 |
| `merchant-back-after`     | `3h`    | the battle; while the Suspicious Merchant is there a clan can register for the next one |

## l2nx.fortress

`//reload config` changes these while the server runs.

What a clan has of its fortress, and how long.

| Setting            | Default | Meaning                                                                                                                                    |
| ------------------ | ------- | ------------------------------------------------------------------------------------------------------------------------------------------ |
| `tribute-every`    | `6h`    | how often the clan gets its Blood Oaths and, under a contract with a castle, pays and gets supplies; a change holds from the next owner on |
| `blood-oaths`      | `1`     | each time                                                                                                                                  |
| `tribute`          | `25000` | in Adena, for a fortress under a contract; a clan that cannot pay loses the contract                                                       |
| `max-supply-level` | `6`     | each tribute raises the supplies by one level; there are chests for 21                                                                     |
| `held-for`         | `7d`    | after which the rebels take the fortress back, 0 for never; an end instead of never holds from the next owner or start on                  |

## l2nx.freight

`//reload config` changes these while the server runs.

The freight: things a player sends to another character of the account.

| Setting | Default | Meaning                                     |
| ------- | ------- | ------------------------------------------- |
| `slots` | `200`   | the most things that wait for one character |
| `price` | `1000`  | Adena for each thing sent                   |

## l2nx.game.accounts

`//reload config` changes these while the server runs.

| Setting          | Default | Meaning                                   |
| ---------------- | ------- | ----------------------------------------- |
| `max-characters` | `7`     | 0 for no limit; High Five shows 7 at most |

## l2nx.game.client

Read at the start.

Where players connect.

| Setting | Default   | Meaning                                                                                    |
| ------- | --------- | ------------------------------------------------------------------------------------------ |
| `host`  | `0.0.0.0` | an address, no name: a name would need DNS at the start. High Five connects over IPv4 only |
| `port`  | `7777`    | 0 lets the system pick a free one; the login server is told the one that is open           |

## l2nx.game.datapack

Read at the start.

The data files of the game.

| Setting             | Default | Meaning                                                                   |
| ------------------- | ------- | ------------------------------------------------------------------------- |
| `folder`            | `.`     | the one that holds `data`                                                 |
| `parse-in-parallel` | `false` | a shorter start for more load on the processor                            |
| `checks-pages`      | `true`  | whether the log names dialogs that hold other letters than those of ASCII |

### custom

The folders named `custom`, for changes that an update of ours does not touch.

| Setting            | Default | Meaning                                                                                             |
| ------------------ | ------- | --------------------------------------------------------------------------------------------------- |
| `custom.npcs`      | `true`  | whether `data/stats/npcs/custom` is read; without them no player events, weddings or borrowed looks |
| `custom.skills`    | `true`  | whether `data/stats/skills/custom` is read                                                          |
| `custom.items`     | `true`  | whether `data/stats/items/custom` is read                                                           |
| `custom.exchanges` | `true`  | whether `data/multisell/custom` is read                                                             |
| `custom.shops`     | `true`  | whether `data/buylists/custom` is read                                                              |

## l2nx.game.hardware-id

`//reload config` changes these while the server runs.

What a client says about the computer it runs on. Only a modified client sends it.

| Setting       | Default | Meaning                                                                 |
| ------------- | ------- | ----------------------------------------------------------------------- |
| `enabled`     | `false` | whether anybody is asked for it                                         |
| `required`    | `false` | who sends none has to leave                                             |
| `max-players` | `0`     | of one computer, 0 for no limit; a limit makes the hardware id required |
| `fresh`       | `false` | it has to come at every entry, one from an earlier entry does not count |
| `check-delay` | `5s`    | after the entry, the time the client has to send it                     |

## l2nx.game.listing

`//reload config` changes these while the server runs.

How the server list of the client shows this server. A game master changes it in play by command.

| Setting       | Default | Meaning                                                                                                                    |
| ------------- | ------- | -------------------------------------------------------------------------------------------------------------------------- |
| `types`       | `free`  | the labels of the server, several at once if needed (`normal`, `relax`, `test`, `no-label`, `restricted`, `event`, `free`) |
| `age`         | `0`     | 15 or 18; any other value shows as none                                                                                    |
| `brackets`    | `false` | whether [] stands before the name                                                                                          |
| `max-players` | `2000`  | in the game at once                                                                                                        |
| `gm-only`     | `false` | whether only accounts of game masters may enter                                                                            |

## l2nx.game.names

`//reload config` changes these while the server runs.

What a name must look like, besides the letters and digits the server allows anyway.

| Setting     | Default                                  | Meaning                                                                 |
| ----------- | ---------------------------------------- | ----------------------------------------------------------------------- |
| `character` | `.*`                                     | a regular expression, `"[A-Z][a-z]*"` for a capital first and no digits |
| `pet`       | `.*`                                     | the same for a pet                                                      |
| `clan`      | `.*`                                     | the same for a clan and its subunits                                    |
| `forbidden` | `annou, ammou, amnou, anmou, anou, amou` | parts of a name no new character may have, in any case of the letters   |

## l2nx.game.registration

Read at the start.

What this server asks the login server for the first time; afterwards it keeps the id it was given.

| Setting           | Default | Meaning                                              |
| ----------------- | ------- | ---------------------------------------------------- |
| `server-id`       | `1`     | also decides the name in the server list: 1 is Bartz |
| `accept-other-id` | `true`  | whether another id will do when this one is taken    |

## l2nx.game.restart.scheduled

Read at the start.

A restart by the clock of the server.

| Setting     | Default     | Meaning                                                                                            |
| ----------- | ----------- | -------------------------------------------------------------------------------------------------- |
| `enabled`   | `false`     | whether there is one                                                                               |
| `announced` | `false`     | whether a player is told the next one when they enter                                              |
| `countdown` | `10m`       | players see it before the restart                                                                  |
| `times`     | `08:00`     | of the day, in quotes: `"08:00, 20:00"`                                                            |
| `days`      | `wednesday` | empty for every day (`monday`, `tuesday`, `wednesday`, `thursday`, `friday`, `saturday`, `sunday`) |

## l2nx.game.restart.under-load

Read at the start.

A restart in ten minutes when too much of the machine is in use.

| Setting           | Default | Meaning                                                                                                          |
| ----------------- | ------- | ---------------------------------------------------------------------------------------------------------------- |
| `enabled`         | `false` | whether there is one                                                                                             |
| `cpu`             | `true`  | look at the processor of the whole machine                                                                       |
| `memory`          | `false` | look at the memory of the server                                                                                 |
| `wait-for-events` | `true`  | no restart during a siege, nor while a player fights a raid boss, in the Olympiad, at an event or in an instance |
| `percentage`      | `95`    | in use, above which the server restarts                                                                          |
| `interval`        | `1m`    | between two looks                                                                                                |

## l2nx.geo

Read at the start.

The ground the world stands on. Read once, when the world loads.

| Setting                | Default                             | Meaning                                                                                          |
| ---------------------- | ----------------------------------- | ------------------------------------------------------------------------------------------------ |
| `folder`               | `./data/geodata/`                   | of the geodata, below the datapack                                                               |
| `pathfinding`          | `true`                              | whether a way around an obstacle is searched                                                     |
| `search-areas`         | `100, 128, 192, 256, 320, 384, 500` | sides of the squares a way is searched in, in cells; one that needs a larger square is not found |
| `straightening-passes` | `3`                                 | at most so many over a way that is found                                                         |

### weights

What a step costs. The search takes the cheapest way.

| Setting              | Default | Meaning                   |
| -------------------- | ------- | ------------------------- |
| `weights.open`       | `0.5`   | on open ground            |
| `weights.near-wall`  | `2`     | next to a wall            |
| `weights.obstructed` | `3`     | onto an obstacle          |
| `weights.diagonal`   | `0.707` | diagonally on open ground |

## l2nx.geo.editor

`//reload config` changes these while the server runs.

The editor of the geodata for game masters.

| Setting  | Default    | Meaning                                                                      |
| -------- | ---------- | ---------------------------------------------------------------------------- |
| `folder` | `./saves/` | where the commands of a game master save changed geodata, below the datapack |

## l2nx.gracia

`//reload config` changes these while the server runs.

The three seeds of Gracia; the players are those of a command channel.

### destruction

The Seed of Destruction.

| Setting                   | Default | Meaning                     |
| ------------------------- | ------- | --------------------------- |
| `destruction.tiat-kills`  | `10`    | open the seed               |
| `destruction.open-for`    | `12h`   | how long it stays open then |
| `destruction.min-level`   | `75`    | of a player who enters      |
| `destruction.min-players` | `36`    | who enter together          |
| `destruction.max-players` | `45`    | who enter together          |

### infinity

The Seed of Infinity.

| Setting                     | Default  | Meaning                                                                                                                                                        |
| --------------------------- | -------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `infinity.cohemenes-kills`  | `10`     | end stage 1                                                                                                                                                    |
| `infinity.ekimus-kills`     | `5`      | end stage 2, and the seed is open for a day, which is stage 3                                                                                                  |
| `infinity.erosion-defences` | `10`     | that are won end stage 4                                                                                                                                       |
| `infinity.cycle-day`        | `monday` | stage 1 begins again, whatever the stage was; what has been counted in it stays (`monday`, `tuesday`, `wednesday`, `thursday`, `friday`, `saturday`, `sunday`) |
| `infinity.cycle-hour`       | `12`     | of that day, by the clock of the server                                                                                                                        |

### erosion-attack

The Hall of Erosion, to take it.

| Setting                      | Default | Meaning            |
| ---------------------------- | ------- | ------------------ |
| `erosion-attack.min-players` | `18`    | who enter together |
| `erosion-attack.max-players` | `27`    | who enter together |

### erosion-defence

The Hall of Erosion, to hold it. How many of the undead go on retail is not known. One of them kills a seed in 15 to 19 seconds, and one dead seed loses the run.

| Setting                           | Default | Meaning                                                                                 |
| --------------------------------- | ------- | --------------------------------------------------------------------------------------- |
| `erosion-defence.min-players`     | `18`    | who enter together                                                                      |
| `erosion-defence.max-players`     | `27`    | who enter together                                                                      |
| `erosion-defence.undead`          | `1`     | so many of them near a tumor that revives go to the nearest Unstable Seed of Generation |
| `erosion-defence.undead-interval` | `60s`   | as many go again after it, a day at most, while the tumor lives                         |

### heart-attack

The Heart of Infinity, to take it.

| Setting                    | Default | Meaning            |
| -------------------------- | ------- | ------------------ |
| `heart-attack.min-players` | `18`    | who enter together |
| `heart-attack.max-players` | `27`    | who enter together |

### heart-defence

The Heart of Infinity, to hold it.

| Setting                           | Default | Meaning                                                        |
| --------------------------------- | ------- | -------------------------------------------------------------- |
| `heart-defence.min-players`       | `18`    | who enter together                                             |
| `heart-defence.max-players`       | `27`    | who enter together                                             |
| `heart-defence.devourer-interval` | `60s`   | between two Soul Devourers that go to Ekimus, 12 hours at most |
| `heart-defence.devourer-delay`    | `10s`   | is added to it for each tumor that is dead, 2 hours at most    |
| `heart-defence.devourer-limit`    | `20`    | the run is lost with this one that reaches him                 |

## l2nx.grade-penalty

`//reload config` changes these while the server runs.

The penalty for equipment of a grade the player has not learnt to use.

| Setting   | Default | Meaning              |
| --------- | ------- | -------------------- |
| `enabled` | `true`  | whether there is any |

## l2nx.gslink

Read at the start.

GS-link settings both servers share; address, TLS and keepalive are Spring Boot's `spring.grpc.*`.

| Setting  | Default | Meaning                                                                                                                  |
| -------- | ------- | ------------------------------------------------------------------------------------------------------------------------ |
| `secret` | none    | shared by both servers, 32 characters or more, without which they do not start; sent as `authorization: Bearer <secret>` |

### reconnect-delay

Delay before the game server opens a new stream after one ended: `initial`, doubling up to `max`.

| Setting                   | Default | Meaning              |
| ------------------------- | ------- | -------------------- |
| `reconnect-delay.initial` | `1s`    | before the first try |
| `reconnect-delay.max`     | `30s`   | before any later one |

## l2nx.hellbound

`//reload config` changes these while the server runs.

The island of Hellbound.

| Setting         | Default | Meaning                                                         |
| --------------- | ------- | --------------------------------------------------------------- |
| `without-quest` | `false` | whether players may go there who have not done the quest for it |

## l2nx.inventory

`//reload config` changes these while the server runs.

What a player carries.

### slots

Skills add to them.

| Setting             | Default | Meaning                          |
| ------------------- | ------- | -------------------------------- |
| `slots.dwarf`       | `100`   | of a dwarf                       |
| `slots.others`      | `80`    | of every other race              |
| `slots.game-master` | `250`   | of a game master of any race     |
| `slots.quest-items` | `100`   | for quest items, which lie apart |

## l2nx.item

`//reload config` changes these while the server runs.

What holds for every item.

| Setting               | Default       | Meaning                                                                                              |
| --------------------- | ------------- | ---------------------------------------------------------------------------------------------------- |
| `max-adena`           | `99900000000` | in one bag, warehouse or vault, -1 for no limit; who holds more keeps it, and gets no more           |
| `every-piece`         | `true`        | whether a count of items that do not stack makes so many of them, in a bag and on the ground, or one |
| `destroying-anything` | `false`       | whether players can also destroy what the data of the items protect                                  |

## l2nx.item-auction

`//reload config` changes these while the server runs.

Auctions of items, held by an NPC.

| Setting          | Default | Meaning                                                                                                |
| ---------------- | ------- | ------------------------------------------------------------------------------------------------------ |
| `enabled`        | `true`  | whether they are held; one that begins needs a restart                                                 |
| `kept-for`       | `14d`   | so long after its beginning one that is over can be looked at                                          |
| `longer-per-bid` | `0s`    | so much longer it lasts when another player bids after the last of the usual extensions, 0 for no more |

## l2nx.item.transmog

Read at the start.

An NPC gives a weapon or a piece of armor the looks of another one the player has once had.

| Setting             | Default | Meaning                                                                        |
| ------------------- | ------- | ------------------------------------------------------------------------------ |
| `enabled`           | `false` | whether it does, and whether items show the looks they were given              |
| `shared-in-account` | `false` | whether the looks one character has collected are there for all of its account |
| `give-price`        | `0`     | in Adena, for new looks                                                        |
| `remove-price`      | `0`     | in Adena, for the own looks of the item again                                  |
| `never-items`       | none    | ids of items whose looks nobody collects                                       |

## l2nx.jail

`//reload config` changes these while the server runs.

The jail.

| Setting        | Default | Meaning                                                                             |
| -------------- | ------- | ----------------------------------------------------------------------------------- |
| `pvp`          | `false` | whether prisoners can fight each other; holds for who comes in from now on          |
| `closes-chat`  | `true`  | whether a prisoner can only speak to those around, and gets no whispers and no mail |
| `closes-trade` | `false` | whether a prisoner can drop, exchange, sell or mail no items                        |

## l2nx.karma

`//reload config` changes these while the server runs.

What a player with karma may do.

| Setting               | Default | Meaning                                                                                       |
| --------------------- | ------- | --------------------------------------------------------------------------------------------- |
| `attackable-in-peace` | `false` | whether others can attack such a player in a peace zone, and such a player one who has a flag |
| `uses-gatekeepers`    | `false` | whether gatekeepers teleport such a player                                                    |
| `teleports`           | `true`  | whether skills and items do                                                                   |
| `shops`               | `true`  | whether merchants and fishermen serve such a player                                           |
| `trades`              | `true`  | whether such a player trades with others and with a pet                                       |
| `uses-warehouses`     | `true`  | whether warehouses and the freight are open                                                   |

## l2nx.key-mapping

`//reload config` changes these while the server runs.

The keys a player has set in the client.

| Setting | Default | Meaning                                                          |
| ------- | ------- | ---------------------------------------------------------------- |
| `kept`  | `true`  | by the server, so that the player finds them on another computer |

## l2nx.languages

`//reload config` changes these while the server runs.

The languages a player may read the server in; their texts are in `data/lang`.

| Setting    | Default | Meaning                                                                                       |
| ---------- | ------- | --------------------------------------------------------------------------------------------- |
| `fallback` | `en`    | for a player who has not chosen; every protocol offers it                                     |
| `command`  | `true`  | `.lang`, by which a player changes the language; the question at the first entry needs it too |

### offered

For each client protocol, in the order a player sees them. The letters of all four were seen in an English client of 267 on a Windows with Russian; one without Cyrillic was not tried.

| Setting        | Default          | Meaning                     |
| -------------- | ---------------- | --------------------------- |
| `offered.p267` | `ru, en, uk, es` | to a client of High Five    |
| `offered.p557` | `ru, en, uk, es` | to a client of protocol 557 |

## l2nx.level

Read at the start.

Levels of players.

| Setting | Default | Meaning                                                                |
| ------- | ------- | ---------------------------------------------------------------------- |
| `last`  | `85`    | one a player can reach, 85 at most: there the table of experience ends |

## l2nx.loot

`//reload config` changes these while the server runs.

Who gets what a monster leaves, and what becomes of the things on the ground.

### auto

What goes into the bag by itself instead of onto the ground.

| Setting                | Default | Meaning                                                                                  |
| ---------------------- | ------- | ---------------------------------------------------------------------------------------- |
| `auto.monsters`        | `false` | what monsters leave                                                                      |
| `auto.raids`           | `false` | what raid bosses leave                                                                   |
| `auto.herbs`           | `false` | of any of them                                                                           |
| `auto.items`           | none    | ids of those that always do                                                              |
| `auto.stops-when-full` | `true`  | whether what a full bag has no room for is laid on the ground, or put in above the limit |

### raid-rights

The command channel that was the first to attack a raid boss has its loot for itself.

| Setting                    | Default | Meaning                   |
| -------------------------- | ------- | ------------------------- |
| `raid-rights.lasts`        | `15m`   | after its last attack     |
| `raid-rights.channel-size` | `45`    | players it needs at least |

### ground

What lies there. A lifetime of 0 is for ever.

| Setting                     | Default | Meaning                                                                                                                      |
| --------------------------- | ------- | ---------------------------------------------------------------------------------------------------------------------------- |
| `ground.players-drop`       | `true`  | whether players may lay something down; game masters always may                                                              |
| `ground.lifetime`           | `10m`   | of what a monster leaves, and of what a death takes from a player where no more may lie                                      |
| `ground.herb-lifetime`      | `1m`    | of herbs                                                                                                                     |
| `ground.laid-down-lifetime` | `7d`    | of what players lay down, whether the server runs or not                                                                     |
| `ground.lasting-items`      | none    | ids of those that never vanish                                                                                               |
| `ground.most-per-character` | `1000`  | things that one character may leave in the world; it can lay nothing more down then, 0 for no limit                          |
| `ground.most-per-region`    | `250`   | things of players in a square of 2048; nobody can lay more down there then, 0 for no limit                                   |
| `ground.monster-loot-saved` | `false` | whether what a monster leaves is there again after a restart, if it has lain for 30 seconds; what players lay down always is |

## l2nx.lottery

`//reload config` changes these while the server runs.

The lottery.

| Setting          | Default | Meaning                                                                                 |
| ---------------- | ------- | --------------------------------------------------------------------------------------- |
| `enabled`        | `true`  | whether it is held; one that begins needs a restart                                     |
| `first-prize`    | `50000` | Adena in the pot when nothing is left from the time before                              |
| `ticket-price`   | `2000`  | in Adena                                                                                |
| `share-of-five`  | `0.6`   | of the pot, for all together who have five right numbers; 0.6 is 60 percent             |
| `share-of-four`  | `0.2`   | the same for four right numbers                                                         |
| `share-of-three` | `0.2`   | the same for three right numbers. The three shares together are 1 at most               |
| `prize-of-fewer` | `200`   | in Adena, for each ticket with one or two right numbers; never more than a ticket costs |

## l2nx.mail

Read at the start.

The postbox rules; the defaults are the retail values.

| Setting           | Default | Meaning                                                                   |
| ----------------- | ------- | ------------------------------------------------------------------------- |
| `enabled`         | `true`  | whether there is a postbox                                                |
| `max-attachments` | `8`     | items one letter may carry                                                |
| `mailbox-limit`   | `240`   | letters in the inbox and in the sent box, each                            |
| `expiry`          | `360h`  | how long a letter stays                                                   |
| `cod-expiry`      | `12h`   | the same for a letter whose receiver has to pay                           |
| `send-interval`   | `10s`   | minimum time between two sends of a character; zero sends without a pause |
| `expiry-poll`     | `1m`    | how often expired letters are looked for                                  |

### attachments

Items that travel with a letter.

| Setting                       | Default | Meaning                                                                 |
| ----------------------------- | ------- | ----------------------------------------------------------------------- |
| `attachments.enabled`         | `true`  | whether any may                                                         |
| `attachments.peace-zone-only` | `true`  | attachment actions (send, receive, return, cancel) only in a peace zone |
| `attachments.deny-in-combat`  | `false` | whether somebody in a fight cannot send or take them                    |
| `attachments.deny-when-dead`  | `false` | whether somebody dead cannot send or take them                          |

### fee

What the sender pays, in adena.

| Setting              | Default | Meaning        |
| -------------------- | ------- | -------------- |
| `fee.base`           | `100`   | for the letter |
| `fee.per-attachment` | `1000`  | for each item  |

## l2nx.manor

`//reload config` changes these while the server runs.

The manor: lords have crops grown and buy them. New times hold from the next change on.

| Setting       | Default | Meaning                                                                       |
| ------------- | ------- | ----------------------------------------------------------------------------- |
| `enabled`     | `true`  | whether there is one; one that begins needs a restart                         |
| `changes-at`  | `20:00` | so late in the day the plans of the lords for the next period come into force |
| `maintenance` | `6m`    | so long after that nobody can deal with the manor                             |
| `approved-at` | `04:30` | so late in the day the plans for the next period are fixed                    |

## l2nx.monster

`//reload config` changes these while the server runs.

How monsters find their prey, how far they follow it, and what is left of them.

### aggression

Whom a monster attacks on sight.

| Setting                        | Default | Meaning                                                                  |
| ------------------------------ | ------- | ------------------------------------------------------------------------ |
| `aggression.in-peace-zones`    | `true`  | whether also who stands in a peace zone                                  |
| `aggression.max-range`         | `450`   | at most, whatever its data say; taken when the data of the NPCs are read |
| `aggression.stays-at-the-dead` | `false` | whether it keeps to a player it has killed, or looks for the next one    |
| `aggression.hunted-by-guards`  | `false` | whether guards attack monsters that attack on sight                      |

### leash

How far from its place a monster goes. Grand bosses follow no such rule.

| Setting                 | Default | Meaning                                                               |
| ----------------------- | ------- | --------------------------------------------------------------------- |
| `leash.drift`           | `300`   | by itself, with nobody to fight                                       |
| `leash.enabled`         | `false` | whether one that has followed a player too far gives up and goes back |
| `leash.range`           | `2000`  | too far for a monster; a spawn can have a longer one of its own       |
| `leash.raid-bosses`     | `false` | the same as enabled, for raid bosses                                  |
| `leash.raid-boss-range` | `4000`  | too far for a raid boss                                               |
| `leash.in-instances`    | `false` | whether the rule holds in instances too                               |
| `leash.restores-life`   | `true`  | whether who gives up has all its HP and MP again                      |

### corpse

How long a dead monster lies there, in whole seconds.

| Setting                  | Default | Meaning                                                                      |
| ------------------------ | ------- | ---------------------------------------------------------------------------- |
| `corpse.time`            | `7s`    | unless its data say another one; taken when the data of the NPCs are read    |
| `corpse.spoiled-longer`  | `10s`   | so much more for one that is spoiled or sown                                 |
| `corpse.unusable-before` | `2s`    | so long before it vanishes no skill that needs a corpse works on it any more |

### minions

Those that come with a leader.

| Setting                        | Default | Meaning                                                                                                                   |
| ------------------------------ | ------- | ------------------------------------------------------------------------------------------------------------------------- |
| `minions.respawn`              | none    | `22450: 30s` for minions of NPC 22450 that come back after 30 seconds, whatever the data of their leader say; 0 for never |
| `minions.go-with-their-leader` | `false` | whether they vanish when it dies; those of a raid boss always do                                                          |

## l2nx.monster-race

`//reload config` changes these while the server runs.

The race of the monsters in Dion.

| Setting   | Default | Meaning                                                               |
| --------- | ------- | --------------------------------------------------------------------- |
| `enabled` | `true`  | whether it is run and bets are taken; one that begins needs a restart |

## l2nx.monster.champions

`//reload config` changes these while the server runs.

Some monsters come into the world as champions, stronger and worth more. Never raid bosses, their minions or monsters of a quest.

| Setting        | Default    | Meaning                                                         |
| -------------- | ---------- | --------------------------------------------------------------- |
| `enabled`      | `false`    | whether there are any                                           |
| `chance`       | `5`        | of a monster to be one when it comes into the world, in percent |
| `min-level`    | `20`       | of a monster that may be one                                    |
| `max-level`    | `70`       | of a monster that may be one                                    |
| `in-instances` | `false`    | whether also in instances                                       |
| `passive`      | `false`    | whether they attack nobody first                                |
| `title`        | `Champion` | above their heads                                               |
| `aura`         | `true`     | whether they glow red                                           |

### strength

So many times what the monster has otherwise.

| Setting                    | Default | Meaning                   |
| -------------------------- | ------- | ------------------------- |
| `strength.hp`              | `8`     | how much it withstands    |
| `strength.hp-regeneration` | `1`     | how fast its HP come back |
| `strength.attack`          | `1`     | of its blows and spells   |
| `strength.attack-speed`    | `1`     | of its blows and spells   |

### rewards

The first five are so many times what the monster gives otherwise.

| Setting                     | Default  | Meaning                                                                                 |
| --------------------------- | -------- | --------------------------------------------------------------------------------------- |
| `rewards.experience`        | `8`      | and skill points                                                                        |
| `rewards.drop-chance`       | `8`      | of everything but adena                                                                 |
| `rewards.drop-amount`       | `1`      | of everything but adena                                                                 |
| `rewards.adena-chance`      | `1`      | of adena, in a quest of Ancient Adena too                                               |
| `rewards.adena-amount`      | `1`      | of adena, in a quest of Ancient Adena too                                               |
| `rewards.items`             | `6393x1` | given besides, `6393x1` for one of item 6393                                            |
| `rewards.items-from-lower`  | `0`      | how often a champion below the level of its killer gives these items, in percent        |
| `rewards.items-from-higher` | `100`    | how often any other one gives them, in percent                                          |
| `rewards.vitality`          | `false`  | whether the vitality of the killer counts too; that multiplies the experience once more |

## l2nx.mount

`//reload config` changes these while the server runs.

Where players may ride.

| Setting     | Default | Meaning                                                                                                                 |
| ----------- | ------- | ----------------------------------------------------------------------------------------------------------------------- |
| `in-sieges` | `false` | whether everybody rides on in the zone of a siege; otherwise only the lord of the castle does, on a strider or a wyvern |

### wyvern

When the wyvern managers exchange a strider for a wyvern.

| Setting            | Default | Meaning                                                                                 |
| ------------------ | ------- | --------------------------------------------------------------------------------------- |
| `wyvern.in-sieges` | `false` | whether they do it for every lord during a siege, and not only for the lord of a castle |
| `wyvern.always`    | `false` | whether nothing stops them: neither a siege nor the Seal of Strife in the hands of Dusk |

## l2nx.movement

Read at the start.

How often the position of who walks is worked out.

| Setting          | Default | Meaning               |
| ---------------- | ------- | --------------------- |
| `player-cadence` | `50ms`  | of a player           |
| `npc-cadence`    | `100ms` | of any other creature |

## l2nx.movement.keyboard

`//reload config` changes these while the server runs.

Walking by the keys.

| Setting   | Default | Meaning                                 |
| --------- | ------- | --------------------------------------- |
| `enabled` | `true`  | whether a player may, or only by clicks |

## l2nx.movement.talk-pause

`//reload config` changes these while the server runs.

A player who has just spoken to an NPC stands for a while.

| Setting | Default | Meaning                                       |
| ------- | ------- | --------------------------------------------- |
| `lasts` | `0s`    | so long, 0 for no pause; game masters walk on |

## l2nx.network

Read at the start.

The connections of the clients of a server.

| Setting                    | Default | Meaning                                                                                                                                                           |
| -------------------------- | ------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `transport`                | `auto`  | how the server talks to the system; `auto` is epoll on Linux and NIO elsewhere (`auto`, `epoll`, `nio`, `io-uring`)                                               |
| `worker-threads`           | `0`     | 0 takes half of the available processors, at most 8                                                                                                               |
| `max-frame`                | `16KB`  | the largest packet a client may send                                                                                                                              |
| `ping-interval`            | `30s`   | game server, once the account is accepted: a client that is silent so long gets a ping                                                                            |
| `ping-misses`              | `3`     | game server: so many pings in a row without an answer close the connection                                                                                        |
| `handshake-timeout`        | `10s`   | from the connection to the protocol version, on the login server to `AuthGameGuard`                                                                               |
| `auth-timeout`             | `60s`   | from the connection to an account that is accepted                                                                                                                |
| `inbound-queue-limit`      | `256`   | game server: packets of one client that may wait; with more the server reads no further until half have run                                                       |
| `packets-per-drain`        | `16`    | game server: packets of one client that run before it is the turn of the next                                                                                     |
| `max-concurrent-drains`    | `32`    | game server: clients whose packets run at the same time                                                                                                           |
| `write-buffer-low`         | `32KB`  | a slow client counts as recovered when less than this waits for it                                                                                                |
| `write-buffer-high`        | `128KB` | a client counts as slow when more than this waits for it                                                                                                          |
| `outbound-limit`           | `1MB`   | unsent bytes that close the connection                                                                                                                            |
| `flush-interval`           | `25ms`  | average time between two sends to one client in a crowd; longer saves processor time, shorter shows events sooner, and a client that gets few packets never waits |
| `slow-client-timeout`      | `10s`   | a client that stays slow so long is disconnected                                                                                                                  |
| `connections-per-ip`       | `10`    | open at once from one IPv4 address or one IPv6 /64                                                                                                                |
| `accept-per-ip-per-second` | `5`     | new ones in a second from one IPv4 address or one IPv6 /64                                                                                                        |
| `max-connections`          | `10000` | open at once in all                                                                                                                                               |
| `shutdown-quiet-period`    | `2s`    | at a stop: silence before the network threads end                                                                                                                 |
| `shutdown-timeout`         | `15s`   | at a stop: the most that each step of the network may take                                                                                                        |

### decode-error-limit

Game server: packets that cannot be read or that fail, more of which close the connection.

| Setting                     | Default | Meaning              |
| --------------------------- | ------- | -------------------- |
| `decode-error-limit.count`  | `10`    | so many are forgiven |
| `decode-error-limit.window` | `60s`   | within this time     |

### rate-limit

What one client may send. The server stops reading from who sends more, until it has caught up.

| Setting                          | Default | Meaning                                                                                          |
| -------------------------------- | ------- | ------------------------------------------------------------------------------------------------ |
| `rate-limit.paused-before-close` | `30s`   | how long a connection may stand paused for its rate within a minute; longer closes it as a flood |

### rate-limit.packets

A frame costs one packet. `per-second` is at most one per nanosecond, the fastest refill Bucket4j accepts.

| Setting                         | Default | Meaning                |
| ------------------------------- | ------- | ---------------------- |
| `rate-limit.packets.burst`      | `200`   | at once                |
| `rate-limit.packets.per-second` | `100`   | in a second, over time |

### rate-limit.bytes

A frame costs its length, the length header included.

| Setting                       | Default | Meaning                       |
| ----------------------------- | ------- | ----------------------------- |
| `rate-limit.bytes.burst`      | `256KB` | at once, at least `max-frame` |
| `rate-limit.bytes.per-second` | `64KB`  | in a second, over time        |

## l2nx.nevit

`//reload config` changes these while the server runs.

Nevit's Blessing: hunting and new levels earn points, enough of them bring the blessing.

| Setting            | Default | Meaning                                                                                                       |
| ------------------ | ------- | ------------------------------------------------------------------------------------------------------------- |
| `enabled`          | `true`  | whether there is any, and with it the bonus of recommendations                                                |
| `points-needed`    | `7200`  | the blessing comes with more than so many                                                                     |
| `blessing-lasts`   | `3m`    | so long                                                                                                       |
| `hunting-time`     | `4h`    | so much hunting in a day earns points                                                                         |
| `blessed-any-time` | `false` | whether the blessing also comes when the hunting time of the day is used up, and gives a new one when it ends |

## l2nx.npc

`//reload config` changes these while the server runs.

What players see of NPCs and may do to them.

| Setting                | Default | Meaning                                                                                                                                |
| ---------------------- | ------- | -------------------------------------------------------------------------------------------------------------------------------------- |
| `attackable`           | `true`  | whether a player can force an attack on an NPC whose data do not make it attackable                                                    |
| `stats-for-players`    | `false` | whether a click with shift shows its stats to everybody, or to game masters only                                                       |
| `level-shown`          | `false` | before the name of a monster                                                                                                           |
| `aggression-shown`     | `false` | whether a monster attacks on sight and calls its kind, before its name                                                                 |
| `crest-without-quest`  | `false` | whether the NPCs of a town show the crest of the clan that owns its castle at once, or when its lord has done the quest for it         |
| `random-enchant`       | `false` | a glow by chance on the weapon of every NPC, for the eye only                                                                          |
| `speeds-without-bonus` | `true`  | whether it walks and casts as fast as its data say, or gets the bonus of DEX and WIT as players do; holds for all only after a restart |

### idle

For the eye only: by chance between the two times, in whole seconds.

| Setting         | Default | Meaning                                 |
| --------------- | ------- | --------------------------------------- |
| `idle.shortest` | `5s`    | between two of these moves              |
| `idle.longest`  | `1m`    | between two of these moves; 0 for never |

### idle-monsters

For the eye only: by chance between the two times, in whole seconds.

| Setting                  | Default | Meaning                                 |
| ------------------------ | ------- | --------------------------------------- |
| `idle-monsters.shortest` | `5s`    | between two of these moves              |
| `idle-monsters.longest`  | `1m`    | between two of these moves; 0 for never |

## l2nx.npc.multipliers

`//reload config` changes these while the server runs.

How many times stronger kinds of NPCs are than their data say. Taken when the data of the NPCs are read.

### monster

Every ordinary monster.

| Setting                    | Default | Meaning                                 |
| -------------------------- | ------- | --------------------------------------- |
| `monster.hp`               | `1`     | the most it can have                    |
| `monster.mp`               | `1`     | the most it can have                    |
| `monster.physical-attack`  | `1`     | of its blows                            |
| `monster.magic-attack`     | `1`     | of its spells                           |
| `monster.physical-defence` | `1`     | against blows                           |
| `monster.magic-defence`    | `1`     | against spells                          |
| `monster.aggro-range`      | `1`     | how far it sees whom it attacks         |
| `monster.help-range`       | `1`     | how far its kind hears it call for help |

### raid-boss

Raid bosses and grand bosses, on top of `l2nx.raid-boss.strength`.

| Setting                      | Default | Meaning                                 |
| ---------------------------- | ------- | --------------------------------------- |
| `raid-boss.hp`               | `1`     | the most it can have                    |
| `raid-boss.mp`               | `1`     | the most it can have                    |
| `raid-boss.physical-attack`  | `1`     | of its blows                            |
| `raid-boss.magic-attack`     | `1`     | of its spells                           |
| `raid-boss.physical-defence` | `1`     | against blows                           |
| `raid-boss.magic-defence`    | `1`     | against spells                          |
| `raid-boss.aggro-range`      | `1`     | how far it sees whom it attacks         |
| `raid-boss.help-range`       | `1`     | how far its kind hears it call for help |

### guard

The guards of towns.

| Setting                  | Default | Meaning                                 |
| ------------------------ | ------- | --------------------------------------- |
| `guard.hp`               | `1`     | the most it can have                    |
| `guard.mp`               | `1`     | the most it can have                    |
| `guard.physical-attack`  | `1`     | of its blows                            |
| `guard.magic-attack`     | `1`     | of its spells                           |
| `guard.physical-defence` | `1`     | against blows                           |
| `guard.magic-defence`    | `1`     | against spells                          |
| `guard.aggro-range`      | `1`     | how far it sees whom it attacks         |
| `guard.help-range`       | `1`     | how far its kind hears it call for help |

### defender

The guards of a castle or a fortress.

| Setting                     | Default | Meaning                                 |
| --------------------------- | ------- | --------------------------------------- |
| `defender.hp`               | `1`     | the most it can have                    |
| `defender.mp`               | `1`     | the most it can have                    |
| `defender.physical-attack`  | `1`     | of its blows                            |
| `defender.magic-attack`     | `1`     | of its spells                           |
| `defender.physical-defence` | `1`     | against blows                           |
| `defender.magic-defence`    | `1`     | against spells                          |
| `defender.aggro-range`      | `1`     | how far it sees whom it attacks         |
| `defender.help-range`       | `1`     | how far its kind hears it call for help |

## l2nx.olympiad

`//reload config` changes these while the server runs.

The Grand Olympiad. The defaults are those of the official game.

| Setting                 | Default | Meaning                                                |
| ----------------------- | ------- | ------------------------------------------------------ |
| `enabled`               | `true`  | whether it is held                                     |
| `monthly-winners-shown` | `true`  | the tables show the last month, else how it stands now |

### schedule

When matches are held.

| Setting               | Default | Meaning                                                                     |
| --------------------- | ------- | --------------------------------------------------------------------------- |
| `schedule.start`      | `18:00` | of the matches of a day, by the clock of the server                         |
| `schedule.length`     | `6h`    | of the matches of a day; the registration closes ten minutes before the end |
| `schedule.validation` | `24h`   | after the end of a period, before the next one begins                       |
| `schedule.week`       | `7d`    | after it nobles get their weekly points and may fight again                 |

### own-period

Another length than from one first day of a month to the next.

| Setting              | Default                                                          | Meaning                                                                                                  |
| -------------------- | ---------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------- |
| `own-period.enabled` | `false`                                                          | whether the rest of this group counts                                                                    |
| `own-period.unit`    | `month`                                                          | of the length (`day`, `week`, `month`)                                                                   |
| `own-period.count`   | `1`                                                              | so many units; at least 7 when the unit is a day                                                         |
| `own-period.days`    | `monday, tuesday, wednesday, thursday, friday, saturday, sunday` | on which matches are held (`monday`, `tuesday`, `wednesday`, `thursday`, `friday`, `saturday`, `sunday`) |

### participants

How many have to register before a match can be drawn.

| Setting                    | Default | Meaning                                                                    |
| -------------------------- | ------- | -------------------------------------------------------------------------- |
| `participants.classed`     | `11`    | for a match within a class                                                 |
| `participants.non-classed` | `11`    | for a match between classes                                                |
| `participants.teams`       | `6`     | of three                                                                   |
| `participants.shown-up-to` | `100`   | who asks reads "fewer" or "more than" this number, 0 for the number itself |

### match

One match.

| Setting                            | Default | Meaning                                             |
| ---------------------------------- | ------- | --------------------------------------------------- |
| `match.buffs`                      | `5`     | a noble may take before it                          |
| `match.teleport-after`             | `120s`  | it is announced to those who fight                  |
| `match.length`                     | `5m`    | after which nobody has won                          |
| `match.announced`                  | `true`  | by the managers of the Olympiad in the towns        |
| `match.logged`                     | `false` | with its outcome                                    |
| `match.forbidden-items`            | none    | ids; who wears one has it in the bag then           |
| `match.blessed-spiritshots-barred` | `false` | whether they do not work                            |
| `match.enchant-limit`              | `-1`    | items count as enchanted no higher, -1 for no limit |

### points

The points of a noble.

| Setting                      | Default | Meaning                                                    |
| ---------------------------- | ------- | ---------------------------------------------------------- |
| `points.start`               | `10`    | of who becomes a noble                                     |
| `points.weekly`              | `10`    | added each week                                            |
| `points.max-per-match`       | `10`    | won or lost                                                |
| `points.divider-classed`     | `5`     | the loser pays the points of the weaker side divided by it |
| `points.divider-non-classed` | `5`     | the same in matches between classes                        |

### weekly-matches

How many a noble may fight in a week.

| Setting                      | Default | Meaning                |
| ---------------------------- | ------- | ---------------------- |
| `weekly-matches.total`       | `70`    | of all kinds           |
| `weekly-matches.non-classed` | `60`    | between classes        |
| `weekly-matches.classed`     | `30`    | within a class         |
| `weekly-matches.teams`       | `10`    | of three against three |

### rewards

What the winner of a match gets, an item and its amount.

| Setting               | Default    | Meaning           |
| --------------------- | ---------- | ----------------- |
| `rewards.classed`     | `13722x50` | within a class    |
| `rewards.non-classed` | `13722x40` | between classes   |
| `rewards.teams`       | `13722x85` | each of the three |

### passes

What a noble gets for a period, by the place among those of the same class.

| Setting              | Default | Meaning                       |
| -------------------- | ------- | ----------------------------- |
| `passes.item`        | `13722` | its id                        |
| `passes.min-matches` | `15`    | who fought fewer gets nothing |
| `passes.per-point`   | `1000`  | so many of the item           |
| `passes.hero`        | `200`   | points of a hero on top       |
| `passes.rank1`       | `100`   | points of the best percent    |
| `passes.rank2`       | `75`    | points up to a tenth          |
| `passes.rank3`       | `55`    | points up to a quarter        |
| `passes.rank4`       | `40`    | points up to a half           |
| `passes.rank5`       | `30`    | points of the others          |

## l2nx.party

`//reload config` changes these while the server runs.

Parties.

| Setting               | Default | Meaning                                                                                                               |
| --------------------- | ------- | --------------------------------------------------------------------------------------------------------------------- |
| `range`               | `1500`  | how far from a kill a member has a part in it, for experience, items and quests                                       |
| `outlives-its-leader` | `false` | whether the next member leads the party when the leader leaves it, or it ends; who loses the connection never ends it |
| `within-events`       | `true`  | whether players of the same side of an event may invite each other while it lasts                                     |

## l2nx.party.xp

`//reload config` changes these while the server runs.

Who of a party gets experience for a kill.

| Setting   | Default                         | Meaning                                                                                                                                                                                                                                                                                                               |
| --------- | ------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `cutoff`  | `highfive`                      | `highfive` for a share by the gap of levels, `level` for nobody too far below the highest, `percentage` for nobody whose part of the levels is too small, `auto` for nobody whose share is less than the bonus the party gets for having it, `none` for everybody (`none`, `auto`, `level`, `percentage`, `highfive`) |
| `gaps`    | `0-9 100%, 10-14 30%, 15-99 0%` | `"10-14 30%"` for 30 percent to who is 10 to 14 levels below the highest, nothing for a gap that is not listed; for `highfive`                                                                                                                                                                                        |
| `levels`  | `20`                            | below the highest at most, for `level`                                                                                                                                                                                                                                                                                |
| `percent` | `3`                             | of the squares of all levels at least, for `percentage`                                                                                                                                                                                                                                                               |

## l2nx.password

Read at the start.

The hashing of passwords, which takes a processor core for its time.

| Setting                 | Default | Meaning                                                                |
| ----------------------- | ------- | ---------------------------------------------------------------------- |
| `max-concurrent-hashes` | `2`     | hashes made at once, 0 for half of the available processors, at most 4 |
| `max-queued-hashes`     | `256`   | hashes that may wait for a thread; one more is refused at once         |

## l2nx.pc-cafe

`//reload config` changes these while the server runs.

PC Cafe points, which players spend in special shops. The client shows them only with `UsePCBangPoint=true` under `[Localize]` in its `l2.ini`.

| Setting         | Default  | Meaning                                                                                        |
| --------------- | -------- | ---------------------------------------------------------------------------------------------- |
| `enabled`       | `false`  | whether players get any                                                                        |
| `only-premium`  | `true`   | whether only those with premium get them                                                       |
| `most-points`   | `200000` | that a player can have                                                                         |
| `earned-by`     | `time`   | `time` in the game, as in the official game, or `experience` from kills (`time`, `experience`) |
| `random`        | `false`  | whether each time gives anything between half the points and all of them                       |
| `double-chance` | `1`      | how often it gives twice as many, in percent                                                   |

### time

Points for time.

| Setting       | Default | Meaning                                                                             |
| ------------- | ------- | ----------------------------------------------------------------------------------- |
| `time.every`  | `5m`    | so long in the game, counted from the entry; a change holds for who enters after it |
| `time.points` | `10`    | each time                                                                           |

### experience

Points for experience.

| Setting                   | Default | Meaning                                                                             |
| ------------------------- | ------- | ----------------------------------------------------------------------------------- |
| `experience.rate`         | `1`     | so many times one point for each 10,000 experience                                  |
| `experience.least-chance` | `50`    | how often a kill that is worth less than a point gives one all the same, in percent |

## l2nx.persistence

Read at the start.

How what happens in the game gets into the database.

| Setting                    | Default | Meaning                                                                                                             |
| -------------------------- | ------- | ------------------------------------------------------------------------------------------------------------------- |
| `write-behind-interval`    | `30s`   | the window of each aggregate: a crash loses at most this much of its progress                                       |
| `linked-share`             | `5ms`   | how long the loop works on linked saves before it goes on with the game; with zero it takes one aggregate at a time |
| `last-saves-stall-timeout` | `60s`   | at a stop: the server gives up when no save has succeeded for so long                                               |
| `last-saves-timeout`       | `140s`  | at a stop: the server gives up after so long in all                                                                 |

## l2nx.pet

`//reload config` changes these while the server runs.

Pets.

| Setting           | Default | Meaning                                       |
| ----------------- | ------- | --------------------------------------------- |
| `slots`           | `12`    | of the bag of a pet                           |
| `hp-regeneration` | `100`   | in percent, how fast its HP come back         |
| `mp-regeneration` | `100`   | in percent, how fast its MP come back         |
| `rented`          | `false` | whether pets to ride on are rented out at all |
| `rented-at`       | `30827` | ids of the NPCs that do it                    |

## l2nx.petition

`//reload config` changes these while the server runs.

What players write to the game masters.

| Setting   | Default | Meaning                                                    |
| --------- | ------- | ---------------------------------------------------------- |
| `enabled` | `true`  | whether a player can send any                              |
| `per-day` | `5`     | of one player                                              |
| `waiting` | `25`    | of all players; while so many wait nobody can send another |

## l2nx.players-per-address

`//reload config` changes these while the server runs.

How many players may come from one address, 0 for no limit.

| Setting                 | Default     | Meaning                                                         |
| ----------------------- | ----------- | --------------------------------------------------------------- |
| `in-game`               | `0`         | in the game                                                     |
| `olympiad`              | `0`         | registered for the Olympiad                                     |
| `event`                 | `0`         | registered for one event                                        |
| `offline-play`          | `0`         | hunting on without their players                                |
| `offline-play-premium`  | `0`         | instead of `offline-play` for a premium player                  |
| `count-offline-traders` | `false`     | whether a store that goes on without its player keeps the place |
| `allowlist`             | `127.0.0.1` | addresses that may have more                                    |

## l2nx.premium

Read at the start.

A premium status that players have for a time. An administrator gives it with `//premium_menu`, and `.premium` shows it. What it is worth is in `l2nx.premium.rates`.

| Setting        | Default | Meaning                                                                                   |
| -------------- | ------- | ----------------------------------------------------------------------------------------- |
| `enabled`      | `false` | whether there is one                                                                      |
| `account-wide` | `true`  | whether it counts for all characters of the account, and not only for the one that has it |

## l2nx.premium.rates

`//reload config` changes these while the server runs.

How much more a player with premium gets, on top of the rates of the server. Raid bosses and herbs give no more, except for the single items named here.

| Setting | Default | Meaning                 |
| ------- | ------- | ----------------------- |
| `xp`    | `2`     | experience for a kill   |
| `sp`    | `2`     | skill points for a kill |

### drop

What a monster leaves. Chance and amount multiply each other.

| Setting               | Default                                                                                  | Meaning                                                                       |
| --------------------- | ---------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------- |
| `drop.chance`         | `1`                                                                                      | of a thing to fall                                                            |
| `drop.amount`         | `2`                                                                                      | of it                                                                         |
| `drop.chance-by-item` | `57x2, 6656x1, 6657x1, 6658x1, 6659x1, 6660x1, 6661x1, 6662x1, 8191x1, 10170x1, 10314x1` | instead of the chance, for single items; `57x2` for twice the chance of adena |
| `drop.amount-by-item` | `57x2, 6656x1, 6657x1, 6658x1, 6659x1, 6660x1, 6661x1, 6662x1, 8191x1, 10170x1, 10314x1` | instead of the amount, for single items                                       |

### spoil

What a spoiler takes from a corpse.

| Setting        | Default | Meaning                |
| -------------- | ------- | ---------------------- |
| `spoil.chance` | `1`     | of a thing to be there |
| `spoil.amount` | `2`     | of it                  |

### quest

What a quest gives.

| Setting    | Default | Meaning      |
| ---------- | ------- | ------------ |
| `quest.xp` | `1`     | experience   |
| `quest.sp` | `1`     | skill points |

## l2nx.pvp

`//reload config` changes these while the server runs.

Fights between players.

| Setting           | Default     | Meaning                                                                                                                        |
| ----------------- | ----------- | ------------------------------------------------------------------------------------------------------------------------------ |
| `murderer-counts` | `false`     | whether a victory over a player with karma counts as one in PvP                                                                |
| `peace-zones`     | `everybody` | whom towns and other zones of peace protect; holds for who comes in from now on (`everybody`, `all-but-siege-sides`, `nobody`) |

### flag

The purple name of who attacks a player.

| Setting               | Default | Meaning                                                                 |
| --------------------- | ------- | ----------------------------------------------------------------------- |
| `flag.after-innocent` | `2m`    | how long it lasts after a hit on a player without a flag                |
| `flag.after-flagged`  | `1m`    | how long it lasts after a hit on a player with one                      |
| `flag.at-raids`       | `false` | an attack on a raid boss gives it too                                   |
| `flag.at-champions`   | `false` | an attack on a champion gives it too                                    |
| `flag.by-servitor`    | `false` | the same for the owner of a servitor or a pet that attacks one of these |

### drop

What a player loses at death.

| Setting                | Default                                                                                                                                                            | Meaning                                             |
| ---------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ | --------------------------------------------------- |
| `drop.min-murders`     | `6`                                                                                                                                                                | a player with karma and fewer of them loses nothing |
| `drop.game-masters`    | `false`                                                                                                                                                            | whether they lose something too                     |
| `drop.never-items`     | `57, 1147, 425, 1146, 461, 10, 2368, 7, 6, 2370, 2369, 6842, 6611, 6612, 6613, 6614, 6615, 6616, 6617, 6618, 6619, 6620, 6621, 7694, 8181, 5575, 9388, 9389, 9390` | ids of items that stay; adena stays anyway          |
| `drop.never-pet-items` | `2375, 3500, 3501, 3502, 4422, 4423, 4424, 4425, 6648, 6649, 6650`                                                                                                 | ids of items of pets that stay                      |

### anti-feed

A kill that looks arranged gives neither points nor reputation.

| Setting                     | Default | Meaning                                                       |
| --------------------------- | ------- | ------------------------------------------------------------- |
| `anti-feed.enabled`         | `false` | whether kills are looked at                                   |
| `anti-feed.same-address`    | `true`  | killer and killed come from one address                       |
| `anti-feed.unknown-address` | `true`  | as from one address, when one of them has lost the connection |
| `anti-feed.interval`        | `2m`    | the killed died before in this time, 0 for no such check      |

### announcements

Everybody in the game is told who has killed whom, but nothing about game masters who kill.

| Setting                           | Default                           | Meaning                                                                                |
| --------------------------------- | --------------------------------- | -------------------------------------------------------------------------------------- |
| `announcements.enabled`           | `false`                           | whether it is done                                                                     |
| `announcements.as-system-message` | `true`                            | as a line of the system, else as an announcement                                       |
| `announcements.murder`            | `$killer has slaughtered $target` | what is said when the dead had no purple name; $killer and $target stand for the names |
| `announcements.victory`           | `$killer has defeated $target`    | what is said when the dead had one                                                     |

## l2nx.quest

`//reload config` changes these while the server runs.

Quests.

| Setting           | Default | Meaning                                                                                                 |
| ----------------- | ------- | ------------------------------------------------------------------------------------------------------- |
| `forgets-unknown` | `false` | whether a character loses what it has of quests that this server does not know, when it enters the game |

## l2nx.raid-boss

`//reload config` changes these while the server runs.

Raid bosses, and the grand bosses one by one: when each of them comes back and what it asks of who enters.

### strength

In percent of what the data of a raid boss say, 110 for a tenth more. Its minions and the grand bosses have it too.

| Setting                     | Default | Meaning                   |
| --------------------------- | ------- | ------------------------- |
| `strength.hp-regeneration`  | `100`   | how fast its HP come back |
| `strength.mp-regeneration`  | `100`   | how fast its MP come back |
| `strength.physical-defence` | `100`   | against blows             |
| `strength.magic-defence`    | `100`   | against spells            |
| `strength.physical-attack`  | `100`   | of its blows              |
| `strength.magic-attack`     | `100`   | of its spells             |

### respawn

A raid boss comes back at a time by chance between two that its data say.

| Setting            | Default | Meaning                       |
| ------------------ | ------- | ----------------------------- |
| `respawn.shortest` | `1`     | so many times the earlier one |
| `respawn.longest`  | `1`     | so many times the later one   |

### patience

For so many turns in a row one of them keeps to its target. After that it may take another one at every turn, the likelier the less life it has.

| Setting               | Default | Meaning                     |
| --------------------- | ------- | --------------------------- |
| `patience.raid-boss`  | `30`    | turns of a raid boss        |
| `patience.grand-boss` | `30`    | turns of a grand boss       |
| `patience.minion`     | `30`    | turns of a minion of either |

### announcements

That everybody in the game reads.

| Setting                       | Default | Meaning                                                     |
| ----------------------------- | ------- | ----------------------------------------------------------- |
| `announcements.silent-spawns` | none    | ids of those of either kind whose coming is never announced |
| `announcements.silent-deaths` | none    | ids of those of either kind whose death is never announced  |

### announcements.raid-boss

Of the raid bosses that are no grand bosses.

| Setting                                | Default | Meaning                           |
| -------------------------------------- | ------- | --------------------------------- |
| `announcements.raid-boss.spawn`        | `false` | that one has come                 |
| `announcements.raid-boss.death`        | `false` | that one is defeated              |
| `announcements.raid-boss.in-instances` | `false` | both also of those in an instance |

### announcements.grand-boss

Of the grand bosses.

| Setting                                 | Default | Meaning                           |
| --------------------------------------- | ------- | --------------------------------- |
| `announcements.grand-boss.spawn`        | `false` | that one has come                 |
| `announcements.grand-boss.death`        | `false` | that one is defeated              |
| `announcements.grand-boss.in-instances` | `false` | both also of those in an instance |

### ranking

Points of reputation, given every Monday.

| Setting               | Default                                             | Meaning                                                |
| --------------------- | --------------------------------------------------- | ------------------------------------------------------ |
| `ranking.top-ten`     | `1250, 900, 700, 600, 450, 350, 300, 200, 150, 100` | for the first place, the second and so on, ten numbers |
| `ranking.top-fifty`   | `25`                                                | for each place from the eleventh on                    |
| `ranking.top-hundred` | `12`                                                | for each place from the fifty-first on                 |

### antharas

| Setting                   | Default | Meaning                                                                                 |
| ------------------------- | ------- | --------------------------------------------------------------------------------------- |
| `antharas.gathering`      | `20m`   | between the first one who enters and the boss, for the others to come in, a day at most |
| `antharas.respawn`        | `120h`  | after its death                                                                         |
| `antharas.respawn-spread` | `24h`   | so much earlier or later at most, by chance                                             |
| `antharas.greets-heroes`  | `true`  | says something else when a hero is among those who came                                 |

### valakas

| Setting                  | Default | Meaning                                                                                 |
| ------------------------ | ------- | --------------------------------------------------------------------------------------- |
| `valakas.gathering`      | `30m`   | between the first one who enters and the boss, for the others to come in, a day at most |
| `valakas.respawn`        | `120h`  | after its death                                                                         |
| `valakas.respawn-spread` | `24h`   | so much earlier or later at most, by chance                                             |
| `valakas.greets-heroes`  | `true`  | says something else when a hero is among those who came                                 |

### baium

| Setting                | Default | Meaning                                                 |
| ---------------------- | ------- | ------------------------------------------------------- |
| `baium.respawn`        | `120h`  | after its death                                         |
| `baium.respawn-spread` | `3h`    | so much earlier or later at most, by chance             |
| `baium.greets-heroes`  | `true`  | says something else when a hero is among those who came |

### core

| Setting               | Default | Meaning                                     |
| --------------------- | ------- | ------------------------------------------- |
| `core.respawn`        | `30h`   | after its death                             |
| `core.respawn-spread` | `2h`    | so much earlier or later at most, by chance |

### orfen

| Setting                | Default | Meaning                                     |
| ---------------------- | ------- | ------------------------------------------- |
| `orfen.respawn`        | `48h`   | after its death                             |
| `orfen.respawn-spread` | `2h`    | so much earlier or later at most, by chance |

### queen-ant

| Setting                    | Default | Meaning                                     |
| -------------------------- | ------- | ------------------------------------------- |
| `queen-ant.respawn`        | `24h`   | after its death                             |
| `queen-ant.respawn-spread` | `2h`    | so much earlier or later at most, by chance |

### beleth

| Setting                 | Default | Meaning                                     |
| ----------------------- | ------- | ------------------------------------------- |
| `beleth.respawn`        | `120h`  | after its death                             |
| `beleth.respawn-spread` | `24h`   | so much earlier or later at most, by chance |
| `beleth.min-players`    | `36`    | of the command channel that wants to enter  |

## l2nx.raid-boss.support

`//reload config` changes these while the server runs.

What players and their servitors may do for a raid boss, and against it.

| Setting         | Default | Meaning                                                                                                                      |
| --------------- | ------- | ---------------------------------------------------------------------------------------------------------------------------- |
| `heals-refused` | `false` | their heals do not work on it                                                                                                |
| `buffs-refused` | `false` | their buffs do not work on it                                                                                                |
| `without-curse` | `false` | who is more than 8 levels above it can attack it, and help or hinder others at it, without being turned to stone or silenced |

## l2nx.rates

`//reload config` changes these while the server runs.

How much more the server gives than the official game. A rate may be a fraction, 1 is the official game and 0 gives nothing. What `//setconfig` has set holds until the server stops, whatever is written here.

| Setting             | Default | Meaning                                                                                                               |
| ------------------- | ------- | --------------------------------------------------------------------------------------------------------------------- |
| `xp`                | `1`     | experience for a kill                                                                                                 |
| `sp`                | `1`     | skill points for a kill                                                                                               |
| `party-xp`          | `1`     | what a party gets on top, in experience                                                                               |
| `party-sp`          | `1`     | what a party gets on top, in skill points                                                                             |
| `monster-level-gap` | `11`    | a monster gives nothing to who is so many levels above or below it                                                    |
| `karma-lost`        | `-1`    | experience works off karma so many times slower; -1 for the rate of `xp`, so that more experience frees nobody sooner |
| `karma-xp-lost`     | `1`     | the experience a player with karma loses at death                                                                     |
| `extractable`       | `1`     | what comes out of items that hold others                                                                              |
| `manor`             | `1`     | seeds, crops and what a harvest gives                                                                                 |
| `siege-guard-price` | `1`     | the price of the guards a castle hires                                                                                |

### drop

What a monster leaves. Chance and amount multiply each other: five times both is 25 times as much.

| Setting                | Default                                                                                  | Meaning                                                                        |
| ---------------------- | ---------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| `drop.chance-by-item`  | `57x1, 21747x0, 21748x0, 21749x0`                                                        | instead of the chances below, for single items; `57x1.5, 21747x0`              |
| `drop.amount-by-item`  | `57x1, 6656x1, 6657x1, 6658x1, 6659x1, 6660x1, 6661x1, 6662x1, 8191x1, 10170x1, 10314x1` | instead of the amounts below, for single items                                 |
| `drop.most-of-monster` | `2`                                                                                      | kinds of things at once; what always falls comes on top                        |
| `drop.most-of-raid`    | `7`                                                                                      | the same for a raid boss                                                       |
| `drop.event-level-gap` | `9`                                                                                      | a monster more than so many levels below the player leaves nothing of an event |

### drop.chance

How likely a thing is left.

| Setting               | Default | Meaning          |
| --------------------- | ------- | ---------------- |
| `drop.chance.monster` | `1`     | by a monster     |
| `drop.chance.spoil`   | `1`     | to who spoils it |
| `drop.chance.herb`    | `1`     | of herbs         |
| `drop.chance.raid`    | `1`     | by a raid boss   |

### drop.amount

How much of a thing is left.

| Setting               | Default | Meaning          |
| --------------------- | ------- | ---------------- |
| `drop.amount.monster` | `1`     | by a monster     |
| `drop.amount.spoil`   | `1`     | to who spoils it |
| `drop.amount.herb`    | `1`     | of herbs         |
| `drop.amount.raid`    | `1`     | by a raid boss   |

### drop.adena-gap

Adena becomes less likely the higher the player stands above the monster.

| Setting                | Default | Meaning                                        |
| ---------------------- | ------- | ---------------------------------------------- |
| `drop.adena-gap.from`  | `8`     | levels above it                                |
| `drop.adena-gap.to`    | `15`    | levels above it, where the chance is the least |
| `drop.adena-gap.least` | `10`    | in percent                                     |

### drop.item-gap

The same for everything else.

| Setting               | Default | Meaning                                        |
| --------------------- | ------- | ---------------------------------------------- |
| `drop.item-gap.from`  | `5`     | levels above the monster                       |
| `drop.item-gap.to`    | `10`    | levels above it, where the chance is the least |
| `drop.item-gap.least` | `10`    | in percent                                     |

### quest

Quest items and rewards.

| Setting           | Default | Meaning                                                                                                            |
| ----------------- | ------- | ------------------------------------------------------------------------------------------------------------------ |
| `quest.item-drop` | `1`     | items a monster leaves for a quest; the fraction is the chance of one more, and never more than the quest asks for |
| `quest.xp`        | `1`     | experience of a reward                                                                                             |
| `quest.sp`        | `1`     | skill points of a reward                                                                                           |
| `quest.adena`     | `1`     | adena of a reward                                                                                                  |
| `quest.reward`    | `1`     | any other item of a reward                                                                                         |
| `quest.by-kind`   | `false` | whether the rates below count, else `reward` is for all of them                                                    |
| `quest.potion`    | `1`     | potions of a reward                                                                                                |
| `quest.scroll`    | `1`     | scrolls of a reward                                                                                                |
| `quest.recipe`    | `1`     | recipes of a reward                                                                                                |
| `quest.material`  | `1`     | materials of a reward                                                                                              |

### vitality

Experience for who has vitality left, and how vitality comes and goes.

| Setting               | Default | Meaning                                  |
| --------------------- | ------- | ---------------------------------------- |
| `vitality.level1`     | `1.5`   | at the lowest level of vitality          |
| `vitality.level2`     | `2`     | at the second                            |
| `vitality.level3`     | `2.5`   | at the third                             |
| `vitality.level4`     | `3`     | at the highest                           |
| `vitality.gained`     | `1`     | what a kill gives                        |
| `vitality.lost`       | `0.6`   | what a kill takes                        |
| `vitality.peace-zone` | `1`     | what comes back in a peace zone          |
| `vitality.offline`    | `4`     | what comes back while the player is away |

### hellbound

The trust that opens Hellbound.

| Setting                  | Default | Meaning             |
| ------------------------ | ------- | ------------------- |
| `hellbound.trust-gained` | `1`     | what brings it up   |
| `hellbound.trust-lost`   | `1`     | what brings it down |

### pet

Pets.

| Setting            | Default | Meaning                     |
| ------------------ | ------- | --------------------------- |
| `pet.xp`           | `1`     | experience of a pet         |
| `pet.sin-eater-xp` | `1`     | experience of the Sin Eater |
| `pet.food`         | `1`     | how much a meal feeds       |

### raid-extra

Something more from raid bosses, but not from the grand ones.

| Setting                | Default         | Meaning                                                   |
| ---------------------- | --------------- | --------------------------------------------------------- |
| `raid-extra.enabled`   | `false`         | whether there is any                                      |
| `raid-extra.min-level` | `40`            | of the boss                                               |
| `raid-extra.max-level` | `999`           | of the boss                                               |
| `raid-extra.items`     | `4356x1-2 100%` | an item, how many of it and the chance: `"4356x1-2 100%"` |

### player-loss

What a player loses to a monster.

| Setting               | Default | Meaning                                             |
| --------------------- | ------- | --------------------------------------------------- |
| `player-loss.most`    | `0`     | things lost at one death                            |
| `player-loss.chance`  | `0`     | in percent that anything is lost at all             |
| `player-loss.carried` | `0`     | in percent for each thing in the bag                |
| `player-loss.worn`    | `0`     | in percent for each piece of equipment that is worn |
| `player-loss.weapon`  | `0`     | in percent for the weapon in the hand               |

### murderer-loss

What a player with karma loses.

| Setting                 | Default | Meaning                                             |
| ----------------------- | ------- | --------------------------------------------------- |
| `murderer-loss.most`    | `10`    | things lost at one death                            |
| `murderer-loss.chance`  | `40`    | in percent that anything is lost at all             |
| `murderer-loss.carried` | `50`    | in percent for each thing in the bag                |
| `murderer-loss.worn`    | `40`    | in percent for each piece of equipment that is worn |
| `murderer-loss.weapon`  | `10`    | in percent for the weapon in the hand               |

## l2nx.reflection

`//reload config` changes these while the server runs.

Instances, the runs of a dungeon that a group has for itself.

| Setting             | Default | Meaning                                                                                                       |
| ------------------- | ------- | ------------------------------------------------------------------------------------------------------------- |
| `kept-after-logout` | `true`  | whether who leaves the game inside, or loses the connection, comes back into the same run                     |
| `summoning-in`      | `false` | whether players can be summoned into a run whose data allow it                                                |
| `dead-stay-for`     | `1m`    | so long who dies in one may wait for help before it is sent out, unless its data say another time; 0 for ever |
| `closes-after`      | `5m`    | so long a run stays open once it is finished, unless its script says another time                             |

## l2nx.replication

Read at the start.

How often the clients are told what they see.

| Setting               | Default | Meaning                                                                                          |
| --------------------- | ------- | ------------------------------------------------------------------------------------------------ |
| `interval`            | `50ms`  | shortest time between two sends of what one creature shows to a few: HP, own state, effect icons |
| `movement-interval`   | `100ms` | the same for what the viewers of a player see of its movement                                    |
| `appearance-interval` | `100ms` | the same for what every viewer sees, the largest packet                                          |
| `pass-budget`         | `10ms`  | sends of one pass may take this long together; the rest waits for the next pass                  |

## l2nx.replication.crowd

Read at the start.

What a client is shown of a player that very many clients see.

| Setting        | Default | Meaning                                                                                                                                                         |
| -------------- | ------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `near-viewers` | `400`   | so many of the nearest viewers see a player whole; with no more viewers than that, all do. More than there are players online switches the rules for crowds off |
| `near-refresh` | `2s`    | longest time until they are chosen again                                                                                                                        |

## l2nx.replication.view

Read at the start.

How fast clients are shown a crowd that is new to them.

| Setting        | Default | Meaning                                                                                                                   |
| -------------- | ------- | ------------------------------------------------------------------------------------------------------------------------- |
| `fill-rate`    | `36MB`  | bytes in a second for all clients together; raise it on a line faster than one gigabit                                    |
| `unsent-limit` | `512KB` | a client that has not taken so much of what it was sent is passed over; more than `l2nx.network.outbound-limit` closes it |

## l2nx.respawn

`//reload config` changes these while the server runs.

Where a player comes back to.

| Setting            | Default | Meaning                                                             |
| ------------------ | ------- | ------------------------------------------------------------------- |
| `anywhere-in-town` | `true`  | at one of the points of the town by chance, not always at the first |

### restored

In percent of the most it can have, 0 for nothing.

| Setting       | Default | Meaning                                                |
| ------------- | ------- | ------------------------------------------------------ |
| `restored.cp` | `0`     | combat points                                          |
| `restored.hp` | `65`    | the same share a door has when a game master raises it |
| `restored.mp` | `0`     | mana                                                   |

## l2nx.rift

`//reload config` changes these while the server runs.

The Dimensional Rift: a party goes through rooms full of monsters.

| Setting          | Default | Meaning                                                            |
| ---------------- | ------- | ------------------------------------------------------------------ |
| `min-party`      | `2`     | players a party needs at least, also to stay                       |
| `jumps`          | `4`     | to other rooms, of which the party may choose one itself           |
| `monsters-after` | `10s`   | so long after the party has come into a room                       |
| `shortest-stay`  | `8m`    | in a room, in whole seconds; the stay is by chance between the two |
| `longest-stay`   | `10m`   | in a room, in whole seconds                                        |
| `stay-with-boss` | `1.5`   | so many times longer in the room of the boss                       |

### cost

By the area, from the easiest one to the hardest.

| Setting          | Default | Meaning                    |
| ---------------- | ------- | -------------------------- |
| `cost.recruit`   | `18`    | for the area of recruits   |
| `cost.soldier`   | `21`    | for the area of soldiers   |
| `cost.officer`   | `24`    | for the area of officers   |
| `cost.captain`   | `27`    | for the area of captains   |
| `cost.commander` | `30`    | for the area of commanders |
| `cost.hero`      | `33`    | for the area of heroes     |

## l2nx.scheme-buffer

`//reload config` changes these while the server runs.

The NPC that gives a player all the buffs of a list the player has made. Which buffs it knows stands in `data/SchemeBufferSkills.xml`; it is not in the world until somebody puts it there.

| Setting          | Default | Meaning                                                       |
| ---------------- | ------- | ------------------------------------------------------------- |
| `max-schemes`    | `4`     | lists a player may keep                                       |
| `payment-item`   | `57`    | id of what it is paid with                                    |
| `price-per-buff` | `0`     | the same for every buff, 0 for the price each has in the data |

## l2nx.seven-signs

`//reload config` changes these while the server runs.

The contest of the Seven Signs.

| Setting                    | Default   | Meaning                                                                                                                                                        |
| -------------------------- | --------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `mammons-announced`        | `false`   | whether everybody is told where the merchant and the blacksmith of Mammon are                                                                                  |
| `mammons-only-for-winners` | `true`    | whether these two deal only with the side that has won and holds their seal                                                                                    |
| `catacombs-always-open`    | `false`   | whether everybody may enter them at any time, on a side or not                                                                                                 |
| `necropolises-always-open` | `false`   | whether everybody may enter them at any time, on a side or not                                                                                                 |
| `max-contribution`         | `1000000` | points one player may bring in seal stones in one period                                                                                                       |
| `dusk-closed-to-lords`     | `true`    | whether a clan that holds a castle is refused by Dusk                                                                                                          |
| `dawn-fee`                 | `50000`   | in Adena, for who joins Dawn after the second class transfer without a castle of the clan; a certificate is taken instead, if there is one. 0 asks for neither |

### certificate

With one of these a player joins Dawn without the fee. The lord of a castle, if on the side of Dawn, buys them from the chamberlain.

| Setting                  | Default | Meaning                               |
| ------------------------ | ------- | ------------------------------------- |
| `certificate.item`       | `6388`  | id of it                              |
| `certificate.price`      | `1000`  | in Adena, of one                      |
| `certificate.bundle`     | `10`    | how many are sold at once             |
| `certificate.per-castle` | `300`   | how many a castle sells in one period |

### gates

What the defence of the gates and walls of a castle is multiplied by, depending on who holds the Seal of Strife.

| Setting               | Default | Meaning                                       |
| --------------------- | ------- | --------------------------------------------- |
| `gates.dawn-physical` | `1.1`   | against physical attacks, while Dawn holds it |
| `gates.dawn-magic`    | `1.1`   | against magic, while Dawn holds it            |
| `gates.dusk-physical` | `0.8`   | against physical attacks, while Dusk holds it |
| `gates.dusk-magic`    | `0.8`   | against magic, while Dusk holds it            |

### festival

The Festival of Darkness, held again and again while the sides compete. The times count from its beginning. Changed times hold from the next period on.

| Setting                      | Default | Meaning                                                                                             |
| ---------------------------- | ------- | --------------------------------------------------------------------------------------------------- |
| `festival.min-party`         | `5`     | players a party needs                                                                               |
| `festival.first-after`       | `2m`    | from the start of the server or of the period until parties may sign up                             |
| `festival.pause`             | `20m`   | from the end of one festival to the beginning of the next; parties may sign up in it after a minute |
| `festival.length`            | `18m`   | of a festival                                                                                       |
| `festival.monsters-at`       | `2m`    | when the monsters come                                                                              |
| `festival.gathered-at`       | `5m`    | when those without a target go to the middle                                                        |
| `festival.more-monsters-at`  | `9m`    | when the archers come                                                                               |
| `festival.gathered-again-at` | `12m`   | when those without a target go to the middle once more                                              |
| `festival.chests-at`         | `15m`   | when the chests come                                                                                |

## l2nx.shop

`//reload config` changes these while the server runs.

Shops of NPCs.

| Setting                      | Default | Meaning                                                                                                                                   |
| ---------------------------- | ------- | ----------------------------------------------------------------------------------------------------------------------------------------- |
| `most-per-exchange`          | `10000` | how often a player can make the same exchange at once; the client lets nobody type more than 999999                                       |
| `buying-back`                | `true`  | whether players can take back what they have just sold                                                                                    |
| `free-only-for-game-masters` | `true`  | whether only game masters can buy something that costs nothing                                                                            |
| `prices-raised`              | `true`  | whether a price for which a player could sell the thing again with a profit is raised to that; taken when the lists of the shops are read |
| `recipes-spent`              | `true`  | whether an exchange also takes what its list only asks to see, such as the recipe a blacksmith works by                                   |

### trying-on

How players look at weapons and armor before they buy them.

| Setting             | Default | Meaning                           |
| ------------------- | ------- | --------------------------------- |
| `trying-on.enabled` | `true`  | whether they can                  |
| `trying-on.lasts`   | `5s`    | so long they see it on themselves |
| `trying-on.price`   | `10`    | in Adena, for each thing          |

### mall

The item mall of the client.

| Setting          | Default | Meaning                                                                |
| ---------------- | ------- | ---------------------------------------------------------------------- |
| `mall.enabled`   | `false` | whether it has anything to sell; read at the start                     |
| `mall.paid-with` | `0`     | the id of the item players pay with, 0 for the points of their account |

## l2nx.siege

Read at the start.

The siege of a castle. Its day and hour stand in `config/SiegeSchedule.xml`, the towers of a castle and the most mercenaries it may hire in `data/Castles.xml`.

| Setting              | Default  | Meaning                                                                                 |
| -------------------- | -------- | --------------------------------------------------------------------------------------- |
| `weeks-between`      | `2`      | from one siege of a castle to the next                                                  |
| `length`             | `2h`     | after which the castle stays with who holds it                                          |
| `min-clan-level`     | `5`      | for a clan that registers; the message of the client names level 5 whatever stands here |
| `max-attackers`      | `500`    | clans that may register                                                                 |
| `max-defenders`      | `500`    | clans that may register, those who wait for the consent of the owner included           |
| `flags-per-clan`     | `1`      | headquarters an attacker may put up                                                     |
| `resurrection-delay` | `0s`     | of a fallen attacker, before it goes to the place it has chosen                         |
| `blood-alliances`    | `1`      | what the clan gets that has kept its castle                                             |
| `hours-to-choose`    | `16, 20` | of the day of the siege, which the lord of the castle may choose from                   |

## l2nx.silence

`//reload config` changes these while the server runs.

The mode in which a player gets no whispers.

| Setting          | Default | Meaning                                                         |
| ---------------- | ------- | --------------------------------------------------------------- |
| `admits-answers` | `false` | whether those may answer the player has written to in this mode |

## l2nx.skill.check

`//reload config` changes these while the server runs.

Whether the skills a character has learned are looked over when it enters the game or changes its class. What it may not have goes to `audit.log`.

| Setting        | Default | Meaning                                                                             |
| -------------- | ------- | ----------------------------------------------------------------------------------- |
| `enabled`      | `true`  | whether anything is looked over; who misses a Holy Pomander also gets it again then |
| `takes-away`   | `true`  | whether a character loses a skill it may not have                                   |
| `game-masters` | `false` | whether game masters are looked over too                                            |

## l2nx.skill.effects

`//reload config` changes these while the server runs.

What skills leave on a creature for a while.

| Setting              | Default | Meaning                                                                                 |
| -------------------- | ------- | --------------------------------------------------------------------------------------- |
| `buffs`              | `20`    | at once, and one more for each level of Divine Inspiration                              |
| `triggered`          | `12`    | at once, of those that go off by themselves                                             |
| `dances`             | `12`    | at once, songs included                                                                 |
| `dances-cancellable` | `false` | whether a player can take a dance or a song off itself                                  |
| `dances-cost-more`   | `true`  | whether each dance and song costs more MP the more of them are on the player            |
| `told-at-entry`      | `false` | whether a player reads in the chat which effects it still has when it enters the game   |
| `tick`               | `666ms` | between two parts of what works little by little; how much each part does grows with it |

### kept

What a player finds again.

| Setting                 | Default | Meaning                                                                                             |
| ----------------------- | ------- | --------------------------------------------------------------------------------------------------- |
| `kept.after-logout`     | `true`  | whether effects and cooldowns are saved at all                                                      |
| `kept.subclass-effects` | `false` | whether a class has its effects again when the player comes back to it; its cooldowns it always has |
| `kept.dances`           | `false` | whether dances and songs are among the effects that are saved                                       |
| `kept.toggles`          | `false` | whether those that stay on until they are taken off are                                             |

## l2nx.skill.enchant

`//reload config` changes these while the server runs.

Enchanting skills.

| Setting      | Default | Meaning                                                                |
| ------------ | ------- | ---------------------------------------------------------------------- |
| `cost`       | `1`     | so many times the SP and Adena of the data                             |
| `safe-cost`  | `5`     | the same for a safe enchantment, which leaves the level when it fails  |
| `needs-book` | `true`  | whether it costs the book of the skill; a safe enchantment always does |

## l2nx.skill.learning

`//reload config` changes these while the server runs.

How a player comes to its skills.

| Setting                         | Default    | Meaning                                                                                                                                          |
| ------------------------------- | ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| `by-itself`                     | `false`    | whether a player knows every skill of its class as soon as it has the level, without a trainer                                                   |
| `without-items`                 | `false`    | of those learnt by itself, also the ones a trainer asks an item for                                                                              |
| `forgotten-scrolls`             | `false`    | of those learnt by itself, also the ones of the Forgotten Scrolls                                                                                |
| `divine-inspiration`            | `false`    | whether Divine Inspiration is learnt by itself                                                                                                   |
| `divine-inspiration-needs-book` | `true`     | whether a trainer asks for the book of Divine Inspiration                                                                                        |
| `clan-needs-items`              | `true`     | whether the skills of a clan cost items, as Life Crystals                                                                                        |
| `any-class`                     | `false`    | whether trainers teach the skills of every class; those of another one cost twice the skill points, and three times between a fighter and a mage |
| `transformations-without-quest` | `false`    | whether transformations are taught without the quest                                                                                             |
| `certificate-reset`             | `10000000` | adena for taking back the skills of the certificates of a subclass                                                                               |
| `transfer-reset`                | `10000000` | adena for taking back the skills healers have transferred                                                                                        |
| `lost-with-the-level`           | `true`     | whether a player who has lost levels also loses the levels of skills it is too low for                                                           |

## l2nx.skill.times

Read at the start.

Other times of single skills than their data say, by the id of the skill.

| Setting     | Default | Meaning                                                                                 |
| ----------- | ------- | --------------------------------------------------------------------------------------- |
| `durations` | none    | `264: 1h` for an hour of skill 264; enchanted for a longer time it lasts so much longer |
| `cooldowns` | none    | `264: 10s` for ten seconds until it can be used again                                   |

## l2nx.skill.trigger

`//reload config` changes these while the server runs.

Skills that go off by themselves, as at a hit.

| Setting          | Default | Meaning                                                                           |
| ---------------- | ------- | --------------------------------------------------------------------------------- |
| `obey-pvp-rules` | `false` | whether such a skill of a player asks, like one that is cast, whom it may land on |

## l2nx.soul-crystal

`//reload config` changes these while the server runs.

Soul crystals, which grow by the death of some monsters.

| Setting  | Default | Meaning                                                                          |
| -------- | ------- | -------------------------------------------------------------------------------- |
| `chance` | `1`     | so many times the chance of the data, up to always; taken when the data are read |

## l2nx.stat

`//reload config` changes these while the server runs.

What the statistics of a character come to.

| Setting           | Default | Meaning                                          |
| ----------------- | ------- | ------------------------------------------------ |
| `run-speed-bonus` | `0`     | on top of the speed of every player, walking too |
| `load`            | `1`     | players and pets carry so many times the weight  |

### regeneration

In percent.

| Setting           | Default | Meaning                                         |
| ----------------- | ------- | ----------------------------------------------- |
| `regeneration.hp` | `100`   | of everyone but raid bosses, so of monsters too |
| `regeneration.mp` | `100`   | the same                                        |
| `regeneration.cp` | `100`   | only players have them                          |

### most

For monsters too, but for the speeds of players. Game masters go beyond the running and the attack speed.

| Setting                  | Default  | Meaning                                    |
| ------------------------ | -------- | ------------------------------------------ |
| `most.run-speed`         | `250`    | of a player, walking too                   |
| `most.physical-attack`   | `999999` | P. Atk.                                    |
| `most.magic-attack`      | `999999` | M. Atk.                                    |
| `most.physical-critical` | `500`    | critical rate, 10 is one percent           |
| `most.magic-critical`    | `200`    | critical rate of spells, 10 is one percent |
| `most.attack-speed`      | `1500`   | of a player                                |
| `most.casting-speed`     | `1999`   | of everyone                                |
| `most.evasion`           | `250`    | of doors too                               |

## l2nx.subclass

`//reload config` changes these while the server runs.

Other classes a character may have beside its first.

| Setting           | Default | Meaning                                                                                      |
| ----------------- | ------- | -------------------------------------------------------------------------------------------- |
| `without-quests`  | `false` | whether one is added without the quests                                                      |
| `at-every-master` | `false` | whether every village master changes to every class, not only to those of its race and guild |
| `most`            | `3`     | of them for one character                                                                    |
| `first-level`     | `40`    | a new one begins at                                                                          |
| `last-level`      | `80`    | one can reach                                                                                |

## l2nx.summon

`//reload config` changes these while the server runs.

Pets and servitors.

| Setting            | Default | Meaning                                                                                   |
| ------------------ | ------- | ----------------------------------------------------------------------------------------- |
| `effects-kept`     | `true`  | whether their effects are still on them when they are called again                        |
| `servitor-returns` | `true`  | whether a servitor that was out at a logout stands beside its master after the next login |
| `pet-returns`      | `true`  | the same for a pet                                                                        |

## l2nx.teleport

`//reload config` changes these while the server runs.

Whoever is moved from one place to another at once.

| Setting            | Default | Meaning                                                                                                                                                            |
| ------------------ | ------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `spread`           | `50`    | at most so far from the place, by chance, 0 for exactly there                                                                                                      |
| `free-up-to-level` | `40`    | the gatekeepers take nothing                                                                                                                                       |
| `during-sieges`    | `false` | whether the gatekeepers send to a town, or from one, whose castle is under siege                                                                                   |
| `load-limit`       | `2m`    | the time a client has to load the place, 0 for no limit; after it the player stands there without the word of its client, and until then nobody sees or attacks it |
| `escape-after`     | `5m`    | the command `/unstuck`                                                                                                                                             |
| `bookmark-item`    | `20033` | the id of the item that saving a place costs, 0 for none                                                                                                           |

### protection

Until the player does something, at most so long, 0 for none.

| Setting                     | Default | Meaning                                                                      |
| --------------------------- | ------- | ---------------------------------------------------------------------------- |
| `protection.after-entry`    | `10m`   | into the game: monsters leave the player alone, and nothing hurts its summon |
| `protection.after-teleport` | `0s`    | nothing hurts the player                                                     |

## l2nx.territory-war

Read at the start.

The war of the nine territories.

| Setting                                 | Default | Meaning                                                                       |
| --------------------------------------- | ------- | ----------------------------------------------------------------------------- |
| `length`                                | `2h`    | after which every ward stays where it is                                      |
| `ward-carrier-vulnerable-in-peace-zone` | `false` | whether who carries a ward can be killed in a peace zone, unlike anybody else |
| `wards-stand-between-wars`              | `false` | whether the wards of a castle can be seen while there is no war               |
| `wards-go-home-at-the-start`            | `true`  | whether each ward returns to its own castle when a war begins                 |

### badges

What is paid with the badges of a territory.

| Setting                   | Default | Meaning                  |
| ------------------------- | ------- | ------------------------ |
| `badges.noblesse`         | `100`   | for the rank of a noble  |
| `badges.strider`          | `50`    | for a strider            |
| `badges.guardian-strider` | `80`    | for a Guardian's Strider |

## l2nx.trade.buff-sale

Read at the start.

Players sell their buffs to others: `.sellbuff` opens the shop.

| Setting         | Default     | Meaning                                                |
| --------------- | ----------- | ------------------------------------------------------ |
| `enabled`       | `false`     | whether they do                                        |
| `mp-multiplier` | `1`         | so many times the MP a buff costs its seller otherwise |
| `payment-item`  | `57`        | id of what the buyer pays with                         |
| `min-price`     | `100000`    | of one buff                                            |
| `max-price`     | `100000000` | of one buff                                            |
| `max-buffs`     | `20`        | one player may offer                                   |

## l2nx.trade.offline

Read at the start.

A private store or a workshop stays open after its player has left.

| Setting               | Default | Meaning                                                                         |
| --------------------- | ------- | ------------------------------------------------------------------------------- |
| `stores`              | `false` | whether a store that sells or buys can                                          |
| `workshops`           | `false` | whether a workshop can                                                          |
| `command`             | `true`  | whether `.offline` leaves the game with an open store                           |
| `in-peace-zones-only` | `true`  | whether only in towns and other zones of peace                                  |
| `invulnerable`        | `true`  | whether nothing hurts the player who has left                                   |
| `gains-fame`          | `true`  | whether who has left goes on gaining fame where it is given                     |
| `restored`            | `true`  | whether the stores are back after a restart of the server                       |
| `restored-for`        | `0s`    | so long after the player has left, 0 for ever                                   |
| `ends-when-done`      | `true`  | whether the player leaves the game when everything is sold or bought            |
| `ends-at-login`       | `false` | whether the player leaves the game when another character of the account enters |

### look

How others know the player.

| Setting                   | Default  | Meaning                                                           |
| ------------------------- | -------- | ----------------------------------------------------------------- |
| `look.changes-name-color` | `true`   | whether the name gets another color                               |
| `look.name-color`         | `808080` | in hexadecimal, blue first, then green and red                    |
| `look.visual-effects`     | none     | one of them by chance is shown on the character, nothing for none |

## l2nx.trade.private-store-distance

`//reload config` changes these while the server runs.

How far a new private store stands from what is there already, or the towns fill up.

| Setting       | Default | Meaning                               |
| ------------- | ------- | ------------------------------------- |
| `from-player` | `50`    | to another player who sits in a store |
| `from-npc`    | `100`   | to an NPC                             |

## l2nx.trade.private-store-slots

`//reload config` changes these while the server runs.

How many kinds of things a private store deals in. Skills add to them.

| Setting       | Default | Meaning                             |
| ------------- | ------- | ----------------------------------- |
| `dwarf-sells` | `4`     | the most a dwarf offers             |
| `others-sell` | `3`     | the most every other race offers    |
| `dwarf-buys`  | `5`     | the most a dwarf looks for          |
| `others-buy`  | `4`     | the most every other race looks for |

## l2nx.tutorial

Read at the start.

The tutorial of new characters.

| Setting   | Default | Meaning                       |
| --------- | ------- | ----------------------------- |
| `skipped` | `false` | whether they begin without it |

## l2nx.underground-coliseum

`//reload config` changes these while the server runs.

The battles of parties in the Underground Coliseum.

| Setting              | Default                                           | Meaning                                                                                                                                |
| -------------------- | ------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------- |
| `start`              | `FREQ=WEEKLY;BYDAY=FR,SA,SU;BYHOUR=21;BYMINUTE=0` | of the battles, as an RFC 5545 rule in the time zone of the server. It names its day and minute itself; COUNT and INTERVAL do not work |
| `length`             | `2h`                                              | of the battles after a start                                                                                                           |
| `announced`          | `false`                                           | whether everybody is told when they begin and end                                                                                      |
| `party-size`         | `7`                                               | members a party needs at least                                                                                                         |
| `resurrection-delay` | `10s`                                             | after a death in the arena                                                                                                             |

## l2nx.vehicle

`//reload config` changes these while the server runs.

Ships.

| Setting        | Default | Meaning                                                     |
| -------------- | ------- | ----------------------------------------------------------- |
| `boats`        | `true`  | whether the ferries sail; read at the start                 |
| `heard-within` | `20000` | so far from a harbour players hear what its ferry calls out |

## l2nx.vitality

`//reload config` changes these while the server runs.

Vitality, which raises the experience for kills and is used up by them. How much is in `l2nx.rates.vitality`.

| Setting         | Default | Meaning                                                                                                   |
| --------------- | ------- | --------------------------------------------------------------------------------------------------------- |
| `enabled`       | `true`  | whether there is any; who is in the game when it begins recovers in peace zones only after the next login |
| `recovers-away` | `true`  | whether it also comes back while a player is not in the game                                              |
| `first-points`  | `20000` | of a new character, 20000 for a full one                                                                  |

## l2nx.warehouse

`//reload config` changes these while the server runs.

Warehouses. A keeper can first ask who wants something back which kind of items to show.

| Setting         | Default | Meaning                                       |
| --------------- | ------- | --------------------------------------------- |
| `sorts-private` | `false` | whether it asks for the warehouse of a player |
| `sorts-clan`    | `false` | whether it asks for that of a clan            |

### slots

Skills add to those of a player.

| Setting        | Default | Meaning             |
| -------------- | ------- | ------------------- |
| `slots.dwarf`  | `120`   | of a dwarf          |
| `slots.others` | `100`   | of every other race |
| `slots.clan`   | `200`   | of a clan           |

## l2nx.welcome-message

`//reload config` changes these while the server runs.

A line in the middle of the screen for who enters the game.

| Setting   | Default                  | Meaning                                               |
| --------- | ------------------------ | ----------------------------------------------------- |
| `enabled` | `false`                  | whether there is one                                  |
| `text`    | `Welcome to our server!` | of it; # begins a new line, and there is room for two |
| `lasts`   | `10s`                    | how long it stays                                     |

## l2nx.world.regions

Read at the start.

The squares of the world. One without a player in it or beside it sleeps: its monsters stand still.

| Setting                | Default | Meaning                                                                           |
| ---------------------- | ------- | --------------------------------------------------------------------------------- |
| `always-awake`         | `false` | whether none of them ever sleeps, for a lot more load on the processor            |
| `neighbors-wake-after` | `1s`    | so long after a player has come, the squares around wake up; its own does at once |
| `sleep-after`          | `90s`   | so long after the last player has gone                                            |

## Others

Read at the start.

| Setting                       | Default | Meaning                                                                   |
| ----------------------------- | ------- | ------------------------------------------------------------------------- |
| `l2nx.database.schema`        | `game`  | The schema the server keeps its tables in.                                |
| `l2nx.game.handle-quarantine` | `5m`    | How long the object id of something that is gone is not given to another. |
