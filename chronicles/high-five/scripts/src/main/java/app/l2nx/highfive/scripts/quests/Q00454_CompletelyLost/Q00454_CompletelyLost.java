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
package app.l2nx.highfive.scripts.quests.Q00454_CompletelyLost;

import static app.l2nx.highfive.scripts.quests.Q00454_CompletelyLost.SoldierEscort.ERMIAN;
import static app.l2nx.highfive.scripts.quests.Q00454_CompletelyLost.SoldierEscort.FAILED;
import static app.l2nx.highfive.scripts.quests.Q00454_CompletelyLost.SoldierEscort.GUARD_THE_SURVIVOR;
import static app.l2nx.highfive.scripts.quests.Q00454_CompletelyLost.SoldierEscort.INJURED_SOLDIER;
import static app.l2nx.highfive.scripts.quests.Q00454_CompletelyLost.SoldierEscort.OUTCOME;
import static app.l2nx.highfive.scripts.quests.Q00454_CompletelyLost.SoldierEscort.SAVED;
import static app.l2nx.highfive.scripts.quests.Q00454_CompletelyLost.SoldierEscort.THEIR_SOLDIER;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Completely Lost (454)
 * @author Zoey76, Mobius
 */
@RequiredArgsConstructor
public final class Q00454_CompletelyLost implements Script {
    // Rewards: a recipe or three pieces, of one of three groups. Each item has the width of its group in the draw of
    // 100, the last one gets the rest.
    private static final List<Group> REWARDS = List.of(
            Group.builder()
                    .width(11)
                    // Sealed Vesper heavy set, shield and accessories
                    .recipes(List.of(15792, 15798, 15795, 15801, 15808, 15804, 15809, 15810, 15811))
                    .pieces(List.of(15660, 15666, 15663, 15667, 15669, 15668, 15769, 15770, 15771))
                    .build(),
            Group.builder()
                    .width(12)
                    // Sealed Vesper leather set and accessories
                    .recipes(List.of(15805, 15796, 15793, 15799, 15802, 15809, 15810, 15811))
                    .pieces(List.of(15672, 15664, 15661, 15670, 15671, 15769, 15770, 15771))
                    .build(),
            Group.builder()
                    .width(11)
                    // Sealed Vesper robe set, sigil and accessories
                    .recipes(List.of(15800, 15803, 15806, 15807, 15797, 15794, 15809, 15810, 15811))
                    .pieces(List.of(15673, 15674, 15675, 15691, 15665, 15662, 15769, 15770, 15771))
                    .build());
    private static final int PIECES = 3;

    private static final int MIN_LEVEL = 84;

    @Builder(toBuilder = true)
    private record Group(int width, List<Integer> recipes, List<Integer> pieces) {}

    private final Quests quests;
    private final Items items;
    private final SoldierEscort escorts;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 454);

        quest.start(INJURED_SOLDIER)
                .daily("32738-02.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32738-03.htm")
                .offer("32738-01.htm")
                .requires(click -> mayJoin(click.npc(), click.player()), "32738-01c.htm")
                .accept("32738-04.htm", this::join);
        // The offer of a soldier depends on who he already goes with.
        quest.talkToHelper(INJURED_SOLDIER, this::mayOffer, this::greet);
        quest.talk(INJURED_SOLDIER).atStep(GUARD_THE_SURVIVOR).run(this::answer);
        quest.talk(ERMIAN).atStep(GUARD_THE_SURVIVOR).run(this::report);
        quest.link(INJURED_SOLDIER, "agree1").atStep(GUARD_THE_SURVIVOR).run(this::departWithTheParty);
        quest.link(INJURED_SOLDIER, "agree2").atStep(GUARD_THE_SURVIVOR).run(this::departAsTheyAre);
        quest.link(INJURED_SOLDIER, "32738-07.html").atStep(GUARD_THE_SURVIVOR).run(this::waitForThem);

        on.npc(INJURED_SOLDIER).sees(escorts::attackTheStranger);
        on.npc(INJURED_SOLDIER).refuseSwings(escorts::stagger);
        on.npc(INJURED_SOLDIER).moveFinished(escorts::arrive);
    }

    private boolean mayOffer(Player player) {
        return (player.getLevel() >= MIN_LEVEL) && quests.of(player, getClass()).mayBegin();
    }

    private void greet(Talk talk) {
        greet(talk.npc(), talk.player(), talk::open);
    }

    private void greet(Npc soldier, Player player, BiConsumer<String, Map<String, String>> open) {
        final Player leader = escorts.leaderOf(soldier);
        if (escorts.hasDeparted(soldier)) {
            open.accept("32738-01c.htm", Map.of());
        } else if (leader == null) {
            open.accept("32738-01.htm", Map.of());
        } else if (areInOneParty(leader, player)) {
            open.accept("32738-01a.htm", Map.of("leader", leader.getName(), "name", player.getName()));
        } else {
            open.accept("32738-01b.htm", Map.of("leader", leader.getName()));
        }
    }

    private boolean mayJoin(Npc soldier, Player player) {
        final Player leader = escorts.leaderOf(soldier);
        return !escorts.hasDeparted(soldier) && ((leader == null) || areInOneParty(leader, player));
    }

    private static boolean areInOneParty(Player leader, Player player) {
        return leader.isInParty() && (leader.getParty() == player.getParty());
    }

    private void join(QuestClick click) {
        final Npc soldier = click.npc();
        // Asked before the player counts: they have no soldier written down yet.
        final Player leader = escorts.add(soldier, click.player());
        click.progress().set(THEIR_SOLDIER, soldier.getObjectId());
        if (leader == null) {
            click.open("32738-04.htm");
        } else {
            click.open("32738-04a.htm", Map.of("leader", leader.getName()));
        }
    }

    private void answer(QuestTalk talk) {
        if (talk.progress().get(OUTCOME) != 0) {
            talk.openNothingHere();
            return;
        }

        final Npc soldier = talk.npc();
        final Player player = talk.player();
        if (escorts.isCompanion(soldier, player)) {
            if (!escorts.hasDeparted(soldier)) {
                talk.open("32738-05.html");
                return;
            }
            escorts.goOnWith(soldier, player);
            talk.open("32738-08.html");
        } else if (isKnownToTheirSoldier(player, talk.progress())) {
            talk.openNothingHere();
        } else {
            // Nobody waits for them any more: they may agree with this one.
            talk.progress().drop();
            if (player.getLevel() < MIN_LEVEL) {
                talk.open("32738-03.htm");
            } else {
                greet(soldier, player, talk::open);
            }
        }
    }

    private boolean isKnownToTheirSoldier(Player player, QuestProgress progress) {
        return World.findObject(progress.get(THEIR_SOLDIER)) instanceof Npc theirs
                && (theirs.getId() == INJURED_SOLDIER)
                && escorts.knows(theirs, player);
    }

    private boolean mayDepart(QuestClick click) {
        return escorts.isCompanion(click.npc(), click.player())
                && (click.progress().get(OUTCOME) == 0)
                && !escorts.hasDeparted(click.npc());
    }

    private void departWithTheParty(QuestClick click) {
        if (!mayDepart(click)) {
            click.openNothingHere();
        } else if (escorts.leaderOf(click.npc()).isInParty()) {
            depart(click);
        } else {
            click.open("32738-05a.html");
        }
    }

    private void departAsTheyAre(QuestClick click) {
        if (mayDepart(click)) {
            depart(click);
        } else {
            click.openNothingHere();
        }
    }

    private void waitForThem(QuestClick click) {
        if (mayDepart(click)) {
            click.open("32738-07.html");
        } else {
            click.openNothingHere();
        }
    }

    private void depart(QuestClick click) {
        escorts.depart(click.npc());
        click.open("32738-06.html");
    }

    private void report(QuestTalk talk) {
        switch (talk.progress().get(OUTCOME)) {
            case FAILED -> {
                talk.progress().finish();
                talk.open("32736-02.html");
            }
            case SAVED -> {
                reward(talk.player());
                talk.progress().finish();
                talk.open("32736-03.html");
            }
            default -> talk.open("32736-01.html");
        }
    }

    private void reward(Player player) {
        final Group group = REWARDS.get(ClockBridge.random().nextInt(REWARDS.size()));
        final int draw = ClockBridge.random().nextInt(100);
        final boolean isRecipe = ClockBridge.random().nextBoolean();
        final List<Integer> table = isRecipe ? group.recipes() : group.pieces();
        items.give(player, table.get(Math.min(draw / group.width(), table.size() - 1)), isRecipe ? 1 : PIECES);
    }
}
