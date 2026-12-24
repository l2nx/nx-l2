# Design

## Nobody strikes a ship

An airship is not `Damageable`. A player cannot select one, monsters leave it alone, no skill, script or NPC gives a cannon to anybody, and the packet of an airship knows only its helm and its captain. Should a source for a cannon turn up, `Damageable` can be added to the finished kind.

## One class with components

The model of spec 003 (entities, 1.2) has one final `Vehicle`. Rejected: keeping three subclasses, since the difference is which packets are sent, how one gets on board and who steers, and that is data. Rejected: an interface "what moves" in `Movement`. A ship knows no geodata, no obstacle and no pursuit; one line would be shared.

## The object in the world, the rules in the slice

`Vehicle` stands in `entity.actor` beside `Door`: where it is, how it sails and who is on board. Tickets, routes, docks, the helm, the licence, the commands and the view events are in the slice `vehicle`. Rejected: the class itself in the slice. Movement asks a player for its ship, and the slice ends the walk of a player who steps ashore, so the two would depend on each other.

## Commands and events before the move

The rules of the slices forbid them any packet, and the old ship classes built packets themselves. So the ships speak in view events first, with the same bytes, and only then their code moves into the slice.

## Its place follows from the time

The place is computed from the start of the leg, not added up step by step. The guard that wakes a ship which has stopped (`monitorTask`) is no longer needed. A long pass may end several legs at once: they are finished one after another, each with what it does at its end.

## Passengers

- One list says who is on board. It belongs to the ship; the player keeps the handle and the place on the deck.
- Putting ashore is work that grows with the crowd, so it goes in portions (`MassWork`, kind `CROWD`). A passenger that logs out or dies before its turn is finished at once.
- A teleport of the ship takes everybody along. Between two passes nobody is without its ship longer than needed, and what is saved in such a moment is a place one can enter the world at.
- Whether each step moves every passenger, or their place is computed when asked for, is decided by the measurement with 500 passengers.

## Fuel

Refuelling and consumption go through one place that changes the licence. The licence joins the transaction of what is paid; the consumption of each minute only marks it changed.
