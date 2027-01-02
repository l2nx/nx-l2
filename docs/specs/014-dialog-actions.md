# 014 — Dialog actions

Status: 2026-12-22, deliveries 1 and 2 of 3 (§7). What a link on a dialog page does, as a value. Part of the module `html`; the rules on
what a client may click stay in [012](012-client-input.md) §3.4–3.6.

## 1. Today

The datapack has 21,228 pages with 24,503 links. The server scans every page it sends, keeps the link strings of each
window and accepts only those. That model is right and stays. What follows it is not: the accepted string is cut again
in `RequestBypassToServer`, `BypassHandler`, `ScriptLink`, every NPC class and every script, each with its own idea of a
bad number, and nothing checks a link against the code. At least 5 links name an event nobody handles and 22 pages
scripts name do not exist ([#357](https://github.com/l2nx/nx-l2/issues/357)).

| Action type | Links | Handler |
| --- | --- | --- |
| `ListQuests`, `TalkToScript`, `FollowScriptLink` | 15,243 | delivery 3, with the script API |
| `AdminCommand` | 3,167 | `handler` |
| `OpenTalk` | 1,307 | `handler` |
| `OpenPage` | 769 | `html` |
| `OpenMultisell`, `OpenShop` | 674, 311 | `handler`, until the modules `multisell` and `shop` exist |
| `LearnSkills` | 252 | `handler`, until the module of skill learning exists |
| `OpenBoardPage` | 93 | `handler`, the community board |
| `Unparsed` | 2,703 | about 60 commands of single NPC professions, §4 |

## 2. Model

```java
public sealed interface DialogAction {
    /** The quests and scripts this NPC offers. */
    record ListQuests() implements DialogAction {}
    record TalkToScript(String script) implements DialogAction {}
    record FollowScriptLink(String script, String event) implements DialogAction {}
    record OpenTalk(int page) implements DialogAction {}
    record OpenPage(String path) implements DialogAction {}
    record OpenShop(int list) implements DialogAction {}
    record OpenMultisell(int list, boolean keepsEnchantment) implements DialogAction {}
    /** @param playerClass the class the player picked, on a server that teaches any class; {@code null} for none */
    record LearnSkills(PlayerClass playerClass) implements DialogAction {}
    record AdminCommand(String line) implements DialogAction {}
    /** A page or a command of the community board. */
    record OpenBoardPage(String command) implements DialogAction {}
    /** A command that has no type yet; the number of links that end here only falls. */
    record Unparsed(String command) implements DialogAction {}
}
```

- **D1. One parser.** `DialogLinks.parse(link)` turns a link into an action and never throws: what it does not know is
  `Unparsed`. It stands on `CommandLine`, the parser of names and arguments that dot commands and admin commands are
  to use too.
- **D2. The window keeps `link -> offered action`** (`DialogWindows`, kept in the component `OpenPages` of the player). The client's string is a key and
  nothing else. An offered action has the action and whether the link ends in typed input; the window has the NPC
  whose page it is. A page offers at most 500 links (the largest page of the datapack has 209); the
  finished text of a dialog has at most 17,200 characters, a board page 48,750 in its three packets. What is beyond
  is dropped and logged with the file of the page, or its first words when code built it.
- **D3. Following a link is a command,** `FollowLink(link)`. Its handler checks the flood limit, looks the link up,
  checks the NPC and calls the handler of the action type with `(player, npc, action, input)`. Typed input is a
  separate argument, never part of the action, so no action can be widened by it. The one exception is `AdminCommand`,
  whose commands read a whole line; its right is checked for every click.
  - **The NPC is checked at the click, not when the page was shown:** it is in the world under the same handle with
    the same template, alive, in the player's instance and within reach. A page stays open when the player teleports,
    and a handle is given out again after its NPC is gone.
  - **The NPC may refuse any typed action** (`Npc.answers`): the player is casting, dead, sitting or in a store, the NPC is busy, or a teleporter does not
    serve a transformed player. A handler that needs an NPC (`needsNpc`) is not called on a page of none.
  - **The right to an admin command is checked at the click** too: it may be gone since the page was shown.
  - **A click in the tutorial window** is a command of its own, `FollowTutorialLink`, looked up in that window alone. It reaches no handler by
    type: the scripts hear of it as the fact `TutorialLinkFollowed`.
  - The hero lists, the arena switch, the manor window, the captcha and the tabs of the community board are commands the
    client builds itself. They pass without a lookup, parsed into a `ClientCommand`, also when a page holds one;
    one with a missing or wrong value does nothing.
- **D4. An action is data, the module that owns the meaning runs it.** `html` knows no shop and no script: `shop`
  registers the handler of `OpenShop`, the script API that of `FollowScriptLink`. Two handlers for one type fail the start.
  A type without a handler goes the old way by its text (`UntypedLinks`), until delivery 3 empties it.
- **D5. Every link of the datapack is checked by a test** that reads all pages: a shop or multisell list exists, a page exists,
  a script exists. The count of `Unparsed` links is pinned and may only fall.
  - **Scripts the server does not have** are a pinned list of 7 names; their content is missing or needs more than a new
    name. The other wrong names were links to scripts under an old name and lead to the right one now.
  - **Events of scripts are not checked yet.** A script in the old shape compares strings in code, so a test could only
    search its source. The new script API lists its events, the check comes with it.

- **D6. `DialogWindows` is a class of static methods over the component.** It holds no state and needs no bean: besides
  the component it reads the NPC of a page from `World` and sends to the port of the player it was given.

## 3. What the framework gives, what stays own

- **Spring** collects the handlers as beans, as for commands. Nothing else applies: the link syntax is the game
  client's.
- **An HTML parser** (jsoup) is not used on the server: the client's markup is not HTML, and a page that both sides read
  differently is worse than a plain search for quoted links. The same reason as in 012 §5.

## 4. Rejected

- **Numbers instead of links in the page,** as some servers do for their menus: buys nothing over the map and hides in
  the log what was clicked.
- **Reading the actions from the page template at load, not from the finished page.** The better end state: no text
  put into a page could ever become an action. Hundreds of pages are still put together in code, so today it would
  leave two ways. It comes when code offers actions as values (`dialog.offer(action)`); until then 012 §3.5 holds.
- **A type for each of the 60 profession commands now.** They move with the NPC roles and their modules; until then
  `Unparsed` reaches the old handlers.

## 5. What changed for players and game masters

- An empty link does nothing; before, it disconnected the client.
- A handler that throws is logged; before, a game master also got a page with the stack trace.
- A click on a link of the class master is one run. It ran twice, once as the script and once as the listener of
  `ON_PLAYER_BYPASS`, which is gone (#347): an old script says itself that it answers on a page of no NPC
  (`Quest.onEventWithoutNpc`).
- A link to a page by its path counts towards the flood limit of clicks, like every other link.
- A link to a page by its path, and the talk of a doorman or a priest of the Seven Signs, do nothing while the player
  casts, sits or has a store open, like every other typed link. A teleporter refuses them to a transformed player.

## 6. Cost

One hash lookup per open window at a click, then a walk over only the links with typed input. Pages are scanned when
sent, as before. No work grows with the players online.

## 7. Delivery

1. `DialogAction`, the parser, the window map, `FollowLink`; `Unparsed` goes to the old route. The test over all pages;
   the dead links it finds are fixed or deleted (#357). The handler of `OpenPage`.
2. Handlers of `OpenTalk`, `OpenShop`, `OpenMultisell`, `LearnSkills`, `AdminCommand`; their branches in
   `LinkCommandRoute` and their bypass handlers are deleted.
3. `FollowScriptLink` with the script API.
