/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.ai.others.Minigame;

import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Disposition;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * Sumiel in the Monastery of Silence: nine furnaces light up in some order, and who lights them in the same order gets a treasure chest. He
 * stands in two rooms.
 *
 * @author nonom
 */
@RequiredArgsConstructor
public final class Minigame implements Script {
    private static final int SUMIEL = 32758;
    private static final int FURNACE = 18913;
    private static final int TREASURE_CHEST = 18911;

    /** From Sumiel to each furnace of his room; the other room is much farther away. */
    private static final int ROOM = 1000;

    private static final int UNLIT_TORCHLIGHT = 15540;
    private static final int TORCHLIGHT = 15485;
    private static final int TORCH_LIGHT = 9059;

    private static final Location OUTSIDE_THE_DOOR = new Location(113187, -85388, -3424);
    private static final Location GREYMORE = new Location(118833, -80589, -2688);

    private static final int LENGTH_OF_THE_ORDER = 9;
    private static final int ATTEMPTS = 3;

    private static final int LIT = 1;
    private static final int OUT = 2;

    private static final Duration UNTIL_ALL_LIGHT_UP = Duration.ofSeconds(1);
    private static final Duration UNTIL_THE_ORDER = Duration.ofSeconds(5);
    private static final Duration BETWEEN_TWO = Duration.ofSeconds(3);
    private static final Duration A_LIGHT = Duration.ofSeconds(2);
    private static final Duration FIRST_WARNING = Duration.ofSeconds(120);
    private static final Duration SECOND_WARNING = Duration.ofSeconds(180);
    private static final Duration TIME_TO_PLAY = Duration.ofSeconds(190);
    private static final Duration UNTIL_THE_NEXT_GAME = Duration.ofSeconds(4);
    private static final Duration OF_A_CHEST = Duration.ofMinutes(3);

    private static final ScriptState<Room> ROOMS = ScriptState.of(Room.class, Room::new);

    private final Items items;
    private final Movements movements;
    private final NpcAi ai;
    private final Neighbours neighbours;
    private final Scenes scenes;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    /** On Sumiel. */
    private static final class Room {
        /** The one before, when nobody plays; {@code null} when nobody has played yet. */
        private Game game;

        private boolean isPlayed() {
            return (game != null) && !game.over;
        }
    }

    /** Who plays it is the target of Sumiel. */
    @RequiredArgsConstructor
    private static final class Game {
        private final List<Integer> furnaceHandles;
        private final List<Integer> order;
        private final TimerScope course;
        /** Each puts a furnace out, also after the end of the game. */
        private final TimerScope lights;

        /** How many of the order have been shown, or lit in this attempt. */
        private int done;

        private int attempt = 1;
        private boolean listening;
        private boolean over;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SUMIEL)
                .firstTalk(Minigame::greet)
                .pages("32758-06.html")
                .link("restart", this::begin)
                .link("teleport1", click -> movements.teleport(click.player(), OUTSIDE_THE_DOOR))
                .link("teleport2", click -> movements.teleport(click.player(), GREYMORE));
        // Else the torch could not be aimed at it.
        on.npc(FURNACE)
                .spawn(furnace -> ai.takeSide(furnace, Disposition.DUMMY))
                .skillSeen(this::hearOfATorch);
        on.npc(TREASURE_CHEST).spawn(this::leaveForAWhile);
    }

    private void leaveForAWhile(Npc chest) {
        ai.pause(chest);
        timers.with(chest).after(OF_A_CHEST, () -> spawns.despawn(chest));
    }

    private static void greet(Talk talk) {
        final Room room = ROOMS.of(talk.npc());
        final WorldObject who = talk.npc().getTarget();
        if (who == null) {
            talk.open(room.isPlayed() ? "32758-08.html" : "32758.html");
        } else if (who != talk.player()) {
            talk.open("32758-04.html");
        } else {
            talk.open(
                    switch (room.game.attempt) {
                        case 1 -> "32758-07.html";
                        case 2 -> "32758-02.html";
                        default -> "32758-03.html";
                    });
        }
    }

    private void begin(Click click) {
        final Npc sumiel = click.npc();
        final Player player = click.player();
        if ((sumiel.getTarget() != null) && (sumiel.getTarget() != player)) {
            click.open("32758-04.html");
            return;
        }

        switch (items.exchange(player, item(UNLIT_TORCHLIGHT, 1), item(TORCHLIGHT, 1))) {
            case DONE -> begin(sumiel, player);
            case NOT_ENOUGH -> click.open("32758-05.html");
            case REFUSED -> {
                // The player has read why.
            }
        }
    }

    private void begin(Npc sumiel, Player player) {
        final Room room = ROOMS.of(sumiel);
        if (room.game != null) {
            room.game.course.cancelAll();
            room.game.lights.cancelAll();
        }
        speech.say(sumiel, NpcStringId.THE_FURNACE_WILL_GO_OUT_WATCH_AND_SEE);
        ai.aimAt(sumiel, player);

        final List<Integer> furnaces = neighbours.of(sumiel, ROOM, FURNACE).stream()
                .map(Npc::getObjectId)
                .toList();
        final List<Integer> order = Stream.generate(
                        () -> furnaces.get(ClockBridge.random().nextInt(furnaces.size())))
                .limit(LENGTH_OF_THE_ORDER)
                .toList();
        final Game game = new Game(furnaces, order, timers.with(sumiel), timers.with(sumiel));
        room.game = game;

        game.course.after(UNTIL_ALL_LIGHT_UP, () -> lightAll(game));
        game.course.after(UNTIL_THE_ORDER, () -> showTheNext(sumiel, game));
        game.course.after(FIRST_WARNING, () -> speech.say(sumiel, NpcStringId.THERE_S_ABOUT_1_MINUTE_LEFT));
        game.course.after(SECOND_WARNING, () -> speech.say(sumiel, NpcStringId.THERE_S_JUST_10_SECONDS_LEFT));
        game.course.after(TIME_TO_PLAY, () -> {
            speech.say(sumiel, NpcStringId.TIME_IS_UP_AND_YOU_HAVE_FAILED_ANY_MORE_WILL_BE_DIFFICULT);
            end(sumiel, game);
        });
    }

    private void showTheNext(Npc sumiel, Game game) {
        if (game.done < game.order.size()) {
            light(game, game.order.get(game.done));
            game.done++;
            game.course.after(BETWEEN_TWO, () -> showTheNext(sumiel, game));
        } else {
            speech.say(sumiel, NpcStringId.NOW_LIGHT_THE_FURNACE_S_FIRE);
            lightAll(game);
            game.done = 0;
            game.listening = true;
        }
    }

    private void lightAll(Game game) {
        game.furnaceHandles.forEach(handle -> light(game, handle));
    }

    private void light(Game game, int furnaceHandle) {
        if (World.findObject(furnaceHandle) instanceof Npc furnace) {
            scenes.changeLook(furnace, LIT);
            game.lights.after(A_LIGHT, () -> scenes.changeLook(furnace, OUT));
        }
    }

    /** Each furnace around hears of every skill. */
    private void hearOfATorch(SkillSeen seen) {
        if ((seen.skill().getId() != TORCH_LIGHT) || !seen.targets().contains(seen.npc())) {
            return;
        }
        for (Npc sumiel : neighbours.of(seen.npc(), ROOM, SUMIEL)) {
            final Game game = ROOMS.of(sumiel).game;
            if ((game != null) && game.listening && (sumiel.getTarget() == seen.caster())) {
                answer(sumiel, game, seen);
            }
        }
    }

    private void answer(Npc sumiel, Game game, SkillSeen torch) {
        final int furnace = torch.npc().getObjectId();
        if (game.order.get(game.done) == furnace) {
            game.done++;
            if (game.done < game.order.size()) {
                light(game, furnace);
                return;
            }
            spawns.spawnNear(TREASURE_CHEST, torch.caster().getLocation());
            speech.say(sumiel, NpcStringId.OH_YOU_VE_SUCCEEDED);
            endSoon(sumiel, game);
        } else if (game.attempt < ATTEMPTS) {
            speech.say(sumiel, NpcStringId.AH_IS_THIS_FAILURE_BUT_IT_LOOKS_LIKE_I_CAN_KEEP_GOING);
            game.attempt++;
            game.done = 0;
        } else {
            speech.say(sumiel, NpcStringId.AH_I_VE_FAILED_GOING_FURTHER_WILL_BE_DIFFICULT);
            endSoon(sumiel, game);
        }
        lightAll(game);
    }

    private void endSoon(Npc sumiel, Game game) {
        game.listening = false;
        game.course.after(UNTIL_THE_NEXT_GAME, () -> end(sumiel, game));
    }

    private void end(Npc sumiel, Game game) {
        game.course.cancelAll();
        game.listening = false;
        game.over = true;
        ai.aimAt(sumiel, null);
    }
}
