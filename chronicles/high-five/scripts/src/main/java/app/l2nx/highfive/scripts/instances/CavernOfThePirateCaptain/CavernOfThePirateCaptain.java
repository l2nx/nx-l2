/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.instances.CavernOfThePirateCaptain;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Cavern Of The Pirate Captain (Day Dream) instance Zone.
 * @author St3eT
 */
@RequiredArgsConstructor
public final class CavernOfThePirateCaptain implements Script {
    private static final int PATHFINDER = 32713;
    private static final int CANDLE = 32705;

    private static final int TEMPLATE_ID_60 = 133;
    private static final int TEMPLATE_ID_60_NIGHT = 114;
    private static final int TEMPLATE_ID_83 = 135;

    private static final List<Integer> GUARDS_60 = List.of(29023, 29027, 29026);

    private static final List<Integer> GUARDS_83 = List.of(29182, 29185, 29184);
    private static final int VEIL_MASTER_60 = 29024;
    private static final int VEIL_MASTER_83 = 29183;
    private static final int GUARDS_STAND_WITHIN = 350;

    private static final int NEAR_THE_LEADER = 1_000;
    private static final List<Location> ENTRANCES = List.of(
            new Location(52684, 219989, -3496), new Location(52669, 219120, -3224), new Location(52672, 219439, -3312));

    private static final int FIRST_FLOOR = -3498;
    private static final List<Integer> FLOORS = List.of(FIRST_FLOOR, -3226, -2954);

    private static final List<Candlestick> CANDLESTICKS = List.of(
            new Candlestick(new Location(53313, 220133, FIRST_FLOOR), List.of(Room.SOUTH_WEST)),
            new Candlestick(new Location(53313, 218079, FIRST_FLOOR), List.of(Room.NORTH_WEST)),
            new Candlestick(new Location(54240, 221045, FIRST_FLOOR), List.of(Room.SOUTH_WEST)),
            new Candlestick(
                    new Location(54325, 219095, FIRST_FLOOR), List.of(Room.MIDDLE, Room.SOUTH_WEST, Room.NORTH_WEST)),
            new Candlestick(new Location(54240, 217155, FIRST_FLOOR), List.of(Room.NORTH_WEST)),
            new Candlestick(
                    new Location(55257, 220028, FIRST_FLOOR), List.of(Room.MIDDLE, Room.SOUTH_WEST, Room.SOUTH_EAST)),
            new Candlestick(
                    new Location(55257, 218172, FIRST_FLOOR), List.of(Room.MIDDLE, Room.NORTH_WEST, Room.NORTH_EAST)),
            new Candlestick(new Location(56280, 221045, FIRST_FLOOR), List.of(Room.SOUTH_EAST)),
            new Candlestick(
                    new Location(56195, 219095, FIRST_FLOOR), List.of(Room.MIDDLE, Room.SOUTH_EAST, Room.NORTH_EAST)),
            new Candlestick(new Location(56280, 217155, FIRST_FLOOR), List.of(Room.NORTH_EAST)),
            new Candlestick(new Location(57215, 220133, FIRST_FLOOR), List.of(Room.SOUTH_EAST)),
            new Candlestick(new Location(57215, 218079, FIRST_FLOOR), List.of(Room.NORTH_EAST)));

    private static final int BLUE_CANDLES = 4;
    // Weapons nobody sees: the candle holds its flame as one.
    private static final int FLAME = 15280;
    private static final int RED_FLAME = 15281;
    private static final int BLUE_FLAME = 15302;
    private static final Duration UNTIL_IT_BURNS = Duration.ofMillis(500);
    private static final Duration UNTIL_IT_SHOWS_ITS_COLOUR = Duration.ofMillis(3_500);
    private static final Duration UNTIL_ZAKEN_COMES = Duration.ofMillis(5_500);
    private static final Duration LINE_STAYS = Duration.ofSeconds(6);

    private static final int SEALED_VORPAL_RING = 15763;
    private static final int SEALED_VORPAL_EARRING = 15764;
    private static final int NEAR_ZAKEN = 1_500;
    private static final List<Prize> PRIZES = List.of(
            Prize.builder()
                    .until(Duration.ofMinutes(5))
                    .chance(50)
                    .item(SEALED_VORPAL_RING)
                    .build(),
            Prize.builder()
                    .until(Duration.ofMinutes(10))
                    .chance(30)
                    .item(SEALED_VORPAL_EARRING)
                    .build(),
            Prize.builder()
                    .until(Duration.ofMinutes(15))
                    .chance(25)
                    .item(SEALED_VORPAL_RING)
                    .build());

    private final Reflections reflections;
    private final Parties parties;
    private final Timers timers;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Scenes scenes;
    private final Items items;

    private final ScriptState<Candle> candles = ScriptState.of(Candle.class, Candle::new);

    @Builder(toBuilder = true)
    private record Cavern(
            String link,
            ReflectionScope<Run> runs,
            int fromLevel,
            int fewest,
            int most,
            int zaken,
            List<Integer> guards,
            int veilMaster,
            boolean difficult) {}

    @RequiredArgsConstructor
    private enum Room {
        SOUTH_WEST(new Location(54240, 220133, FIRST_FLOOR)),
        NORTH_WEST(new Location(54240, 218073, FIRST_FLOOR)),
        MIDDLE(new Location(55265, 219095, FIRST_FLOOR)),
        SOUTH_EAST(new Location(56289, 220133, FIRST_FLOOR)),
        NORTH_EAST(new Location(56289, 218073, FIRST_FLOOR));

        private final Location middle;
    }

    /** @param rooms each has it among its four candles; a red one calls guards into the first */
    @Builder(toBuilder = true)
    private record Candlestick(Location place, List<Room> rooms) {}

    @Builder(toBuilder = true)
    private record Prize(Duration until, int chance, int item) {}

    private static final class Run {
        private Location hidingPlace;
        private int bluesLit;
    }

    private static final class Candle {
        private Location room;
        private boolean blue;
        private boolean lit;
    }

    @Override
    public void register(ScriptRegistration on) {
        final List<Cavern> caverns = caverns();
        final NpcHooks pathfinder = on.npc(PATHFINDER);
        for (Cavern cavern : caverns) {
            pathfinder.link(cavern.link(), click -> enter(click.player(), cavern));
            cavern.runs().npc(on, cavern.zaken()).died(Reentries::lockRunOf).kill(kill -> end(kill.npc(), cavern));
        }
        // Not one hook per cavern: the candles are shared, and each first-talk hook would answer the click.
        on.npc(CANDLE)
                .firstTalk(talk -> caverns.stream()
                        .filter(cavern -> cavern.runs().isInside(talk.npc()))
                        .forEach(cavern -> light(talk, cavern)));
    }

    private List<Cavern> caverns() {
        final Cavern byDay = Cavern.builder()
                .link("enter60")
                .runs(reflections.of(TEMPLATE_ID_60, Run.class, Run::new))
                .fromLevel(55)
                .fewest(9)
                .most(27)
                .zaken(29176)
                .guards(GUARDS_60)
                .veilMaster(VEIL_MASTER_60)
                .build();
        return List.of(
                byDay,
                byDay.toBuilder()
                        .link("enter60night")
                        .runs(reflections.of(TEMPLATE_ID_60_NIGHT, Run.class, Run::new))
                        .fewest(72)
                        .most(450)
                        .zaken(29022)
                        .build(),
                byDay.toBuilder()
                        .link("enter83")
                        .runs(reflections.of(TEMPLATE_ID_83, Run.class, Run::new))
                        .fromLevel(78)
                        .zaken(29181)
                        .guards(GUARDS_83)
                        .veilMaster(VEIL_MASTER_83)
                        .difficult(true)
                        .build());
    }

    private void enter(Player player, Cavern cavern) {
        final List<Player> raid = parties.raidOf(player);
        final EntryOutcome outcome = cavern.runs()
                .enterTogether(
                        player,
                        raid,
                        _ -> oneOf(ENTRANCES),
                        _ -> mayBegin(player, raid.size(), cavern),
                        EntryRule.fromLevel(cavern.fromLevel()),
                        EntryRule.near(NEAR_THE_LEADER));
        if (outcome == EntryOutcome.NEW) {
            hideZaken(player, cavern);
        }
    }

    private boolean mayBegin(Player player, int raiders, Cavern cavern) {
        if (player.isGM()) {
            return true;
        }

        final MessageKey refusal = refusalOf(player, raiders, cavern);
        if (refusal != null) {
            player.tell(refusal);
        }
        return refusal == null;
    }

    private MessageKey refusalOf(Player player, int raiders, Cavern cavern) {
        if (player.getParty() == null) {
            return MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER;
        }
        if (!parties.leadsRaid(player)) {
            return MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER;
        }
        // Also the message for too few raiders.
        return (raiders < cavern.fewest()) || (raiders > cavern.most())
                ? MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT
                : null;
    }

    private void hideZaken(Player leader, Cavern cavern) {
        final int reflection = leader.getInstanceId();
        final int floorOfZaken = oneOf(FLOORS);
        final Room roomOfZaken = oneOf(List.of(Room.values()));
        for (int floor : FLOORS) {
            for (Candlestick candlestick : CANDLESTICKS) {
                final Candle candle = candles.of(spawns.spawn(CANDLE, onFloor(floor, candlestick.place()), reflection));
                candle.room = onFloor(floor, candlestick.rooms().getFirst().middle);
                candle.blue = (floor == floorOfZaken) && candlestick.rooms().contains(roomOfZaken);
            }
        }

        final Location hidingPlace = onFloor(floorOfZaken, roomOfZaken.middle);
        cavern.runs().of(leader).hidingPlace = hidingPlace;
        final Npc zaken = spawns.spawn(cavern.zaken(), hidingPlace, reflection);
        scenes.hide(zaken);
        ai.pause(zaken);
    }

    private void light(Talk talk, Cavern cavern) {
        final Npc npc = talk.npc();
        final Player player = talk.player();
        final Candle candle = candles.of(npc);
        if (candle.lit) {
            return;
        }

        candle.lit = true;
        final TimerScope flame = timers.with(npc);
        flame.after(UNTIL_IT_BURNS, () -> scenes.arm(npc, FLAME));
        if (candle.blue) {
            flame.after(UNTIL_IT_SHOWS_ITS_COLOUR, () -> scenes.arm(npc, BLUE_FLAME));
            countTheBlue(npc, cavern);
        } else {
            flame.after(UNTIL_IT_SHOWS_ITS_COLOUR, () -> raiseTheAlarm(npc, player, cavern));
        }
    }

    private void countTheBlue(Npc candle, Cavern cavern) {
        final Run run = cavern.runs().of(candle);
        run.bluesLit++;
        if (run.bluesLit == BLUE_CANDLES) {
            timers.with(candle).after(UNTIL_ZAKEN_COMES, () -> showZaken(candle, run.hidingPlace, cavern));
        }
    }

    private void raiseTheAlarm(Npc candle, Player player, Cavern cavern) {
        // A closing cavern forgets its NPCs at once but deletes them, and ends their timers, some passes later.
        if (cavern.runs().find(candle, CANDLE) == null) {
            return;
        }
        scenes.arm(candle, RED_FLAME);
        showLine(candle, NpcStringId.THE_CANDLES_CAN_LEAD_YOU_TO_ZAKEN_DESTROY_HIM, cavern);
        final Location room = candles.of(candle).room;
        final int reflection = candle.getInstanceId();
        final Player enemy = raidersInside(candle, cavern).contains(player) ? player : nearestRaider(candle, cavern);
        sendAt(enemy, cavern.guards(), room, reflection);
        sendAt(enemy, List.of(cavern.veilMaster()), room, reflection);
    }

    private void showZaken(Npc candle, Location hidingPlace, Cavern cavern) {
        final Npc zaken = cavern.runs().find(candle, cavern.zaken());
        if (zaken == null) {
            return;
        }
        if (cavern.difficult()) {
            showLine(candle, NpcStringId.WHO_DARES_AWAKEN_THE_MIGHTY_ZAKEN, cavern);
        }
        scenes.show(zaken);
        ai.resume(zaken);

        sendAt(nearestRaider(candle, cavern), cavern.guards(), hidingPlace, candle.getInstanceId());
    }

    /** @return {@code null} when nobody of the raid is inside */
    private static Player nearestRaider(Npc candle, Cavern cavern) {
        return raidersInside(candle, cavern).stream()
                .min(Comparator.comparingDouble(candle::calculateDistance3D))
                .orElse(null);
    }

    private void showLine(Npc inside, NpcStringId line, Cavern cavern) {
        scenes.forPlayers(cavern.runs().playersInside(inside)).screenLine(line, LINE_STAYS);
    }

    /** @param enemy {@code null} for guards that only stand in the middle of the room */
    private void sendAt(Player enemy, List<Integer> guards, Location room, int reflection) {
        if (enemy == null) {
            guards.forEach(guard -> spawns.spawn(guard, room, reflection));
            return;
        }
        for (int guard : guards) {
            final Location place = new Location(
                    room.getX() + ClockBridge.random().nextInt(GUARDS_STAND_WITHIN),
                    room.getY() + ClockBridge.random().nextInt(GUARDS_STAND_WITHIN),
                    room.getZ());
            ai.attack(spawns.spawn(guard, place, reflection), enemy);
        }
    }

    private void end(Npc zaken, Cavern cavern) {
        if (cavern.difficult()) {
            drawPrizes(zaken, cavern);
        }
        cavern.runs().endIn(zaken, GameSettings.REFLECTION.get().closesAfter());
        cavern.runs().closeOnceEmpty(zaken);
    }

    private void drawPrizes(Npc zaken, Cavern cavern) {
        final Duration taken = cavern.runs().age(zaken);
        PRIZES.stream()
                .filter(prize -> taken.compareTo(prize.until()) <= 0)
                .findFirst()
                .ifPresent(prize -> raidersInside(zaken, cavern).stream()
                        .filter(raider -> raider.isInsideRadius3D(zaken, NEAR_ZAKEN))
                        .filter(_ -> ClockBridge.random().nextInt(100) < prize.chance())
                        .forEach(raider -> items.give(raider, prize.item(), 1)));
    }

    /** Without visitors, who were not let in with the raid and are not locked with it. */
    private static List<Player> raidersInside(Npc inside, Cavern cavern) {
        return cavern.runs().members(inside).stream()
                .filter(member -> member.getInstanceId() == inside.getInstanceId())
                .toList();
    }

    private static Location onFloor(int floor, Location place) {
        return new Location(place.getX(), place.getY(), floor);
    }

    private static <T> T oneOf(List<T> all) {
        return all.get(ClockBridge.random().nextInt(all.size()));
    }
}
