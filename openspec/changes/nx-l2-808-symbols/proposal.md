# Symbols do what their descriptions say

## Why

- Nine skills put a symbol on the ground that works on those around it. Two of them differ from their descriptions: the curse of Day of Doom stays for up to 120 seconds after its victim has left, and the Anti-Summoning Field sends away the servitors of enemies alone.
- Nothing says what a symbol does when its owner dies, or in a crowd.

## What Changes

- The curse ends within seconds outside the area.
- The Anti-Summoning Field sends away every servitor outside a peace zone, and its owner answers for those of strangers with a PvP flag.
- A dead owner gets no PvP flag for what the symbol goes on doing.
- Whoever stands around a symbol is reached in portions, so a crowd does not hold up the world.

## Impact

- **Code:** the script `NpcBuffers`, which also runs the totems and the birthday cakes.
- **Data:** `NpcBuffersData.xml` (whom the field means), skill 5145 (how long the curse lasts).
- **API, other repositories:** none.

## Out of scope

- The Anti-Summoning Field also slows and takes buffs of speed away by its description. The data have no numbers for it; the question is open.
- Volcano, Cyclone, Raging Waves and Gehenna put up no symbol: they are channelled.
