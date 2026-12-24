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
package app.l2nx.highfive.scripts.quests.Q00363_SorrowfulSoundOfFlute;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Sorrowful Sound of Flute (363)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00363_SorrowfulSoundOfFlute implements Script {
    // NPCs
    private static final int ALDO = 30057;
    private static final int HOLVAS = 30058;
    private static final int POITAN = 30458;
    private static final int RANSPO = 30594;
    private static final int OPIX = 30595;
    private static final int NANARIN = 30956;
    private static final int BARBADO = 30959;

    // Items
    private static final int EVENT_CLOTHES = 4318;
    private static final int NANARINS_FLUTE = 4319;
    private static final int SABRINS_BLACK_BEER = 4320;
    private static final int THEME_OF_SOLITUDE = 4420;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int WISHES = 3;
    private static final int CHANCE_FOR_EACH_FRIEND_ASKED = 20;

    private static final int LISTEN_TO_THE_DWARVES = 1;
    private static final int LEARN_THE_FAVORITES = 2;
    private static final int DELIVER_THE_GIFT = 3;
    private static final int TELL_THE_RESPONSE = 4;

    private static final Map<Integer, QuestCounter> FRIENDS_ASKED = Map.of(
            ALDO, QuestCounter.named("aldoAsked"),
            HOLVAS, QuestCounter.named("holvasAsked"),
            POITAN, QuestCounter.named("poitanAsked"),
            RANSPO, QuestCounter.named("ranspoAsked"),
            OPIX, QuestCounter.named("opixAsked"));
    private static final QuestCounter GIFT_LIKED = QuestCounter.named("giftLiked");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 363).items(EVENT_CLOTHES, NANARINS_FLUTE, SABRINS_BLACK_BEER);

        quest.start(NANARIN)
                .offer("30956-01.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30956-03.htm")
                .accept("START", click -> click.open("30956-02.htm"));
        quest.talk(NANARIN).atStep(LISTEN_TO_THE_DWARVES, LEARN_THE_FAVORITES).open("30956-04.html");
        quest.talk(NANARIN).atStep(DELIVER_THE_GIFT).open("30956-08.html");
        quest.talk(NANARIN).atStep(TELL_THE_RESPONSE).run(this::hearTheResponse);
        gift(quest, "30956-05.html", EVENT_CLOTHES);
        gift(quest, "30956-06.html", NANARINS_FLUTE);
        gift(quest, "30956-07.html", SABRINS_BLACK_BEER);

        FRIENDS_ASKED.forEach((friend, asked) -> quest.talk(friend).atAnyStep().run(talk -> askFriend(talk, asked)));

        quest.talk(BARBADO).atStep(DELIVER_THE_GIFT).run(this::deliver);
        quest.talk(BARBADO).atStep(TELL_THE_RESPONSE).open("30959-03.html");
    }

    private void gift(QuestRegistration quest, String page, int gift) {
        quest.link(NANARIN, page)
                .atStep(LISTEN_TO_THE_DWARVES, LEARN_THE_FAVORITES)
                .run(click -> {
                    items.give(click.player(), gift, 1);
                    click.progress().advanceTo(DELIVER_THE_GIFT);
                    click.open(page);
                });
    }

    private void askFriend(QuestTalk talk, QuestCounter asked) {
        final QuestProgress progress = talk.progress();
        final int friend = talk.npc().getId();
        if (progress.get(asked) > 0) {
            talk.open(friend + "-04.html");
        } else if (progress.isAtStep(LISTEN_TO_THE_DWARVES, LEARN_THE_FAVORITES)) {
            progress.set(asked, 1);
            progress.advanceTo(LEARN_THE_FAVORITES);
            talk.open(friend + "-0" + (ClockBridge.random().nextInt(WISHES) + 1) + ".html");
        } else {
            talk.openNothingHere();
        }
    }

    private void deliver(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        final long friendsAsked = FRIENDS_ASKED.values().stream()
                .filter(asked -> progress.get(asked) > 0)
                .count();
        final boolean liked = ClockBridge.random().nextInt(100) < (friendsAsked * CHANCE_FOR_EACH_FRIEND_ASKED);
        if (liked) {
            items.takeAll(talk.player(), EVENT_CLOTHES, NANARINS_FLUTE, SABRINS_BLACK_BEER);
            progress.set(GIFT_LIKED, 1);
        }
        progress.advanceTo(TELL_THE_RESPONSE);
        talk.open(liked ? "30959-01.html" : "30959-02.html");
    }

    private void hearTheResponse(QuestTalk talk) {
        if (talk.progress().get(GIFT_LIKED) > 0) {
            items.reward(talk.player(), THEME_OF_SOLITUDE, 1);
            talk.progress().finishRepeatable();
            talk.open("30956-09.html");
        } else {
            talk.progress().drop();
            talk.player().tell(new SoundPlayed("ItemSound.quest_giveup"));
            talk.open("30956-10.html");
        }
    }
}
