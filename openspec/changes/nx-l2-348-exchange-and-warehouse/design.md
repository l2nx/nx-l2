# Design: exchange and warehouse

## Exchange

1. **One `Exchange` for two players.** It has two sides, each with its player, what the player offers and whether the player has confirmed. Both players carry the same object as a component; to
   end the exchange is to take the component off both. Today each has a list of its own, and every step proves first that the two lists mean each other. Rejected: two components that point at each
   other, which is today's design.
2. **One question, "may it go on?", instead of a listener for each reason.** It is asked before every command and once a second while an exchange is open. The same question decides about a request and its
   answer. The reasons lie in seven different places of the game (death, teleport, walking, stores, warehouses, other instances, items); a listener in each is seven places to forget one.
   The timer belongs to the exchange, so nobody else is looked at. The price is up to a second in which the window is still open; nothing can be confirmed in it, since the confirmation asks first. Leaving the world ends an exchange at once, by
   `PlayerLifecycle.leaving`.
3. **After one side has confirmed, nothing can be added.** The client has a text for exactly this: what is confirmed cannot be changed, cancel and start again. Rejected: a change takes both
   confirmations back. That protects against a swap in the last moment as well, but leaves the moment between the change and the click; here there is no change at all.
4. **`exchange` asks `trade` whether a store is open, never the other way round.** Rejected: a store that ends the exchange itself, which would make the two slices know each other.
5. **A fight does not end an exchange.** The combat stance lasts 15 seconds after each hit, so a party that hunts could hardly exchange anything. The client has a text that refuses a private
   store in a fight and none for an exchange. Death and distance end it anyway.
6. **The limit of requests is `PacketLimit.QUESTION`,** made for windows that open in front of another player: three at once, then one in 3 seconds.

| Commands                                                                                   | View events                                                                                                  |
| ------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------ |
| `AskForExchange`, `AnswerExchange`, `OfferItem`, `ConfirmExchange` (or cancel) | `ExchangeAsked`, `ExchangeOpened`, `ItemOffered`, `PartnerOfferedItem`, `PartnerConfirmed`, `ExchangeClosed` |

## Warehouse

7. **The component keeps which warehouse is open, not the container.** The container is looked up when something is done, so a player without a clan has no clan warehouse, and `Player.setClan` need
   not know about it.
8. **Rights are asked at every deposit and withdrawal,** by the rules that open the window. Whoever may look may not always withdraw: by default only the leader does. The window stays open on the client for as long as it likes, and a member can be dismissed meanwhile.
9. **An outdated window is no cheating.** The clan hall takes its fee and other members withdraw while the window is open. Nothing moves, and the player is told.
10. **A slice of its own, not a part of `item`.** The window needs the rights of a clan and the freight, and `item` must not know a clan. The containers stay in `item`. This changes the module
   table of [spec 003](../../../docs/specs/003-engine-core/wiring-layout.md#4-layout).
11. **The sorted list of High Five stays in its adapter.** The order is a matter of the window; the event carries the items.
12. **Opening a warehouse ends an exchange,** so `warehouse` calls `exchange`. The client does not tell when it closes the window, so "a warehouse is open" cannot be one of the conditions of decision 2.

| Commands                                                                                 | View events                                                            |
| ---------------------------------------------------------------------------------------- | ---------------------------------------------------------------------- |
| `DepositItems`, `WithdrawItems`; the window itself is opened by a dialog of the NPC | `DepositShown`, `WithdrawalShown`: which warehouse, the items, the adena the player carries |

## What is standard

Components, commands, view events and `PlayerLifecycle` of spec 003; Bucket4j behind `PacketLimit`. Nothing new is built for either slice.

## Threat model

The attacker is a player with a changed client who sends any packet at any time and may work together with the partner. The attacker wants an item twice, an item of a clan that has dismissed them, or a
partner who confirms something else than they saw. The world loop runs one command at a time, and the items of both sides move in one commit, so a crash leaves all of it or nothing. Out of
scope: persuading a partner to confirm a bad deal.

## Open questions

None.
