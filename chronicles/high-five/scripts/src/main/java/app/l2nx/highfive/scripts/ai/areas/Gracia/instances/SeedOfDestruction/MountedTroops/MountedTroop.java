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
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SeedOfDestruction.MountedTroops;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00693_DefeatingDragonkinRemnants.Q00693_DefeatingDragonkinRemnants;
import app.l2nx.highfive.util.PolygonTerritory;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * A party fights one of four remnants of the Mounted Troops in the Seed of Destruction, for the quest "Defeating Dragonkin Remnants". The
 * doorman of the first hall holds the way to the second one, and who destroys the machine there has won.
 * @author Lomka, Mobius
 */
@RequiredArgsConstructor
public final class MountedTroop implements Script {
    private static final int TEMPLATE_ID_OF_THE_CHAMBERLAINS = 123;
    private static final int TEMPLATE_ID_OF_THE_SOLDIERS = 124;
    private static final int TEMPLATE_ID_OF_THE_WARRIORS = 125;
    private static final int TEMPLATE_ID_OF_THE_GREAT_WARRIORS = 126;

    private static final int EDRIC = 32527;
    private static final int MACHINE = 18703;
    private static final int TEMPORARY_TELEPORTER = 32602;

    private static final int COMMANDER = 18783;
    private static final int BATTALION_COMMANDER = 18784;
    private static final int WHITE_DRAGON_LEADER = 18785;
    private static final int INFANTRY = 18786;
    private static final int MAGIC_LEADER = 18787;
    private static final int MAGICIAN = 18788;
    private static final int MAGIC_SOLDIER = 18789;
    private static final int HEALER = 18790;
    private static final int[] TROOPS = {
        COMMANDER, BATTALION_COMMANDER, WHITE_DRAGON_LEADER, INFANTRY, MAGIC_LEADER, MAGICIAN, MAGIC_SOLDIER, HEALER
    };

    private static final int MOST_PLAYERS = 9;
    private static final EntryRule[] RULES = {EntryRule.fromLevel(75), EntryRule.near(1000)};

    private static final Location ENTRANCE = new Location(-242754, 219982, -10011);
    private static final Location PLACE_OF_THE_DOORMAN = new Location(-239504, 219984, -10112, 32767);
    private static final Location PLACE_OF_THE_MACHINE = new Location(-238320, 219983, -10112);
    private static final int[] DOORS_OF_THE_SECOND_HALL = {12240001, 12240002};
    private static final Duration UNTIL_THE_DOORS_OPEN = Duration.ofSeconds(2);

    private static final PolygonTerritory FIRST_HALL = hall(1, -10178, -9978, new int[][] {
        {-240766, 219168}, {-240755, 220795}, {-240667, 220889}, {-239595, 220886},
        {-239487, 220765}, {-239490, 219170}, {-239583, 219059}, {-240665, 219065}
    });
    private static final PolygonTerritory SECOND_HALL = hall(2, -10175, -9975, new int[][] {
        {-238353, 219165}, {-238340, 220788}, {-238431, 220888}, {-238933, 220890},
        {-239027, 220789}, {-239034, 219195}, {-238924, 219067}, {-238445, 219065}
    });

    /** What differs from battle to battle. The quest pays by the difficulty. */
    @RequiredArgsConstructor
    private enum Battle {
        CHAMBERLAINS(
                "chamberlains",
                TEMPLATE_ID_OF_THE_CHAMBERLAINS,
                1,
                INFANTRY,
                List.of(new Group(INFANTRY, 3), new Group(MAGIC_SOLDIER, 3)),
                List.of(new Group(INFANTRY, 3), new Group(MAGIC_SOLDIER, 2))),
        SOLDIERS(
                "soldiers",
                TEMPLATE_ID_OF_THE_SOLDIERS,
                2,
                INFANTRY,
                List.of(new Group(WHITE_DRAGON_LEADER, 4), new Group(INFANTRY, 3), new Group(MAGIC_SOLDIER, 3)),
                List.of(new Group(INFANTRY, 4), new Group(MAGIC_SOLDIER, 3))),
        WARRIORS(
                "warriors",
                TEMPLATE_ID_OF_THE_WARRIORS,
                3,
                WHITE_DRAGON_LEADER,
                List.of(
                        new Group(WHITE_DRAGON_LEADER, 1),
                        new Group(INFANTRY, 3),
                        new Group(HEALER, 2),
                        new Group(BATTALION_COMMANDER, 3),
                        new Group(COMMANDER, 1)),
                List.of(new Group(BATTALION_COMMANDER, 3), new Group(MAGICIAN, 3), new Group(INFANTRY, 1))),
        GREAT_WARRIORS(
                "greatWarriors",
                TEMPLATE_ID_OF_THE_GREAT_WARRIORS,
                4,
                COMMANDER,
                List.of(
                        new Group(HEALER, 2),
                        new Group(MAGIC_LEADER, 2),
                        new Group(BATTALION_COMMANDER, 2),
                        new Group(COMMANDER, 3)),
                List.of(
                        new Group(MAGIC_LEADER, 2),
                        new Group(WHITE_DRAGON_LEADER, 5),
                        new Group(BATTALION_COMMANDER, 2)));

        private final String link;
        private final int templateId;
        private final int difficulty;
        private final int doorman;
        private final List<Group> firstHall;
        private final List<Group> secondHall;
    }

    /** So many of one kind. */
    private record Group(int npcId, int count) {}

    private static final class Run {
        /** His handle: others of his kind stand in the halls. */
        private int doorman;
    }

    private final Reflections reflections;
    private final Quests quests;
    private final Parties parties;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Movements movements;

    private static PolygonTerritory hall(int number, int floor, int ceiling, int[][] corners) {
        final PolygonTerritory hall = new PolygonTerritory(number);
        for (int[] corner : corners) {
            hall.add(corner[0], corner[1], floor, ceiling, 0);
        }
        return hall;
    }

    @Override
    public void register(ScriptRegistration on) {
        for (Battle battle : Battle.values()) {
            final ReflectionScope<Run> runs = reflections.of(battle.templateId, Run.class, Run::new);
            on.npc(EDRIC).link(battle.link, click -> enter(click, battle, runs));
            runs.npc(on, battle.doorman).kill(kill -> openTheSecondHall(kill.npc(), runs));
            runs.npc(on, MACHINE).kill(kill -> win(kill.npc(), runs));
        }
    }

    private void enter(Click click, Battle battle, ReflectionScope<Run> runs) {
        final Player leader = click.player();
        if (!isOnTheQuest(leader)) {
            return;
        }

        final List<Player> party = parties.partyOf(leader);
        final List<Player> fighters = party.stream().filter(this::isOnTheQuest).toList();
        final EntryOutcome outcome =
                runs.enterTogether(leader, fighters, ENTRANCE, _ -> mayBegin(click, battle, fighters), RULES);
        if (outcome == EntryOutcome.NEW) {
            click.open("32527-entrance.html");
            fighters.forEach(fighter -> noteTheBattle(progressOf(fighter), battle, party.size()));
            fillTheHalls(leader, battle, runs);
        }
    }

    private QuestProgress progressOf(Player player) {
        return quests.of(player, Q00693_DefeatingDragonkinRemnants.class);
    }

    private boolean isOnTheQuest(Player player) {
        return progressOf(player).isStarted();
    }

    private boolean mayBegin(Click click, Battle battle, List<Player> fighters) {
        final Player leader = click.player();
        if (leader.getParty() == null) {
            leader.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            return false;
        }
        if (!parties.leadsParty(leader)) {
            leader.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }
        if (parties.partyOf(leader).size() > MOST_PLAYERS) {
            leader.tell(MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT);
            return false;
        }

        final Optional<Player> flying =
                fighters.stream().filter(Player::isFlyingMounted).findFirst();
        if (flying.isPresent()) {
            flying.get().tell(MessageKey.YOU_CANNOT_ENTER_A_SEED_WHILE_IN_A_FLYING_TRANSFORMATION_STATE);
            return false;
        }

        // The entry refuses them and names who it is.
        if (fighters.stream().anyMatch(fighter -> hasFoughtToday(fighter, battle))) {
            click.open("32527-instance-lock.html");
        }
        return true;
    }

    /** The entry asks no game master. */
    private static boolean hasFoughtToday(Player fighter, Battle battle) {
        return !fighter.isGM() && Reentries.lockedNow(fighter).contains(battle.templateId);
    }

    private static void noteTheBattle(QuestProgress progress, Battle battle, int members) {
        progress.set(Q00693_DefeatingDragonkinRemnants.DIFFICULTY, battle.difficulty);
        progress.set(Q00693_DefeatingDragonkinRemnants.WON, 0);
        progress.set(Q00693_DefeatingDragonkinRemnants.MEMBERS, members);
    }

    private void fillTheHalls(Player inside, Battle battle, ReflectionScope<Run> runs) {
        final int reflection = inside.getInstanceId();
        runs.of(inside).doorman =
                spawns.spawn(battle.doorman, PLACE_OF_THE_DOORMAN, reflection).getObjectId();
        final Npc machine = spawns.spawn(MACHINE, PLACE_OF_THE_MACHINE, reflection);
        ai.pause(machine);
        movements.immobilize(machine);
        fill(FIRST_HALL, battle.firstHall, reflection);
        fill(SECOND_HALL, battle.secondHall, reflection);
        spawns.spawn(TEMPORARY_TELEPORTER, ENTRANCE, reflection);
    }

    private void fill(PolygonTerritory hall, List<Group> groups, int reflection) {
        for (Group group : groups) {
            for (int number = 0; number < group.count(); number++) {
                final Location place = hall.getRandomPoint();
                place.setHeading(ClockBridge.random().nextInt(65536));
                spawns.spawn(group.npcId(), place, reflection);
            }
        }
    }

    private static void openTheSecondHall(Npc fallen, ReflectionScope<Run> runs) {
        if (fallen.getObjectId() != runs.of(fallen).doorman) {
            return;
        }
        runs.timers(fallen).after(UNTIL_THE_DOORS_OPEN, () -> {
            for (int door : DOORS_OF_THE_SECOND_HALL) {
                runs.openDoor(fallen, door);
            }
        });
    }

    /** Whoever has destroyed the machine, it is the victory of those who were let in and are inside. */
    private void win(Npc machine, ReflectionScope<Run> runs) {
        runs.findAll(machine, TROOPS).stream().filter(npc -> !npc.isDead()).forEach(spawns::despawn);
        runs.members(machine).stream()
                .filter(member -> member.getInstanceId() == machine.getInstanceId())
                .filter(this::isOnTheQuest)
                .forEach(member -> progressOf(member).set(Q00693_DefeatingDragonkinRemnants.WON, 1));
        runs.endIn(machine, GameSettings.REFLECTION.get().closesAfter());
        runs.closeOnceEmpty(machine);
    }
}
