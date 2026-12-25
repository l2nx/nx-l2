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
package app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.casting.Casting;
import lombok.RequiredArgsConstructor;

/**
 * Good Day to Fly (10273)<br>
 * Original Jython script by Kerberos v1.0 on 2009/04/25
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q10273_GoodDayToFly implements Script {
    // NPC
    private static final int LEKON = 32557;

    // Monsters
    private static final int VULTURE_RIDER = 22614;
    private static final int ELITE_RIDER = 22615;

    // Item
    private static final int MARK = 13856;

    // Rewards
    private static final int SPELLBOOK_FALCON = 13553;
    private static final int SPELLBOOK_OWL = 13554;
    private static final int CERTIFICATE = 13857;

    // Skills
    private static final SkillHolder AURA_BIRD_FALCON = new SkillHolder(5982, 1);
    private static final SkillHolder AURA_BIRD_OWL = new SkillHolder(5983, 1);

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int MARKS = 5;

    private static final int HUNT_THE_RIDERS = 1;
    private static final int RETURN_TO_LEKON = 2;

    /** One of the two values below, 0 while the player has not chosen. */
    private static final QuestCounter AURABIRD = QuestCounter.named("aurabird");

    private static final int FALCON = 1;
    private static final int OWL = 2;

    private final Quests quests;
    private final Items items;
    private final Casting casting;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10273).items(MARK);

        quest.start(LEKON)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32557-00.html")
                .offer("32557-01.htm")
                .pages("32557-02.htm", "32557-03.htm", "32557-04.htm", "32557-05.htm")
                .accept("32557-06.htm");
        quest.talk(LEKON).atStep(HUNT_THE_RIDERS, RETURN_TO_LEKON).run(this::report);
        quest.talkAfterwards(LEKON).open("32557-0a.html");

        quest.link(LEKON, "32557-08.html", "32557-12.html")
                .atStep(HUNT_THE_RIDERS, RETURN_TO_LEKON)
                .open();
        quest.link(LEKON, "32557-09.html")
                .atStep(HUNT_THE_RIDERS, RETURN_TO_LEKON)
                .run(click -> choose(click, FALCON, "32557-09.html"));
        quest.link(LEKON, "32557-10.html")
                .atStep(HUNT_THE_RIDERS, RETURN_TO_LEKON)
                .run(click -> choose(click, OWL, "32557-10.html"));
        quest.link(LEKON, "32557-13.html")
                .atStep(HUNT_THE_RIDERS, RETURN_TO_LEKON)
                .run(this::transformAgain);

        quest.kill(VULTURE_RIDER, ELITE_RIDER)
                .atStep(HUNT_THE_RIDERS, RETURN_TO_LEKON)
                .byKiller()
                .run(this::takeAMark);
    }

    private void choose(QuestClick click, int aurabird, String page) {
        click.progress().set(AURABIRD, aurabird);
        transform(click.player(), aurabird);
        click.open(page);
    }

    private void transformAgain(QuestClick click) {
        final int aurabird = click.progress().get(AURABIRD);
        if (aurabird == 0) {
            click.openNothingHere();
            return;
        }

        transform(click.player(), aurabird);
        click.open("32557-13.html");
    }

    private void transform(Player player, int aurabird) {
        casting.strike(player, player, aurabird == FALCON ? AURA_BIRD_FALCON : AURA_BIRD_OWL);
    }

    private void takeAMark(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), MARK, 1, MARKS)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_LEKON);
        }
    }

    private void report(QuestTalk talk) {
        final Player player = talk.player();
        final int aurabird = talk.progress().get(AURABIRD);
        if (aurabird == 0) {
            // Lekon could not tell which spellbook the player is to get.
            talk.open("32557-07.html");
            return;
        }
        if (items.count(player, MARK) < MARKS) {
            talk.open("32557-11.html");
            return;
        }

        items.give(player, aurabird == FALCON ? SPELLBOOK_FALCON : SPELLBOOK_OWL, 1);
        items.give(player, CERTIFICATE, 1);
        quests.rewardExperience(player, 25_160, 2_525);
        talk.progress().finish();
        talk.open("32557-14.html");
    }
}
