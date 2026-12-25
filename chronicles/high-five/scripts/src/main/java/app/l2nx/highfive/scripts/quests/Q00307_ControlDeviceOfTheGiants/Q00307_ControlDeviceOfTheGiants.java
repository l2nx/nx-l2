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
package app.l2nx.highfive.scripts.quests.Q00307_ControlDeviceOfTheGiants;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Control Device of the Giants (307)
 * @author Gladicek, malyelfik
 */
@RequiredArgsConstructor
public final class Q00307_ControlDeviceOfTheGiants implements Script {
    /** Before it nobody can call Hekaton Prime again. */
    private static final ServerValue AGAIN_AT = ServerValue.named("Q00307_ControlDeviceOfTheGiants", "againAt");

    // NPC
    private static final int DROPH = 32711;

    // RB
    private static final int GORGOLOS = 25681;
    private static final int LAST_TITAN_UTENUS = 25684;
    private static final int GIANT_MARPANAK = 25680;
    private static final int HEKATON_PRIME = 25687;

    // Items
    private static final int SUPPORT_ITEMS = 14850;
    private static final int CET_1_SHEET = 14851;
    private static final int CET_2_SHEET = 14852;
    private static final int CET_3_SHEET = 14853;
    private static final int[] SHEETS = {CET_1_SHEET, CET_2_SHEET, CET_3_SHEET};

    // Locations
    private static final Location LAIR_OF_GORGOLOS = new Location(186214, 61591, -4152);
    private static final Location LAIR_OF_UTENUS = new Location(187554, 60800, -4984);
    private static final Location LAIR_OF_MARPANAK = new Location(193432, 53922, -4368);
    private static final Location HEKATON_SPAWN = new Location(191777, 56197, -7624);

    // Misc
    private static final int MIN_LEVEL = 79;
    private static final int NO_LIMIT = 0;
    private static final Duration RESPAWN_DELAY = Duration.ofHours(1);
    private static final Duration HEKATON_WAITS = Duration.ofMinutes(10);

    private static final int DEFEAT_HEKATON = 1;
    private static final int RETURN_TO_DROPH = 2;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final CalledNpc hekaton = new CalledNpc();

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 307);

        quest.start(DROPH)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32711-02.htm")
                .offer("32711-01.htm")
                .pages("32711-03.htm")
                .accept(
                        "32711-04.html",
                        click -> click.open(items.hasAll(click.player(), SHEETS) ? "32711-04a.html" : "32711-04.html"));
        quest.link(DROPH, "32711-05.html", "32711-06.html")
                .atStep(DEFEAT_HEKATON)
                .open();
        showOnTheMap(quest, "32711-05a.html", LAIR_OF_GORGOLOS);
        showOnTheMap(quest, "32711-05b.html", LAIR_OF_UTENUS);
        showOnTheMap(quest, "32711-05c.html", LAIR_OF_MARPANAK);
        quest.talk(DROPH).atStep(DEFEAT_HEKATON).run(this::askForTheSheets);
        quest.link(DROPH, "spawn").atStep(DEFEAT_HEKATON).run(this::callHekaton);
        quest.talk(DROPH).atStep(RETURN_TO_DROPH).run(this::reward);

        hunt(quest, GORGOLOS, CET_1_SHEET);
        hunt(quest, LAST_TITAN_UTENUS, CET_2_SHEET);
        hunt(quest, GIANT_MARPANAK, CET_3_SHEET);
        quest.kill(HEKATON_PRIME).atStep(DEFEAT_HEKATON).byEveryMember().run(this::defeatHekaton);
    }

    private static void showOnTheMap(QuestRegistration quest, String page, Location lair) {
        quest.link(DROPH, page).atStep(DEFEAT_HEKATON).run(click -> {
            Radar.flag(click.player(), lair.getX(), lair.getY(), lair.getZ());
            click.open(page);
        });
    }

    private void hunt(QuestRegistration quest, int raid, int sheet) {
        quest.kill(raid)
                .atStep(DEFEAT_HEKATON)
                .byRandomMember()
                .run(kill -> items.collect(kill.player(), kill.npc(), sheet, 1, NO_LIMIT));
    }

    private void askForTheSheets(QuestTalk talk) {
        if (hekaton.isThere()) {
            talk.open("32711-09.html");
        } else {
            talk.open(items.hasAll(talk.player(), SHEETS) ? "32711-08.html" : "32711-07.html");
        }
    }

    private void callHekaton(QuestClick click) {
        final Player player = click.player();
        if (!items.hasAll(player, SHEETS)) {
            click.openNothingHere();
            return;
        }
        if (hekaton.isThere()) {
            click.open("32711-09.html");
            return;
        }
        if (AGAIN_AT.get() > ClockBridge.wallMillis()) {
            click.open("32711-09a.html");
            return;
        }

        for (int sheet : SHEETS) {
            items.take(player, sheet, 1);
        }
        final Npc called = spawns.spawn(HEKATON_PRIME, HEKATON_SPAWN);
        hekaton.set(called, player);
        timers.with(called).every(HEKATON_WAITS, () -> leaveUnlessFighting(called));
        click.open("32711-09.html");
    }

    private void leaveUnlessFighting(Npc called) {
        // The kill is told a while after the death.
        if (!called.isDead() && !called.isInCombat()) {
            spawns.despawn(called);
        }
    }

    /** Who has beaten him without a party gets nothing. */
    private void defeatHekaton(QuestKill kill) {
        if (kill.player().isInParty()) {
            kill.progress().advanceTo(RETURN_TO_DROPH);
            AGAIN_AT.set(ClockBridge.wallMillis() + RESPAWN_DELAY.toMillis());
        }
    }

    private void reward(QuestTalk talk) {
        items.give(talk.player(), SUPPORT_ITEMS, 1);
        talk.progress().finishRepeatable();
        talk.open("32711-10.html");
    }
}
