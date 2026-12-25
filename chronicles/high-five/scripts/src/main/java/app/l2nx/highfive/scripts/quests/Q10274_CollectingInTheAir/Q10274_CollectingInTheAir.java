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
package app.l2nx.highfive.scripts.quests.Q10274_CollectingInTheAir;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly.Q10273_GoodDayToFly;
import app.l2nx.highfive.world.combat.Death;
import lombok.RequiredArgsConstructor;

/**
 * Collecting in the Air (10274)<br>
 * Original Jython script by Kerberos v1.0 on 2009/04/26.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q10274_CollectingInTheAir implements Script {
    // NPC
    private static final int LEKON = 32557;

    // Items
    private static final int SCROLL = 13844;
    private static final int RED = 13858;
    private static final int BLUE = 13859;
    private static final int GREEN = 13860;

    // Reward
    private static final int EXPERT_TEXT = 13728;

    // Skill
    private static final int COLLECT = 2630;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int STONES = 8;
    private static final int NO_LIMIT = 0;

    private static final int EXTRACT_STAR_STONES = 1;

    private final Quests quests;
    private final Items items;
    private final Death death;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10274).items(SCROLL, RED, BLUE, GREEN);

        quest.start(LEKON)
                .requires(this::isQualified, "32557-00.html")
                .offer("32557-01.htm")
                .pages("32557-02.htm")
                .accept("32557-03.html", this::begin);
        quest.talk(LEKON).atStep(EXTRACT_STAR_STONES).run(this::report);
        quest.talkAfterwards(LEKON).open("32557-0a.html");

        on.npc(18684, 18685, 18686).skillSeen(seen -> extract(seen, RED));
        on.npc(18687, 18688, 18689).skillSeen(seen -> extract(seen, BLUE));
        on.npc(18690, 18691, 18692).skillSeen(seen -> extract(seen, GREEN));
    }

    private boolean isQualified(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q10273_GoodDayToFly.class).isCompleted();
    }

    private void begin(QuestClick click) {
        items.give(click.player(), SCROLL, STONES);
        click.open("32557-03.html");
    }

    /** Every star stone around sees the scroll, only the one it is meant for gives something. */
    private void extract(SkillSeen seen, int stone) {
        if ((seen.skill().getId() == COLLECT)
                && seen.targets().contains(seen.npc())
                && quests.of(seen.caster(), getClass()).isAtStep(EXTRACT_STAR_STONES)) {
            items.collect(seen.caster(), seen.npc(), stone, 1, NO_LIMIT);
            death.kill(seen.npc(), seen.caster());
        }
    }

    private void report(QuestTalk talk) {
        final Player player = talk.player();
        final long missing = STONES - extracted(player);
        if (missing > 0) {
            replaceScrolls(player, missing);
            talk.open("32557-04.html");
            return;
        }

        items.give(player, EXPERT_TEXT, 1);
        quests.rewardExperience(player, 25_160, 2_525);
        talk.progress().finish();
        talk.open("32557-05.html");
    }

    /** No quest item in the data, so {@code giveAgain} refuses it; it can be neither sold nor traded all the same. */
    private void replaceScrolls(Player player, long needed) {
        final long lost = needed - items.count(player, SCROLL);
        if (lost > 0) {
            items.give(player, SCROLL, lost);
        }
    }

    private long extracted(Player player) {
        return items.count(player, RED) + items.count(player, BLUE) + items.count(player, GREEN);
    }
}
