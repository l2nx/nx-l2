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
package app.l2nx.highfive.scripts.instances.Kamaloka;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public final class Kamaloka implements Script {
    private static final int LUCAS = 30071;
    private static final int MOUEN = 30196;
    private static final int BATHIS = 30332;
    private static final int GOSTA = 30916;
    private static final int MATHIAS = 31340;
    private static final int VISHOTSKY = 31981;
    private static final int[] CAPTAINS = {LUCAS, MOUEN, BATHIS, GOSTA, MATHIAS, VISHOTSKY};
    private static final int ESCAPE_DEVICE = 32496;

    private static final int LEVELS_AROUND = 5;
    private static final int NEAR_THE_LEADER = 1_000;
    private static final Duration UNTIL_THE_RUN_CLOSES = Duration.ofMinutes(5);

    private static final int LESS_DEFENCE = 5699;
    private static final int LESS_MAGIC_DEFENCE = 5700;
    private static final int LESS_ATTACK = 5701;

    private static final int[] TEMPLATE_IDS_OF_THE_HALLS = {57, 58, 60, 61, 63, 64, 66, 67, 69, 70, 72};
    private static final int[] TEMPLATE_IDS_OF_THE_LABYRINTHS = {73, 74, 75, 76, 77, 78, 79, 134};
    private static final Kind HALL = new Kind(6, EntryRule.noneLocked(TEMPLATE_IDS_OF_THE_HALLS));
    private static final Kind LABYRINTH = new Kind(9, EntryRule.noneLocked(TEMPLATE_IDS_OF_THE_LABYRINTHS));

    private static final Location LABYRINTH_ENTRANCE = new Location(-10700, -174882, -10936);

    private static final List<Dungeon> HALLS = List.of(
            Dungeon.builder()
                    .link("0")
                    .captain(BATHIS)
                    .template(57)
                    .level(23)
                    .entrance(new Location(-88429, -220629, -7903))
                    .boss(18554)
                    .build(),
            Dungeon.builder()
                    .link("1")
                    .captain(BATHIS)
                    .template(58)
                    .level(26)
                    .entrance(new Location(-82464, -219532, -7899))
                    .boss(18555)
                    .build(),
            Dungeon.builder()
                    .link("3")
                    .captain(LUCAS)
                    .template(60)
                    .level(33)
                    .entrance(new Location(-89683, -213573, -8106))
                    .boss(18558)
                    .build(),
            Dungeon.builder()
                    .link("4")
                    .captain(LUCAS)
                    .template(61)
                    .level(36)
                    .entrance(new Location(-81413, -213568, -8104))
                    .boss(18559)
                    .build(),
            Dungeon.builder()
                    .link("6")
                    .captain(GOSTA)
                    .template(63)
                    .level(43)
                    .entrance(new Location(-89759, -206143, -8120))
                    .boss(18562)
                    .build(),
            Dungeon.builder()
                    .link("7")
                    .captain(GOSTA)
                    .template(64)
                    .level(46)
                    .entrance(new Location(-81415, -206078, -8107))
                    .boss(18564)
                    .build(),
            Dungeon.builder()
                    .link("9")
                    .captain(MOUEN)
                    .template(66)
                    .level(53)
                    .entrance(new Location(-56999, -219856, -8117))
                    .boss(18566)
                    .build(),
            Dungeon.builder()
                    .link("10")
                    .captain(MOUEN)
                    .template(67)
                    .level(56)
                    .entrance(new Location(-48794, -220261, -8075))
                    .boss(18568)
                    .build(),
            Dungeon.builder()
                    .link("12")
                    .captain(VISHOTSKY)
                    .template(69)
                    .level(63)
                    .entrance(new Location(-56940, -212939, -8072))
                    .boss(18571)
                    .build(),
            Dungeon.builder()
                    .link("13")
                    .captain(VISHOTSKY)
                    .template(70)
                    .level(66)
                    .entrance(new Location(-55566, -206139, -8120))
                    .boss(18573)
                    .build(),
            Dungeon.builder()
                    .link("15")
                    .captain(MATHIAS)
                    .template(72)
                    .level(73)
                    .entrance(new Location(-49805, -206139, -8117))
                    .boss(18577)
                    .build());

    private static final List<Labyrinth> LABYRINTHS = List.of(
            Labyrinth.builder()
                    .dungeon(Dungeon.builder()
                            .link("2")
                            .captain(BATHIS)
                            .template(73)
                            .level(29)
                            .entrance(LABYRINTH_ENTRANCE)
                            .boss(29129)
                            .build())
                    .shaman(22485)
                    .smallBoss(25616)
                    .skillLevel(1)
                    .build(),
            Labyrinth.builder()
                    .dungeon(Dungeon.builder()
                            .link("5")
                            .captain(LUCAS)
                            .template(74)
                            .level(39)
                            .entrance(LABYRINTH_ENTRANCE)
                            .boss(29132)
                            .build())
                    .shaman(22488)
                    .smallBoss(25617)
                    .skillLevel(2)
                    .build(),
            Labyrinth.builder()
                    .dungeon(Dungeon.builder()
                            .link("8")
                            .captain(GOSTA)
                            .template(75)
                            .level(49)
                            .entrance(LABYRINTH_ENTRANCE)
                            .boss(29135)
                            .build())
                    .shaman(22491)
                    .smallBoss(25618)
                    .skillLevel(3)
                    .build(),
            Labyrinth.builder()
                    .dungeon(Dungeon.builder()
                            .link("11")
                            .captain(MOUEN)
                            .template(76)
                            .level(59)
                            .entrance(LABYRINTH_ENTRANCE)
                            .boss(29138)
                            .build())
                    .shaman(22494)
                    .smallBoss(25619)
                    .skillLevel(4)
                    .build(),
            Labyrinth.builder()
                    .dungeon(Dungeon.builder()
                            .link("14")
                            .captain(VISHOTSKY)
                            .template(77)
                            .level(69)
                            .entrance(LABYRINTH_ENTRANCE)
                            .boss(29141)
                            .build())
                    .shaman(22497)
                    .smallBoss(25620)
                    .skillLevel(5)
                    .build(),
            Labyrinth.builder()
                    .dungeon(Dungeon.builder()
                            .link("16")
                            .captain(MATHIAS)
                            .template(78)
                            .level(78)
                            .entrance(LABYRINTH_ENTRANCE)
                            .boss(29144)
                            .build())
                    .shaman(22500)
                    .smallBoss(25621)
                    .skillLevel(6)
                    .build(),
            Labyrinth.builder()
                    .dungeon(Dungeon.builder()
                            .link("17")
                            .captain(MATHIAS)
                            .template(79)
                            .level(81)
                            .entrance(LABYRINTH_ENTRANCE)
                            .boss(29147)
                            .build())
                    .shaman(22503)
                    .smallBoss(25622)
                    .skillLevel(7)
                    .build(),
            Labyrinth.builder()
                    .dungeon(Dungeon.builder()
                            .link("18")
                            .captain(MATHIAS)
                            .template(134)
                            .level(83)
                            .entrance(new Location(22003, -174886, -10900))
                            .boss(25710)
                            .build())
                    .shaman(25706)
                    .smallBoss(25709)
                    .skillLevel(7)
                    .build());

    private final Reflections reflections;
    private final Parties parties;
    private final Spawns spawns;
    private final Casting casting;
    private final Movements movements;

    @Builder(toBuilder = true)
    private record Kind(int mostPlayers, EntryRule oneRunADay) {}

    @Builder(toBuilder = true)
    private record Dungeon(String link, int captain, int template, int level, Location entrance, int boss) {}

    /**
     * @param shaman never spawned itself: the first room, its shaman too, has the id {@code shaman + 1}, the second room
     *     {@code shaman + 2}
     */
    @Builder(toBuilder = true)
    private record Labyrinth(Dungeon dungeon, int shaman, int smallBoss, int skillLevel) {
        private int firstRoom() {
            return shaman + 1;
        }

        private int secondRoom() {
            return shaman + 2;
        }
    }

    private static final class Run {
        private Location outside;
        private int shamanHandle;
    }

    @Override
    public void register(ScriptRegistration on) {
        for (int captain : CAPTAINS) {
            final String page = captain + ".htm";
            on.requirePage(page);
            on.npc(captain).talk(talk -> talk.open(page));
        }

        for (Dungeon dungeon : HALLS) {
            final ReflectionScope<Run> hall = open(on, dungeon);
            on.npc(dungeon.captain()).link(dungeon.link(), click -> enter(click.player(), dungeon, HALL, hall));
        }

        final List<ReflectionScope<Run>> labyrinths =
                LABYRINTHS.stream().map(row -> openLabyrinth(on, row)).toList();
        on.npc(ESCAPE_DEVICE)
                .firstTalk(talk -> talk.open(leadsAParty(talk.player()) ? "32496.htm" : "32496-no.htm"))
                .talk(talk -> leadOut(talk, labyrinths));
    }

    private ReflectionScope<Run> open(ScriptRegistration on, Dungeon dungeon) {
        final ReflectionScope<Run> scope = reflections.of(dungeon.template(), Run.class, Run::new);
        scope.npc(on, dungeon.boss()).died(Reentries::lockRunOf).died(boss -> {
            scope.endIn(boss, UNTIL_THE_RUN_CLOSES);
            scope.closeOnceEmpty(boss);
        });
        return scope;
    }

    private ReflectionScope<Run> openLabyrinth(ScriptRegistration on, Labyrinth row) {
        final Dungeon dungeon = row.dungeon();
        final ReflectionScope<Run> labyrinth = open(on, dungeon);
        on.npc(dungeon.captain()).link(dungeon.link(), click -> {
            if (enter(click.player(), dungeon, LABYRINTH, labyrinth) == EntryOutcome.NEW) {
                fill(labyrinth, click.player());
            }
        });
        labyrinth.npc(on, row.firstRoom()).died(fallen -> {
            if (fallen.getObjectId() == labyrinth.of(fallen).shamanHandle) {
                labyrinth.neverBringBack(fallen, row.firstRoom());
                weakenTheBoss(labyrinth, row, fallen, LESS_DEFENCE);
            }
        });
        labyrinth.npc(on, row.secondRoom()).died(fallen -> {
            if (labyrinth.countAlive(fallen, row.secondRoom()) == 0) {
                weakenTheBoss(labyrinth, row, fallen, LESS_MAGIC_DEFENCE);
            }
        });
        labyrinth
                .npc(on, row.smallBoss())
                .died(Reentries::lockRunOf)
                .died(fallen -> weakenTheBoss(labyrinth, row, fallen, LESS_ATTACK));
        return labyrinth;
    }

    private EntryOutcome enter(Player player, Dungeon dungeon, Kind kind, ReflectionScope<Run> scope) {
        final EntryRule level = EntryRule.meeting(
                member -> Math.abs(member.getLevel() - dungeon.level()) <= LEVELS_AROUND,
                MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
        // The entry asks no rule of who comes back.
        final ViewEvent refusal = scope.hasRun(player) && !player.isGM() ? level.refusalOf(player, player) : null;
        if (refusal != null) {
            player.tell(refusal);
            return EntryOutcome.REFUSED;
        }

        final Location outside = new Location(player);
        final EntryOutcome outcome = scope.enterTogether(
                player,
                parties.partyOf(player),
                dungeon.entrance(),
                leader -> mayBegin(leader, kind),
                level,
                EntryRule.near(NEAR_THE_LEADER),
                kind.oneRunADay());
        if (outcome == EntryOutcome.NEW) {
            scope.setExit(player, outside);
            scope.of(player).outside = outside;
            scope.spawnGroup(player, "boss");
        }
        return outcome;
    }

    private boolean mayBegin(Player leader, Kind kind) {
        final MessageKey refusal = refusalOf(leader, kind);
        if (refusal != null) {
            leader.tell(refusal);
        }
        return refusal == null;
    }

    private MessageKey refusalOf(Player player, Kind kind) {
        if (!player.isInParty()) {
            return MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER;
        }
        if (!parties.leadsParty(player)) {
            return MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER;
        }
        return parties.partyOf(player).size() > kind.mostPlayers()
                ? MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT
                : null;
    }

    private void fill(ReflectionScope<Run> labyrinth, Player leader) {
        final List<Npc> firstRoom = labyrinth.spawnGroup(leader, "firstRoom");
        final Npc shaman = firstRoom.get(ClockBridge.random().nextInt(firstRoom.size()));
        spawns.neverBringBack(shaman);
        labyrinth.of(leader).shamanHandle = shaman.getObjectId();

        labyrinth.spawnGroup(leader, "secondRoom");
        labyrinth.spawnGroup(leader, "miniboss");
        labyrinth.spawnGroup(leader, "wayOut");
    }

    private void weakenTheBoss(ReflectionScope<Run> labyrinth, Labyrinth row, Npc fallen, int skillId) {
        final Npc boss = labyrinth.find(fallen, row.dungeon().boss());
        // The labyrinth stays open for a while after the boss, and its rooms can still fall.
        if (boss != null) {
            casting.strikeEach(List.of(boss), new SkillHolder(skillId, row.skillLevel()));
        }
    }

    private boolean leadsAParty(Player player) {
        return player.isInParty() && parties.leadsParty(player);
    }

    /** No release: those led out stay members of the run and may come back into it. */
    private void leadOut(Talk talk, List<ReflectionScope<Run>> labyrinths) {
        final Player leader = talk.player();
        final Npc device = talk.npc();
        labyrinths.stream()
                .filter(labyrinth -> labyrinth.isInside(device))
                .filter(labyrinth ->
                        leadsAParty(leader) && labyrinth.members(device).contains(leader))
                .forEach(labyrinth -> {
                    final Location outside = labyrinth.of(device).outside;
                    parties.partyOf(leader).stream()
                            .filter(member -> member.getInstanceId() == device.getInstanceId())
                            .forEach(member -> movements.teleport(member, outside, 0));
                });
    }
}
