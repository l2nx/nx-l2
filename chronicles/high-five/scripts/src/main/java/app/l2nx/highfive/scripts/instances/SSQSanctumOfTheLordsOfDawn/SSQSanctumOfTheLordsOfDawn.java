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
package app.l2nx.highfive.scripts.instances.SSQSanctumOfTheLordsOfDawn;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00195_SevenSignsSecretRitualOfThePriests.Q00195_SevenSignsSecretRitualOfThePriests;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * The Sanctum of the Lords of Dawn: in the shape of a guard one player sneaks past the real ones to the bookshelf with the contract. Who
 * is noticed goes back to the last corner.
 *
 * @author Adry_85
 */
public final class SSQSanctumOfTheLordsOfDawn implements Script {
    private static final int TEMPLATE_ID = 111;
    private static final int LIGHT_OF_DAWN = 32575;
    private static final int PASSWORD_ENTRY_DEVICE = 32577;
    private static final int IDENTITY_CONFIRM_DEVICE = 32578;
    private static final int DARKNESS_OF_DAWN = 32579;
    private static final int BOOKSHELF = 32580;
    private static final int GUARD = 18834;
    private static final int GUARD_WHO_KNOWS_THE_SHAPE = 18835;
    private static final int GUARD_WHO_KNOWS_ALL_FACES = 27351;

    private static final int IDENTITY_CARD = 13822;
    private static final int SHAPE_OF_A_GUARD = 113;
    /** Of the quest that leads here. */
    private static final int STEAL_THE_CONTRACT = 3;

    private static final Location ENTRANCE = new Location(-76161, 213401, -7120);
    private static final Location OUTSIDE = new Location(-12585, 122305, -2989);
    private static final Location AWAY_FROM_THE_BOOKSHELF = new Location(-75925, 213399, -7128);

    private static final List<Corner> CORNERS = List.of(
            new Corner("save_point1", new Location(-75775, 213415, -7120)),
            new Corner("save_point2", new Location(-74959, 209240, -7472)),
            new Corner("save_point3", new Location(-77699, 208905, -7640)),
            new Corner("save_point4", new Location(-79939, 205857, -7888)));

    private static final int DOOR_TO_THE_STORAGE = 17240001;
    private static final int DOOR_TO_THE_RITUAL = 17240003;
    private static final int DOOR_TO_THE_BOOKSHELF = 17240005;

    private static final int LOOK_OF_A_GUARD = 5978;
    private static final Duration LENGTH_OF_THE_LOOK = Duration.ofSeconds(2);
    private static final Duration UNTIL_THE_PRIESTS_COME = Duration.ofSeconds(35);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);

    private final Quests quests;
    private final Items items;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Speech speech;
    private final Scenes scenes;
    private final ReflectionScope<Run> sanctum;
    private final ScriptState<Watch> watches = ScriptState.of(Watch.class, Watch::new);

    /** @param guards the group of the template that sends whom it notices to this place */
    @Builder(toBuilder = true)
    private record Corner(String guards, Location place) {}

    private static final class Run {
        private boolean hasOpenedTheStorage;
        /** By the handle of the guard, which stays when it comes back. */
        private final Map<Integer, Location> corners = new HashMap<>();
    }

    private static final class Watch {
        private TimerScope look;
    }

    SSQSanctumOfTheLordsOfDawn(
            Reflections reflections,
            Quests quests,
            Items items,
            Timers timers,
            Spawns spawns,
            Movements movements,
            NpcAi ai,
            Speech speech,
            Scenes scenes) {
        sanctum = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        this.quests = quests;
        this.items = items;
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.ai = ai;
        this.speech = speech;
        this.scenes = scenes;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(LIGHT_OF_DAWN).talk(this::enter);
        sanctum.npc(on, GUARD, GUARD_WHO_KNOWS_THE_SHAPE, GUARD_WHO_KNOWS_ALL_FACES)
                .aggroRange(approach -> notice(approach.npc(), approach.player()));
        sanctum.npc(on, IDENTITY_CONFIRM_DEVICE).talk(this::putTheCardIn);
        sanctum.npc(on, PASSWORD_ENTRY_DEVICE).talk(talk -> {
            sanctum.openDoor(talk.npc(), DOOR_TO_THE_BOOKSHELF);
            talk.open("32577-01.html");
        });
        sanctum.npc(on, DARKNESS_OF_DAWN).talk(talk -> {
            sanctum.leave(talk.player(), OUTSIDE);
            talk.open("32579-01.html");
        });
        sanctum.npc(on, BOOKSHELF).talk(talk -> {
            sanctum.endIn(talk.npc(), TIME_TO_LEAVE);
            movements.teleport(talk.player(), AWAY_FROM_THE_BOOKSHELF);
            talk.open("32580-01.html");
        });
    }

    private void enter(Talk talk) {
        final Player player = talk.player();
        if (!quests.of(player, Q00195_SevenSignsSecretRitualOfThePriests.class).isAtStep(STEAL_THE_CONTRACT)
                || !isDisguised(player)) {
            talk.open("32575-02.html");
            return;
        }

        if (sanctum.enterTogether(player, List.of(player), ENTRANCE, _ -> true) == EntryOutcome.NEW) {
            final Run run = sanctum.of(player);
            for (Corner corner : CORNERS) {
                sanctum.spawnGroupInTurn(
                        player.getInstanceId(),
                        corner.guards(),
                        guard -> run.corners.put(guard.getObjectId(), corner.place()));
            }
        }
        talk.open("32575-01.html");
    }

    private boolean isDisguised(Player player) {
        return items.has(player, IDENTITY_CARD) && (Shapes.idOf(player) == SHAPE_OF_A_GUARD);
    }

    private void notice(Npc guard, Player intruder) {
        ai.pause(guard);
        Replication.emit(guard, SkillAnimationPlayed.of(guard, intruder, LOOK_OF_A_GUARD, 1, (int)
                LENGTH_OF_THE_LOOK.toMillis()));
        final Watch watch = watches.of(guard);
        if ((watch.look == null) || !watch.look.isRunning()) {
            // Of the guard alone: it has to act again, whatever becomes of the intruder.
            watch.look = timers.with(guard);
            watch.look.after(LENGTH_OF_THE_LOOK, () -> sendBack(guard, intruder));
        }
    }

    private void sendBack(Npc guard, Player intruder) {
        speech.say(
                guard,
                switch (guard.getId()) {
                    case GUARD_WHO_KNOWS_THE_SHAPE ->
                        NpcStringId.HOW_DARE_YOU_INTRUDE_WITH_THAT_TRANSFORMATION_GET_LOST;
                    case GUARD_WHO_KNOWS_ALL_FACES ->
                        NpcStringId.WHO_ARE_YOU_A_NEW_FACE_LIKE_YOU_CAN_T_APPROACH_THIS_PLACE;
                    default -> NpcStringId.INTRUDER_PROTECT_THE_PRIESTS_OF_DAWN;
                });
        // The intruder may have left the run or the game since the guard noticed them.
        if (intruder.isOnline() && (intruder.getInstanceId() == guard.getInstanceId())) {
            movements.teleport(intruder, sanctum.of(guard).corners.get(guard.getObjectId()));
        }
        ai.forgive(guard, intruder);
        ai.resume(guard);
    }

    private void putTheCardIn(Talk talk) {
        final Player player = talk.player();
        if (!isDisguised(player)) {
            talk.open("32578-02.html");
            return;
        }

        final Npc device = talk.npc();
        final Run run = sanctum.of(device);
        if (run.hasOpenedTheStorage) {
            sanctum.openDoor(device, DOOR_TO_THE_RITUAL);
            scenes.forPlayers(sanctum.members(device)).movie(Movie.SSQ_RITUAL_OF_PRIEST);
            // Of the run: the priests come whatever becomes of the player, or it could not be finished.
            sanctum.timers(device).after(UNTIL_THE_PRIESTS_COME, () -> bringThePriests(device));
        } else {
            run.hasOpenedTheStorage = true;
            sanctum.openDoor(device, DOOR_TO_THE_STORAGE);
            player.tell(MessageKey.BY_USING_THE_INVISIBLE_SKILL_SNEAK_INTO_THE_DAWN_S_DOCUMENT_STORAGE);
            player.tell(MessageKey.MALE_GUARDS_CAN_DETECT_THE_CONCEALMENT_BUT_THE_FEMALE_GUARDS_CANNOT);
            player.tell(
                    MessageKey
                            .FEMALE_GUARDS_NOTICE_THE_DISGUISES_FROM_FAR_AWAY_BETTER_THAN_THE_MALE_GUARDS_DO_SO_BEWARE);
        }
        // Each device serves once; by its data it would come back.
        spawns.neverBringBack(device);
        spawns.despawn(device);
        talk.open("32578-01.html");
    }

    private void bringThePriests(Npc device) {
        sanctum.spawnGroup(device, "high_priest_of_dawn");
        sanctum.members(device)
                .forEach(member ->
                        member.tell(MessageKey.BY_USING_THE_SKILL_OF_EINHASAD_S_HOLY_SWORD_DEFEAT_THE_EVIL_LILIMS));
    }
}
