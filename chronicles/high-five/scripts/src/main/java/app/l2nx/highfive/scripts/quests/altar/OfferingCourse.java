/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.altar;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the quests take in which a player lays an offering on an altar and defeats the boss that comes for it. */
@Component
@RequiredArgsConstructor
public class OfferingCourse {
    private static final int MIN_LEVEL = 73;
    private static final int DYES_FOR_THE_TROPHY = 5;
    /** Of 1000; the last of the six has the 165 that are left. */
    private static final int PARTS_FOR_A_DYE = 167;

    private static final int LAY_THE_OFFERING = 1;
    private static final int DEFEAT_THE_BOSS = 2;
    private static final int RETURN = 3;

    /** 1 while the player has come to the altar in vain, since the boss was there, and still has the offering to lay. */
    private static final QuestCounter STILL_TO_LAY = QuestCounter.named("stillToLay");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    public void register(ScriptRegistration on, Offering offering) {
        final BossCalls calls = new BossCalls(offering.boss(), spawns, speech, timers);
        final QuestRegistration quest =
                quests.define(on, offering.questId()).items(offering.offering(), offering.trophy());
        final Offering.Pages pages = offering.pages();

        quest.start(offering.giver())
                .requires(player -> player.getLevel() >= MIN_LEVEL, pages.lowLevel())
                .requires(player -> items.has(player, offering.voucher()), pages.noVoucher())
                .offer(pages.offer())
                .accept(pages.accepted(), click -> begin(click, offering));
        quest.giveAgain(
                items,
                offering.giver(),
                offering.offering(),
                progress ->
                        progress.isAtStep(LAY_THE_OFFERING) || (progress.get(STILL_TO_LAY) == 1) || !calls.isTaken(),
                LAY_THE_OFFERING,
                DEFEAT_THE_BOSS);
        quest.talk(offering.giver()).atStep(LAY_THE_OFFERING).open(pages.reminder());
        quest.talk(offering.giver()).atStep(DEFEAT_THE_BOSS).open(pages.unfinished());
        quest.talk(offering.giver()).atStep(RETURN).run(talk -> askForTheTrophy(talk, offering, calls));
        quest.link(offering.giver(), pages.paid()).atStep(RETURN).run(click -> reward(click, offering));

        quest.talk(offering.altar())
                .atStep(LAY_THE_OFFERING)
                .run(talk -> talk.open(offering.altarPage(firstLook(talk.player(), offering, calls))));
        quest.link(offering.altar(), offering.altarPage("-02.html"))
                .atStep(LAY_THE_OFFERING, DEFEAT_THE_BOSS)
                .run(click -> click.open(
                        offering.altarPage(layTheOffering(click.player(), click.progress(), offering, calls))));
        quest.talk(offering.altar()).atStep(DEFEAT_THE_BOSS, RETURN).run(talk -> lookAgain(talk, offering, calls));

        quest.kill(offering.boss().npcId())
                .atStep(offering.countsFromStep(), DEFEAT_THE_BOSS, RETURN)
                .byEveryMember()
                .run(kill -> giveTheTrophy(kill, offering));
        on.npc(offering.boss().npcId())
                .died(_ -> offering.boss().comesAt().set(BossCalls.drawReturn().toEpochMilli()));
    }

    private void begin(QuestClick click, Offering offering) {
        items.take(click.player(), offering.voucher(), 1);
        items.give(click.player(), offering.offering(), 1);
        click.open(offering.pages().accepted());
    }

    /** A player who has lost the trophy gets the offering again, to call the boss for a new one. */
    private void askForTheTrophy(QuestTalk talk, Offering offering, BossCalls calls) {
        if (hasTrophy(talk.player(), offering)) {
            talk.open(offering.pages().finished());
            return;
        }

        if (!calls.isTaken() && !items.owns(talk.player(), offering.offering())) {
            items.give(talk.player(), offering.offering(), 1);
        }
        talk.open(offering.pages().unfinished());
    }

    private String firstLook(Player player, Offering offering, BossCalls calls) {
        if (calls.isTaken()) {
            return "-05.html";
        }
        return items.has(player, offering.offering()) ? "-01.html" : "-04.html";
    }

    private void lookAgain(QuestTalk talk, Offering offering, BossCalls calls) {
        if (hasTrophy(talk.player(), offering)) {
            talk.open(offering.altarPage("-05.html"));
        } else if (calls.isTaken()) {
            talk.open(offering.altarPage("-03.html"));
        } else {
            talk.open(offering.altarPage(layTheOffering(talk.player(), talk.progress(), offering, calls)));
        }
    }

    /** @return the ending of the page that tells what has happened */
    private String layTheOffering(Player player, QuestProgress progress, Offering offering, BossCalls calls) {
        if (!items.has(player, offering.offering())) {
            return "-04.html";
        }

        if (progress.isAtStep(LAY_THE_OFFERING)) {
            progress.advanceTo(DEFEAT_THE_BOSS);
        }
        if (calls.isTaken()) {
            progress.set(STILL_TO_LAY, 1);
            return "-03.html";
        }
        items.take(player, offering.offering(), 1);
        progress.set(STILL_TO_LAY, 0);
        calls.call(player, () -> {});
        return "-02.html";
    }

    /** A trophy that was lost can be won again. */
    private void giveTheTrophy(QuestKill kill, Offering offering) {
        if (!hasTrophy(kill.player(), offering)) {
            items.give(kill.player(), offering.trophy(), 1);
            kill.progress().advanceTo(RETURN);
        }
    }

    private void reward(QuestClick click, Offering offering) {
        if (!hasTrophy(click.player(), offering)) {
            click.open(offering.pages().noTrophy());
            return;
        }

        final int dye = offering.dyes().get(ClockBridge.random().nextInt(1000) / PARTS_FOR_A_DYE);
        items.reward(click.player(), dye, DYES_FOR_THE_TROPHY);
        click.progress().finishRepeatable();
        click.open(offering.pages().paid());
    }

    private boolean hasTrophy(Player player, Offering offering) {
        return items.has(player, offering.trophy());
    }
}
