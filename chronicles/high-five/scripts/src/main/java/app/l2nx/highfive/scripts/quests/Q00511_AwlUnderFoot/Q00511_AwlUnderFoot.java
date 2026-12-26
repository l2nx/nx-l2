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
package app.l2nx.highfive.scripts.quests.Q00511_AwlUnderFoot;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Boss;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.Refusal;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.FortressDungeonPause;
import app.l2nx.highfive.scripts.quests.warden.DungeonRow;
import app.l2nx.highfive.scripts.quests.warden.FortressWardens;
import app.l2nx.highfive.scripts.quests.warden.StubbornResistance;
import app.l2nx.highfive.scripts.quests.warden.WardenDungeons;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Awl Under Foot (511)
 * @author Gigiikun
 */
public final class Q00511_AwlUnderFoot implements Script {
    // Items
    private static final int DUNGEON_LEADERS_MARK = 9797;
    private static final int KNIGHTS_EPAULETTE = 9912;

    /** Of each group one comes; only the last one has the mark. */
    private static final List<List<Integer>> RAIDS =
            List.of(List.of(25572, 25575, 25578), List.of(25579, 25582, 25585, 25588), List.of(25589, 25592, 25593));

    /** The raids and those who guard them. */
    private static final int[] PRISONERS = IntStream.rangeClosed(25572, 25595).toArray();

    private static final Location ENTRANCE = new Location(53322, 246380, -6580);
    private static final Location PRISON = new Location(53319, 245814, -6576);

    // Step
    private static final int FORTRESS_DUNGEON = 1;

    // Misc
    private static final int FIRST_TEMPLATE = 22;
    private static final int MIN_LEVEL = 60;
    private static final int REACH_OF_THE_LEADER = 1_000;
    private static final int MARKS = 140;
    private static final int NO_LIMIT = 0;
    private static final Duration UNTIL_THE_NEXT_RAID = Duration.ofMinutes(2);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(6);

    private static final FortressWardens.Pages PAGES = FortressWardens.Pages.builder()
            .stranger("FortressWarden-01.htm")
            .undecided("FortressWarden-02a.htm")
            .bound("FortressWarden-02b.htm")
            .closed("FortressWarden-07.htm")
            .alone("FortressWarden-03.htm")
            .strangerInTheParty("FortressWarden-05.htm")
            .build();

    private final Quests quests;
    private final Items items;
    private final Parties parties;
    private final Spawns spawns;
    private final FortressWardens wardens;
    private final StubbornResistance resistance;

    private final WardenDungeons<Object> dungeons;

    public Q00511_AwlUnderFoot(
            Reflections reflections,
            Quests quests,
            Items items,
            Parties parties,
            Spawns spawns,
            FortressWardens wardens,
            StubbornResistance resistance) {
        this.quests = quests;
        this.items = items;
        this.parties = parties;
        this.spawns = spawns;
        this.wardens = wardens;
        this.resistance = resistance;
        final DungeonRow row = DungeonRow.builder()
                .wardens(FortressWardens.ALL)
                .firstTemplate(FIRST_TEMPLATE)
                .build();
        // Nothing is remembered of a run: the raid that dies tells which one is next.
        dungeons = new WardenDungeons<>(reflections, parties, row, Object.class, Object::new);
    }

    @Override
    public void register(ScriptRegistration on) {
        // The marks are no items of the quest: who gives it up keeps them, and they are paid when it is begun anew.
        final QuestRegistration quest = quests.define(on, 511);
        on.requireItem(KNIGHTS_EPAULETTE);

        for (int warden : FortressWardens.ALL) {
            quest.start(warden)
                    .unless(this::refusalOf, PAGES.stranger(), PAGES.undecided(), PAGES.bound())
                    .requires(player -> player.getLevel() >= MIN_LEVEL, "FortressWarden-00.htm")
                    .offer("FortressWarden-09.htm")
                    .acceptAndShowAgain("FortressWarden-10.htm");
            quest.talk(warden).atStep(FORTRESS_DUNGEON).run(this::talk);
            quest.link(warden, "FortressWarden-11.htm", "FortressWarden-12.htm", "FortressWarden-13.htm")
                    .atStep(FORTRESS_DUNGEON)
                    .open();
            quest.link(warden, "FortressWarden-15.htm").atStep(FORTRESS_DUNGEON).run(click -> {
                click.progress().finishRepeatable();
                click.open("FortressWarden-15.htm");
            });
            // It stands on the warden's own page too, where everybody can follow it.
            on.npc(warden).link("enter", this::enter);
        }

        dungeons.npc(on, PRISONERS).attack(resistance::answer);
        for (int group = 0; group < RAIDS.size(); group++) {
            final int next = group + 1;
            dungeons.npc(on, RAIDS.get(group).stream().mapToInt(id -> id).toArray())
                    .kill(kill -> raidDied(kill.npc(), next));
        }
    }

    private Refusal refusalOf(Player player, Npc warden) {
        return wardens.refusalOf(player, warden, PAGES);
    }

    private void talk(QuestTalk talk) {
        final Player player = talk.player();
        final Refusal refusal = refusalOf(player, talk.npc());
        if (refusal != null) {
            talk.open(refusal.page(), refusal.values());
            return;
        }

        final long marks = items.count(player, DUNGEON_LEADERS_MARK);
        if (marks == 0) {
            talk.open("FortressWarden-10.htm");
        } else if (items.exchange(
                        player, Items.item(DUNGEON_LEADERS_MARK, marks), Items.rewardItem(KNIGHTS_EPAULETTE, marks))
                .isDone()) {
            talk.open("FortressWarden-14.htm");
        }
    }

    private void enter(Click click) {
        final Player leader = click.player();
        if (dungeons.enter(leader, click.npc(), ENTRANCE, _ -> mayBegin(click))) {
            FortressDungeonPause.begin(dungeons.templateOf(click.npc()));
            planRaid(leader, 0);
            click.open("FortressWarden-08.htm", Map.of("clan", leader.getClan().getName()));
        }
    }

    private boolean mayBegin(Click click) {
        final Refusal refusal = refusalAtTheGate(click.player(), click.npc());
        if (refusal != null) {
            click.open(refusal.page(), refusal.values());
        }
        return refusal == null;
    }

    private Refusal refusalAtTheGate(Player player, Npc warden) {
        final Refusal refusal = wardens.refusalAtTheGate(player, warden, dungeons.templateOf(warden), PAGES);
        if (refusal != null) {
            return refusal;
        }

        if (!parties.leadsParty(player)) {
            return new Refusal(
                    "FortressWarden-04.htm",
                    Map.of("leader", player.getParty().getLeader().getName()));
        }
        for (Player member : parties.partyOf(player)) {
            if (!quests.of(member, getClass()).isStarted()) {
                return new Refusal("FortressWarden-05.htm", Map.of("player", member.getName()));
            }
            if (!LocationUtil.checkIfInRange(REACH_OF_THE_LEADER, player, member, true)) {
                return new Refusal("FortressWarden-06.htm", Map.of("player", member.getName()));
            }
        }
        return null;
    }

    private void planRaid(WorldObject inside, int group) {
        final int run = inside.getInstanceId();
        dungeons.around(inside).timers(inside).after(UNTIL_THE_NEXT_RAID, () -> {
            final List<Integer> raids = RAIDS.get(group);
            final int raid = raids.get(ClockBridge.random().nextInt(raids.size()));
            if (spawns.spawn(raid, PRISON, run) instanceof Boss boss) {
                spawns.liftRaidCurse(boss);
            }
        });
    }

    private void raidDied(Npc raid, int next) {
        if (next < RAIDS.size()) {
            planRaid(raid, next);
            return;
        }

        for (Player fighter : dungeons.fightersBeside(raid)) {
            if (quests.of(fighter, getClass()).isAtStep(FORTRESS_DUNGEON)) {
                items.collect(fighter, raid, DUNGEON_LEADERS_MARK, MARKS, NO_LIMIT);
            }
        }
        dungeons.around(raid).endIn(raid, TIME_TO_LEAVE);
    }
}
