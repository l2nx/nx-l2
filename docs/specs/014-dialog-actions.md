# 014 — Dialog actions

Status: 2026-12-22, design. What a link on a dialog page does, as a value. Part of the module `html`; the rules on
what a client may click stay in [012](012-client-input.md) §3.4–3.6.

## 1. Today

The datapack has 21,229 pages with 24,511 links. The server scans every page it sends, keeps the link strings of each
window and accepts only those. That model is right and stays. What follows it is not: the accepted string is cut again
in `RequestBypassToServer`, `BypassHandler`, `ScriptLink`, every NPC class and every script, each with its own idea of a
bad number, and nothing checks a link against the code. At least 7 links name an event nobody handles and 22 pages
scripts name do not exist ([#357](https://github.com/l2nx/nx-l2/issues/357)).

| Links | Meaning |
| --- | --- |
| 15,247 | open a script or run its event |
| 1,307 + 613 + 151 | another page: of the same NPC, by path, of the help |
| 671, 313 | a multisell list, a shop list |
| 278 | the list of skills to learn |
| about 3,300 | an admin command |
| the rest, about 2,600 | about 60 commands of single NPC professions |

## 2. Model

```java
public sealed interface DialogAction {
    /** @param event {@code null} opens the talk of the script */
    record ScriptEvent(String script, String event) implements DialogAction {}
    record OpenTalk(int page) implements DialogAction {}
    record OpenPage(String path) implements DialogAction {}
    record OpenShop(int list) implements DialogAction {}
    record OpenMultisell(int list, boolean keepsEnchantment) implements DialogAction {}
    record LearnSkills() implements DialogAction {}
    record AdminCommand(String line) implements DialogAction {}
    /** Not moved yet; the number of links that end here only falls. */
    record Unparsed(String command) implements DialogAction {}
}
```

- **D1. One parser.** `DialogActions.parse(link)` turns a link into an action and never throws: what it does not know is
  `Unparsed`. It stands on the one parser of command lines (name and arguments) that dot commands and admin commands
  use too.
- **D2. The window keeps `link -> offered action`.** The client's string is a key and nothing else. An offered action
  has the action, the NPC whose page it is, and whether the link ends in typed input.
- **D3. Following a link is a command,** `FollowLink(link)`. Its handler checks the flood limit, looks the link up,
  checks the range to the NPC and calls the handler of the action type with `(player, npc, action, input)`. Typed
  input is a separate argument, never part of the action, so no action can be widened by it.
- **D4. An action is data, the module that owns the meaning runs it.** `html` knows no shop and no script: `shop`
  registers the handler of `OpenShop`, the script API that of `ScriptEvent`. Exactly one handler per type, checked at
  start as for commands.
- **D5. Every link of the datapack is checked by a test** that reads all pages: a shop or multisell list exists, a page
  exists, a script exists and handles the event. The count of `Unparsed` links is pinned and may only fall.
  - **An event of a script in the old shape** counts as handled when its text stands in the sources of the script or its
    parents. That is weak but finds the dead ones; with `on.dialog(...)` of the new script API it becomes exact.
  - The pages a script names are checked the other way round.

## 3. What the framework gives, what stays own

- **Spring** collects the handlers as beans, as for commands. Nothing else applies: the link syntax is the game
  client's.
- **An HTML parser** (jsoup) is not used on the server: the client's markup is not HTML, and a page that both sides read
  differently is worse than a plain search for quoted links. The same reason as in 012 §5.

## 4. Rejected

- **Numbers instead of links in the page,** as TrinityCore does for its menus: buys nothing over the map and hides in
  the log what was clicked.
- **Reading the actions from the page template at load, not from the finished page.** The better end state: no text
  put into a page could ever become an action. Hundreds of pages are still put together in code, so today it would
  leave two ways. It comes when code offers actions as values (`dialog.offer(action)`); until then 012 §3.5 holds.
- **A type for each of the 60 profession commands now.** They move with the NPC roles and their modules; until then
  `Unparsed` reaches the old handlers.

## 5. Cost

One hash lookup per click instead of a walk over the window's list. Pages are scanned when sent, as today. No work grows
with the players online.

## 6. Delivery

1. `DialogAction`, the parser, the window map, `FollowLink`; `Unparsed` goes to the old route. The test over all pages;
   the dead links it finds are fixed or deleted (#357).
2. Handlers of `OpenTalk`, `OpenPage`, `OpenShop`, `OpenMultisell`, `LearnSkills`, `AdminCommand`; their branches in
   `RequestBypassToServer` and the bypass handlers are deleted.
3. `ScriptEvent` with the script API.
