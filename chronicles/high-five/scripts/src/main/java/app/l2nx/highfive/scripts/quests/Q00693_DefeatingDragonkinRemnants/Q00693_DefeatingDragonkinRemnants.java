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
package app.l2nx.highfive.scripts.quests.Q00693_DefeatingDragonkinRemnants;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.GraciaSeed;
import app.l2nx.highfive.gracia.GraciaSeeds;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import java.util.List;
import java.util.Map;

/**
 * Quest 693 - Defeating Dragonkin Remnants
 * @author Lomka
 */
public final class Q00693_DefeatingDragonkinRemnants implements Script {
    // NPC
    private static final int EDRIC = 32527;

    /** The battles by their difficulty, from 1 on: the templates of their reflections, and what each pays. */
    private static final List<Integer> BATTLES = List.of(123, 124, 125, 126);

    private static final List<Integer> REWARD_CHESTS = List.of(14635, 14636, 14637, 14638);
    private static final Location BATTLEFIELD = new Location(-242754, 219982, -10011);

    // Misc
    private static final int MIN_LEVEL = 75;
    /** The Seed of Destruction stands open. */
    private static final int STABLE = 2;

    // Step
    private static final int DEFEAT_THE_REMNANTS = 1;

    // The battle, MountedTroop, writes these three.
    /** 0 until the battle has begun. */
    private static final QuestCounter DIFFICULTY = QuestCounter.named("difficulty");
    /** How many have gone into the battle together. */
    private static final QuestCounter MEMBERS = QuestCounter.named("members");

    private static final QuestCounter WON = QuestCounter.named("won");

    private final Quests quests;
    private final Items items;
    private final Parties parties;
    private final List<ReflectionScope<Object>> battles;

    Q00693_DefeatingDragonkinRemnants(Reflections reflections, Quests quests, Items items, Parties parties) {
        this.quests = quests;
        this.items = items;
        this.parties = parties;
        battles = BATTLES.stream()
                .map(template -> reflections.of(template, Object.class, Object::new))
                .toList();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 693);

        on.npc(EDRIC).firstTalk(this::greet);
        quest.start(EDRIC)
                .requires(Q00693_DefeatingDragonkinRemnants::isOldEnough, "32527-lowlevel.html")
                .offer("32527-01.htm")
                .requires(click -> hasNotFoughtToday(click.player()), "32527-12.html")
                .pages("32527-02.html", "32527-03.html", "32527-04.htm")
                .accept("32527-05.htm");
        quest.talk(EDRIC).atStep(DEFEAT_THE_REMNANTS).run(this::talk);
        quest.link(EDRIC, "32527-07.html", "32527-08.html", "32527-09.html", "32527-10.html")
                .atStep(DEFEAT_THE_REMNANTS)
                .open();
        quest.link(EDRIC, "reenter").atStep(DEFEAT_THE_REMNANTS).run(this::returnToTheBattle);
    }

    private void greet(Talk talk) {
        final boolean stable = GraciaSeeds.of(GraciaSeed.DESTRUCTION).stage() == STABLE;
        talk.open(stable ? "32527-00.html" : "32527-00a.html");
    }

    private static boolean isOldEnough(Player player) {
        return player.getLevel() >= MIN_LEVEL;
    }

    private static boolean hasNotFoughtToday(Player player) {
        return Reentries.lockedNow(player).stream().noneMatch(BATTLES::contains);
    }

    private void talk(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (!isOldEnough(talk.player())) {
            talk.open("32527-lowlevel.html");
        } else if (hasWon(progress)) {
            final boolean rewarded = reward(talk.player(), progress);
            progress.finishRepeatable();
            talk.open(rewarded ? "32527-reward.html" : "32527-noreward.html");
        } else if (progress.get(DIFFICULTY) > 0) {
            talk.open("32527-11.html");
        } else {
            letTheLeaderChoose(talk);
        }
    }

    private void letTheLeaderChoose(QuestTalk talk) {
        final Player player = talk.player();
        if (player.getParty() == null) {
            talk.open("32527-noparty.html");
        } else if (!parties.leadsParty(player)) {
            talk.open(
                    "32527-noleader.html",
                    Map.of("leader", player.getParty().getLeader().getName()));
        } else {
            parties.partyOf(player).stream()
                    .filter(member -> !isRegistered(member))
                    .findFirst()
                    .ifPresentOrElse(
                            member -> talk.open("32527-noquest.html", Map.of("member", member.getName())),
                            () -> talk.open("32527-06.htm"));
        }
    }

    private boolean isRegistered(Player member) {
        final QuestProgress progress = quests.of(member, getClass());
        return progress.isStarted() && (progress.get(DIFFICULTY) == 0);
    }

    private static boolean hasWon(QuestProgress progress) {
        return progress.get(WON) == 1;
    }

    /** The fewer they were and the harder the battle was, the more likely is a chest. */
    private boolean reward(Player player, QuestProgress progress) {
        final int difficulty = progress.get(DIFFICULTY);
        // Who has begun the quest anew while the battle went on has won one that was never chosen.
        if ((difficulty == 0)
                || (ClockBridge.random().nextInt(1000) >= ((1000 / progress.get(MEMBERS)) * (1 + (difficulty * 2))))) {
            return false;
        }

        items.give(player, REWARD_CHESTS.get(difficulty - 1), 1);
        return true;
    }

    private void returnToTheBattle(QuestClick click) {
        final int difficulty = click.progress().get(DIFFICULTY);
        if ((difficulty == 0) || hasWon(click.progress())) {
            click.openNothingHere();
            return;
        }

        battles.get(difficulty - 1).enter(click.player(), BATTLEFIELD, _ -> {
            loseTheBattle(click);
            return false;
        });
    }

    /** It was over before the player came back, and there is no second one. */
    private static void loseTheBattle(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("32527-noreward.html");
    }
}
