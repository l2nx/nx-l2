## Decisions

- **The new slices hold only what the map asks for.** The rules of residences and cursed weapons still live in the managers; they come here when they are moved.
- **`Compass` is read at each zone check of a walking player.** It makes nothing while the answer stays the same. Zones overlap: altered comes first, then siege, PvP, a dungeon of the Seven Signs, peace.
- **Who walks out of a siege zone into the open is flagged for PvP.** The rule was hidden in the compass and stays with it, since both ask what the place was before. Walking from a siege into a town flags nobody, as
  before.
- **State is read when the event is made,** on the world loop, and not while the packet is written.
- **The request for the fortresses is answered before the character is in the world too,** as before; the others only in the world.
- **No request costs more than a packet** in the budget of a client. Opening the map may bring eight of them, and a higher price would cut off an honest player who opens it again and again. The longest answer, the
  clan halls, has 3 KB. Nothing is kept between requests.
- **Kept as they were:** the request for the castles also brings the places of the party; no answer comes while no cursed weapon has appeared; the control room of a large fortress is shown as taken.
- **557:** numbers and layouts come from servers of protocols near 557; no recording has them.
