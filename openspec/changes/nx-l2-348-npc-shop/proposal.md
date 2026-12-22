## Why

The rules of the shop of an NPC (who may deal, prices, taxes, stock, refund) lived in three High Five client packets, and its windows were High Five packets built by hand. A 557 client could not
open a shop. A player who sent what the server did not expect was kicked, even when only their window was old.

## What Changes

- Slice `shop` holds the rules. `Shops` opens the window of a merchant, of the community board and of a game master, remembers what was shown, and admits each deal only against it.
- Three commands (`BuyFromShop`, `SellToShop`, `TakeRefund`) and two view events (`ShopOffersShown`, `ShopSellListShown`), read and written by both protocols.
- **Players:** a deal is refused with a reason and never punished; a price changed by a new tax or a reload brings the window anew; the mercenary managers of the castles charge the price they show; who loses
  a castle, a rank or the function of a clan hall can no longer buy from a window that is still open.
- For High Five every byte of the two windows stays.

Out of scope:

- Multisell: the next delivery.
- The share and the castle of the tax (#497), the tickets without a rate (#510).
- The preview of equipment, the seeds of the manor.

## Impact

- Slices `shop`, `npcservice`; `Merchant` loses its windows; `OpenShopHandler`, `HomeBoard`, `AdminShop`, `ManorManager`, `CastleChamberlain`, `CastleMercenaryManager`, `ClanHallManager` call `Shops`.
- `RequestBuyItem`, `RequestSellItem`, `RequestRefundItem` are gone.
