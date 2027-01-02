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
package app.l2nx.highfive.scripts.custom.events.Rabbits;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.event.StartableEvent;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Pack;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.awt.Rectangle;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Chests are hidden on Fantasy Isle for ten minutes. Whoever has been turned into a rabbit can find and open them.
 * @author Gnacik, Zoey76
 */
@RequiredArgsConstructor
public final class Rabbits implements Script, StartableEvent {
    private static final int SNOWDEN = 900101;
    private static final int CHEST = 900102;
    private static final int CHESTS = 76;
    private static final Duration TIME = Duration.ofMinutes(10);

    private static final Location PLACE_OF_SNOWDEN = new Location(-59227, -56939, -2039, 64106);
    private static final int WEST = -60653;
    private static final int EAST = -58772;
    private static final int NORTH = -58146;
    private static final int SOUTH = -55830;
    private static final int GROUND = -2030;
    /** Beside Snowden, without a way in. */
    private static final Rectangle HOUSE = new Rectangle(-59920, -57072, 384 + 1, 352 + 1);

    private static final int MAGIC_EYE = 629;
    private static final int TORNADO = 630;
    private static final SkillHolder TO_A_RABBIT = new SkillHolder(2428, 1);
    private static final SkillHolder RAID_CURSE = new SkillHolder(4515, 1);
    private static final int SHAPE_OF_A_RABBIT = 105;

    // Item, the roll of 100 that has to be passed for it, least and most of it; nothing for a roll of 0.
    // @formatter:off
    private static final int[][] LOOT = {
        {1540, 80, 10, 15}, // Quick Healing Potion
        {1538, 60, 5, 10}, // Blessed Scroll of Escape
        {3936, 40, 5, 10}, // Blessed Scroll of Resurrection
        {6387, 25, 5, 10}, // Blessed Scroll of Resurrection for Pets
        {22025, 15, 5, 10}, // Powerful Healing Potion
        {6622, 10, 1, 1}, // Giant's Codex
        {20034, 5, 1, 1}, // Revita-Pop
        {20004, 0, 1, 1} // Energy Ginseng
    };
    // @formatter:on

    private final Casting casting;
    private final Drops drops;
    private final EventStarts starts;
    private final Movements movements;
    private final NpcAi ai;
    private final Scenes scenes;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final Life world = Lives.begin();
    private final ScriptState<Search> searches = ScriptState.of(Search.class, this::noSearch);

    /** All by their handles. */
    @RequiredArgsConstructor
    private static final class Search {
        private final TimerScope course;
        private final List<Integer> npcs = new ArrayList<>();
        private final Set<Integer> rabbits = new LinkedHashSet<>();
        private Pack chests = new Pack();
        private int stillToCome;
    }

    @Override
    public void register(ScriptRegistration on) {
        if (!starts.define(on, this)) {
            return;
        }
        on.npc(SNOWDEN).firstTalk("900101.htm").pages("900101-1.htm").link("transform", this::turnIntoARabbit);
        on.npc(CHEST)
                .firstTalk("900102.htm")
                .skillSeen(this::skillSeen)
                .attack(this::struck)
                .kill(kill -> countAsGone(kill.npc()));
    }

    private Search noSearch() {
        return new Search(timers.with(world));
    }

    private Search search() {
        return searches.of(world);
    }

    @Override
    public boolean isRunning() {
        return search().course.isRunning();
    }

    @Override
    public void begin() {
        final Search search = search();
        search.npcs.add(spawns.spawn(SNOWDEN, PLACE_OF_SNOWDEN).getObjectId());
        search.chests = new Pack();
        search.stillToCome = CHESTS;
        for (int i = 0; i < CHESTS; i++) {
            search.course.inTurn(() -> {
                final Npc chest = hideAChest();
                search.stillToCome--;
                search.npcs.add(chest.getObjectId());
                search.chests.add(List.of(chest));
            });
        }
        speech.announce(ServerLineShown.announcing(ScriptText.RABBITS_CHESTS)
                .number((int) TIME.toMinutes())
                .build());
        search.course.after(TIME, this::timeIsUp);
    }

    private Npc hideAChest() {
        int x;
        int y;
        do {
            x = ClockBridge.random().nextInt(WEST, EAST + 1);
            y = ClockBridge.random().nextInt(NORTH, SOUTH + 1);
        } while (HOUSE.contains(x, y));
        final Npc chest = spawns.spawn(CHEST, new Location(x, y, GROUND));
        movements.immobilize(chest);
        ai.pause(chest);
        scenes.hide(chest);
        return chest;
    }

    private void turnIntoARabbit(Click click) {
        final Player player = click.player();
        if (Shapes.isTransformed(player) || Shapes.isInStance(player)) {
            casting.endTransformation(player);
        }
        casting.strike(click.npc(), player, TO_A_RABBIT);
        search().rabbits.add(player.getObjectId());
    }

    private void skillSeen(SkillSeen seen) {
        final Npc chest = seen.npc();
        // A chest opens once.
        if (chest.isDecayed()) {
            return;
        }
        final int skill = seen.skill().getId();
        if (chest.isInvisible()) {
            if ((skill == MAGIC_EYE)
                    && chest.isInsideRadius2D(seen.caster(), seen.skill().getAffectRange())) {
                scenes.show(chest);
            }
        } else if ((skill == TORNADO) && seen.targets().contains(chest)) {
            drop(chest, seen.caster());
            spawns.despawn(chest);
            countAsGone(chest);
        }
    }

    private void countAsGone(Npc chest) {
        final Search search = search();
        if (isRunning() && search.chests.fell(chest) && (search.stillToCome == 0)) {
            speech.announce(ServerLineShown.announcement(ScriptText.RABBITS_NO_CHESTS));
            cancel();
        }
    }

    private void struck(Attack attack) {
        final boolean byTheTornado = (attack.skill() != null) && (attack.skill().getId() == TORNADO);
        if (isRunning() && !byTheTornado) {
            casting.strike(attack.npc(), attack.player(), RAID_CURSE);
        }
    }

    private void drop(Npc chest, Player finder) {
        final RandomGenerator random = ClockBridge.random();
        final int roll = random.nextInt(100);
        for (int[] drop : LOOT) {
            if (roll > drop[1]) {
                drops.drop(chest, finder, drop[0], random.nextInt(drop[2], drop[3] + 1));
                return;
            }
        }
    }

    private void timeIsUp() {
        announce(ScriptText.EVENT_TIME_UP);
        cancel();
    }

    @Override
    public void cancel() {
        final Search search = search();
        search.course.cancelAll();
        final TimerScope leaving = timers.with(world);
        search.npcs.forEach(handle -> leaving.inTurn(() -> takeAway(handle)));
        search.npcs.clear();
        search.rabbits.forEach(handle -> leaving.inTurn(() -> turnBack(handle)));
        search.rabbits.clear();
        announce(ScriptText.EVENT_OVER);
    }

    /** The handle may belong to somebody else once its NPC is gone. */
    private void takeAway(int handle) {
        if ((World.findObject(handle) instanceof Npc npc) && ((npc.getId() == SNOWDEN) || (npc.getId() == CHEST))) {
            spawns.despawn(npc);
        }
    }

    private void turnBack(int handle) {
        final Player player = World.getPlayer(handle);
        if ((player != null) && (Shapes.idOf(player) == SHAPE_OF_A_RABBIT)) {
            casting.endTransformation(player);
        }
    }

    private void announce(ScriptText line) {
        speech.announce(ServerLineShown.announcing(line)
                .text(ScriptText.NAME_OF_RABBITS)
                .build());
    }
}
