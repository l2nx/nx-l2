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
package app.l2nx.highfive.scripts.quests.Q00385_YokeOfThePast;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Yoke of the Past (385)
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Q00385_YokeOfThePast implements Script {
    // NPCs
    // @formatter:off
    private static final int[] ZIGGURATS = {
        31095, 31096, 31097, 31098, 31099, 31100, 31101,
        31102, 31103, 31104, 31105, 31106, 31107, 31108,
        31109, 31110, 31114, 31115, 31116, 31117, 31118,
        31119, 31120, 31121, 31122, 31123, 31124, 31125
    };
    // @formatter:on

    // Item
    private static final int SCROLL_OF_ANCIENT_MAGIC = 5902;

    // Reward
    private static final int BLANK_SCROLL = 5965;

    // Monsters
    private static final Map<Integer, Double> MONSTER_CHANCES = Map.ofEntries(
            Map.entry(21144, 0.306), // Catacomb Shadow
            Map.entry(21156, 0.994), // Purgatory Shadow
            Map.entry(21208, 0.146), // Hallowed Watchman
            Map.entry(21209, 0.166), // Hallowed Seer
            Map.entry(21210, 0.202), // Vault Guardian
            Map.entry(21211, 0.212), // Vault Seer
            Map.entry(21213, 0.274), // Hallowed Monk
            Map.entry(21214, 0.342), // Vault Sentinel
            Map.entry(21215, 0.360), // Vault Monk
            Map.entry(21217, 0.460), // Hallowed Priest
            Map.entry(21218, 0.558), // Vault Overlord
            Map.entry(21219, 0.578), // Vault Priest
            Map.entry(21221, 0.710), // Sepulcher Inquisitor
            Map.entry(21222, 0.842), // Sepulcher Archon
            Map.entry(21223, 0.862), // Sepulcher Inquisitor
            Map.entry(21224, 0.940), // Sepulcher Guardian
            Map.entry(21225, 0.970), // Sepulcher Sage
            Map.entry(21226, 0.202), // Sepulcher Guardian
            Map.entry(21227, 0.290), // Sepulcher Sage
            Map.entry(21228, 0.316), // Sepulcher Guard
            Map.entry(21229, 0.426), // Sepulcher Preacher
            Map.entry(21230, 0.646), // Sepulcher Guard
            Map.entry(21231, 0.654), // Sepulcher Preacher
            Map.entry(21236, 0.238), // Barrow Sentinel
            Map.entry(21237, 0.274), // Barrow Monk
            Map.entry(21238, 0.342), // Grave Sentinel
            Map.entry(21239, 0.360), // Grave Monk
            Map.entry(21240, 0.410), // Barrow Overlord
            Map.entry(21241, 0.460), // Barrow Priest
            Map.entry(21242, 0.558), // Grave Overlord
            Map.entry(21243, 0.578), // Grave Priest
            Map.entry(21244, 0.642), // Crypt Archon
            Map.entry(21245, 0.700), // Crypt Inquisitor
            Map.entry(21246, 0.842), // Tomb Archon
            Map.entry(21247, 0.862), // Tomb Inquisitor
            Map.entry(21248, 0.940), // Crypt Guardian
            Map.entry(21249, 0.970), // Crypt Sage
            Map.entry(21250, 0.798), // Tomb Guardian
            Map.entry(21251, 0.710), // Tomb Sage
            Map.entry(21252, 0.684), // Crypt Guard
            Map.entry(21253, 0.574), // Crypt Preacher
            Map.entry(21254, 0.354), // Tomb Guard
            Map.entry(21255, 0.250)); // Tomb Preacher

    // Misc
    private static final int MIN_LEVEL = 20;
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 385).items(SCROLL_OF_ANCIENT_MAGIC);

        for (int ziggurat : ZIGGURATS) {
            registerZiggurat(quest, ziggurat);
        }
        MONSTER_CHANCES.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void registerZiggurat(QuestRegistration quest, int ziggurat) {
        quest.start(ziggurat)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "ziggurat-02.htm")
                .offer("ziggurat-01.htm")
                .pages("ziggurat-03.htm", "ziggurat-04.htm", "ziggurat-07.htm")
                .acceptAndShowAgain("ziggurat-05.htm");
        quest.talk(ziggurat).atAnyStep().run(this::purify);
        quest.link(ziggurat, "ziggurat-06.htm").atAnyStep().open();
        quest.link(ziggurat, "ziggurat-10.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("ziggurat-10.html");
        });
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), SCROLL_OF_ANCIENT_MAGIC, 1, NO_LIMIT, chance);
    }

    private void purify(QuestTalk talk) {
        final long scrolls = items.count(talk.player(), SCROLL_OF_ANCIENT_MAGIC);
        if (scrolls == 0) {
            talk.open("ziggurat-08.html");
            return;
        }

        items.reward(talk.player(), BLANK_SCROLL, scrolls);
        items.takeAll(talk.player(), SCROLL_OF_ANCIENT_MAGIC);
        talk.open("ziggurat-09.html");
    }
}
