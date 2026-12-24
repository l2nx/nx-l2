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
package app.l2nx.highfive.scripts.quests.Q00623_TheFinestFood;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * The Finest Food (623)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00623_TheFinestFood implements Script {
    // NPCs
    private static final int JEREMY = 31521;

    // Monsters
    private static final int THERMAL_BUFFALO = 21315;
    private static final int THERMAL_FLAVA = 21316;
    private static final int THERMAL_ANTELOPE = 21318;

    // Items
    private static final int LEAF_OF_FLAVA = 7199;
    private static final int BUFFALO_MEAT = 7200;
    private static final int HORN_OF_ANTELOPE = 7201;

    // Rewards
    private static final int RING_OF_AURAKYRA = 6849;
    private static final int SEALED_SANDDRAGONS_EARING = 6847;
    private static final int DRAGON_NECKLACE = 6851;

    // Misc
    private static final int MIN_LEVEL = 71;
    private static final int TROPHIES_OF_A_KIND = 100;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 623).items(LEAF_OF_FLAVA, BUFFALO_MEAT, HORN_OF_ANTELOPE);

        quest.start(JEREMY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31521-02.htm")
                .offer("31521-01.htm")
                .accept("31521-03.htm");
        quest.talk(JEREMY).atStep(COLLECT).open("31521-04.html");
        quest.talk(JEREMY).atStep(RETURN).open("31521-05.html");
        quest.link(JEREMY, "31521-06.html").atStep(RETURN).run(this::reward);

        quest.kill(THERMAL_BUFFALO).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, BUFFALO_MEAT));
        quest.kill(THERMAL_FLAVA).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, LEAF_OF_FLAVA));
        quest.kill(THERMAL_ANTELOPE).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, HORN_OF_ANTELOPE));
    }

    private void collect(QuestKill kill, int item) {
        if (items.collect(kill.player(), kill.npc(), item, 1, TROPHIES_OF_A_KIND) && hasAll(kill.player())) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestClick click) {
        if (!hasAll(click.player())) {
            click.open("31521-07.html");
            return;
        }

        final int roll = ClockBridge.random().nextInt(1000);
        if (roll < 120) {
            items.rewardAdena(click.player(), 25000);
            items.reward(click.player(), RING_OF_AURAKYRA, 1);
        } else if (roll < 240) {
            items.rewardAdena(click.player(), 65000);
            items.reward(click.player(), SEALED_SANDDRAGONS_EARING, 1);
        } else if (roll < 340) {
            items.rewardAdena(click.player(), 25000);
            items.reward(click.player(), DRAGON_NECKLACE, 1);
        } else if (roll < 940) {
            items.rewardAdena(click.player(), 73000);
            quests.rewardExperience(click.player(), 230000, 18200);
        }
        click.progress().finishRepeatable();
        click.open("31521-06.html");
    }

    private boolean hasAll(Player player) {
        return (items.count(player, LEAF_OF_FLAVA) >= TROPHIES_OF_A_KIND)
                && (items.count(player, BUFFALO_MEAT) >= TROPHIES_OF_A_KIND)
                && (items.count(player, HORN_OF_ANTELOPE) >= TROPHIES_OF_A_KIND);
    }
}
