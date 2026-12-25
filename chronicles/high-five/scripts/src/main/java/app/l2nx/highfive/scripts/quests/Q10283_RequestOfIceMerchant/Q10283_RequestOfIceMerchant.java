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
package app.l2nx.highfive.scripts.quests.Q10283_RequestOfIceMerchant;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00115_TheOtherSideOfTruth.Q00115_TheOtherSideOfTruth;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Request of Ice Merchant (10283)
 * @author Adry_85
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q10283_RequestOfIceMerchant implements Script {
    // NPCs
    private static final int RAFFORTY = 32020;
    private static final int KIER = 32022;
    private static final int JINIA = 32760;

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final Location BEHIND_THE_PLAYER = new Location(104476, -107535, -3688, 44954);
    /** Enough to read her pages; she must not stay for good when the player who found her never talks to her. */
    private static final Duration STAY_OF_JINIA = Duration.ofMinutes(3);

    private static final Duration FAREWELL_OF_JINIA = Duration.ofSeconds(2);

    private static final int HEAR_THE_STORY = 1;
    private static final int SEARCH_FOR_THE_SWORD = 2;
    private static final int SUDDEN_ENCOUNTER = 3;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    private final CalledNpc jinia = new CalledNpc();

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10283);

        quest.start(RAFFORTY)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q00115_TheOtherSideOfTruth.class)
                                        .isCompleted(),
                        "32020-08.htm")
                .offer("32020-01.htm")
                .pages("32020-03.htm")
                .accept("32020-04.htm");
        quest.talk(RAFFORTY).atStep(HEAR_THE_STORY).open("32020-09.html");
        quest.link(RAFFORTY, "32020-05.html", "32020-06.html")
                .atStep(HEAR_THE_STORY)
                .open();
        quest.link(RAFFORTY, "32020-07.html").atStep(HEAR_THE_STORY).run(click -> {
            click.progress().advanceQuietlyTo(SEARCH_FOR_THE_SWORD);
            click.open("32020-07.html");
        });
        quest.talk(RAFFORTY).atStep(SEARCH_FOR_THE_SWORD, SUDDEN_ENCOUNTER).open("32020-10.html");
        quest.talkAfterwards(RAFFORTY).open("32020-02.html");

        quest.talk(KIER).atStep(SEARCH_FOR_THE_SWORD, SUDDEN_ENCOUNTER).open("32022-01.html");
        quest.link(KIER, "32022-02.html")
                .atStep(SEARCH_FOR_THE_SWORD, SUDDEN_ENCOUNTER)
                .run(this::lookAround);

        quest.talk(JINIA)
                .atStep(SEARCH_FOR_THE_SWORD, SUDDEN_ENCOUNTER)
                .run(talk -> talk.open(jinia.isCalledBy(talk.player()) ? "32760-01.html" : "32760-05.html"));
        quest.link(JINIA, "32760-02.html", "32760-03.html")
                .atStep(SEARCH_FOR_THE_SWORD, SUDDEN_ENCOUNTER)
                .open();
        quest.link(JINIA, "32760-04.html")
                .atStep(SEARCH_FOR_THE_SWORD, SUDDEN_ENCOUNTER)
                .run(this::reward);
        quest.talkAfterwards(JINIA).open("32760-06.html");
    }

    private void lookAround(QuestClick click) {
        final Player player = click.player();
        if (!jinia.isThere()) {
            final Npc called = spawns.spawn(JINIA, BEHIND_THE_PLAYER);
            jinia.set(called, player);
            timers.with(called).after(STAY_OF_JINIA, () -> spawns.despawn(called));
            click.progress().advanceQuietlyTo(SUDDEN_ENCOUNTER);
        }
        click.open(jinia.isCalledBy(player) ? "32022-02.html" : "32022-03.html");
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        if (!jinia.isCalledBy(player)) {
            click.openNothingHere();
            return;
        }

        items.rewardAdena(player, 190_000);
        quests.rewardExperience(player, 627_000, 50_300);
        click.progress().finish();
        click.open("32760-04.html");
        final Npc called = click.npc();
        timers.with(called).after(FAREWELL_OF_JINIA, () -> spawns.despawn(called));
    }
}
