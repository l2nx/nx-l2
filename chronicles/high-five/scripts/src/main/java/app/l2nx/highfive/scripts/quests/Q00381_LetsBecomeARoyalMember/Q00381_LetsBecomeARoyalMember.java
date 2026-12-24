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
package app.l2nx.highfive.scripts.quests.Q00381_LetsBecomeARoyalMember;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Let's Become a Royal Member! (381)
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Q00381_LetsBecomeARoyalMember implements Script {
    // NPCs
    private static final int SANDRA = 30090;
    private static final int SORINT = 30232;

    // Items
    private static final int COLLECTOR_MEMBERSHIP_1 = 3813;
    private static final int KAILS_COIN = 5899;
    private static final int FOUR_LEAF_COIN = 7569;
    private static final int COIN_ALBUM = 5900;

    // Monsters
    private static final int ANCIENT_GARGOYLE = 21018;
    private static final int FALLEN_CHIEF_VERGUS = 27316;

    // Reward
    private static final int ROYAL_MEMBERSHIP = 5898;

    // Misc
    private static final int MIN_LEVEL = 55;

    private static final int COLLECT = 1;

    /** Set when the player has agreed to bring Sandra her coin; the step of the client does not change. */
    private static final QuestCounter HELPS_SANDRA = QuestCounter.named("helpsSandra");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 381).items(KAILS_COIN, FOUR_LEAF_COIN);

        quest.start(SORINT)
                .onlyFor(player -> !isQualified(player) || !items.has(player, ROYAL_MEMBERSHIP))
                .requires(this::isQualified, "30232-02.html")
                .offer("30232-01.htm")
                .accept("30232-03.htm");
        quest.talk(SORINT).atStep(COLLECT).run(this::handIn);
        quest.talk(SANDRA).atStep(COLLECT).run(this::talkToSandra);
        quest.link(SANDRA, "30090-02.html").atStep(COLLECT).run(click -> {
            if ((click.progress().get(HELPS_SANDRA) == 0) && !items.has(click.player(), COIN_ALBUM)) {
                click.progress().set(HELPS_SANDRA, 1);
                quests.playMilestone(click.player());
                click.open("30090-02.html");
            }
        });

        quest.kill(ANCIENT_GARGOYLE)
                .atStep(COLLECT)
                .byKiller()
                .run(kill -> items.collect(kill.player(), kill.npc(), KAILS_COIN, 1, 1, 0.05));
        quest.kill(FALLEN_CHIEF_VERGUS).atStep(COLLECT).byKiller().run(this::takeClover);
    }

    private boolean isQualified(Player player) {
        return (player.getLevel() >= MIN_LEVEL) && items.has(player, COLLECTOR_MEMBERSHIP_1);
    }

    private void takeClover(QuestKill kill) {
        if ((kill.progress().get(HELPS_SANDRA) > 0) && !items.has(kill.player(), FOUR_LEAF_COIN)) {
            items.give(kill.player(), FOUR_LEAF_COIN, 1);
            quests.playMilestone(kill.player());
        }
    }

    private void talkToSandra(QuestTalk talk) {
        if (talk.progress().get(HELPS_SANDRA) == 0) {
            talk.open("30090-01.html");
        } else if (items.has(talk.player(), COIN_ALBUM)) {
            talk.open("30090-05.html");
        } else if (items.has(talk.player(), FOUR_LEAF_COIN)) {
            items.take(talk.player(), FOUR_LEAF_COIN, 1);
            items.give(talk.player(), COIN_ALBUM, 1);
            quests.playMilestone(talk.player());
            talk.open("30090-04.html");
        } else {
            talk.open("30090-03.html");
        }
    }

    private void handIn(QuestTalk talk) {
        final boolean hasAlbum = items.has(talk.player(), COIN_ALBUM);
        final boolean hasCoin = items.has(talk.player(), KAILS_COIN);
        if (!hasAlbum || !hasCoin) {
            talk.open(hasAlbum || hasCoin ? "30232-05.html" : "30232-04.html");
            return;
        }

        items.take(talk.player(), COIN_ALBUM, 1);
        items.give(talk.player(), ROYAL_MEMBERSHIP, 1);
        talk.progress().finish();
        talk.open("30232-06.html");
    }
}
