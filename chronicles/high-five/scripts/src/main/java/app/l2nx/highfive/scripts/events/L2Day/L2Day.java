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
package app.l2nx.highfive.scripts.events.L2Day;

import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.event.EventRegistration;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * @author Mobius
 */
@RequiredArgsConstructor
public final class L2Day implements Script {
    /** The scroll of its village, by the manager who gives it. */
    private static final Map<Integer, Integer> SCROLLS = Map.of(
            31854, 7117, // Talking Island Village
            31855, 7118, // Elven Village
            31856, 7119, // Dark Elven Village
            31857, 7121, // Dwarven Village
            31858, 7120); // Orc Village

    private static final int SCROLL_FROM = 95;

    private static final int A = 3875;
    private static final int C = 3876;
    private static final int E = 3877;
    private static final int F = 3878;
    private static final int G = 3879;
    private static final int H = 3880;
    private static final int I = 3881;
    private static final int L = 3882;
    private static final int N = 3883;
    private static final int O = 3884;
    private static final int R = 3885;
    private static final int S = 3886;
    private static final int T = 3887;
    private static final int II = 3888;

    private static final Word LINEAGE_II = new Word(
            letters(L, I, N, E, A, G, E, II),
            2,
            List.of(
                    new Prize(90, item(10260, 3)), // Alacrity Juice
                    new Prize(85, item(10261, 3)), // Accuracy Juice
                    new Prize(80, item(10262, 3)), // Critical Hit Juice
                    new Prize(75, item(10263, 3)), // Critical Rate Juice
                    new Prize(70, item(10264, 3)), // Casting Spd. Juice
                    new Prize(65, item(10265, 3)), // Evasion Juice
                    new Prize(60, item(10266, 3)), // M. Atk. Juice
                    new Prize(55, item(10267, 3)), // Power Juice
                    new Prize(50, item(10268, 3)), // Speed Juice
                    new Prize(45, item(10269, 3)), // Defense Juice
                    new Prize(40, item(10270, 3)), // MP Consumption Juice
                    new Prize(37, item(9546, 2)), // Fire Stone
                    new Prize(34, item(9547, 2)), // Water Stone
                    new Prize(31, item(9548, 2)), // Earth Stone
                    new Prize(28, item(9549, 2)), // Wind Stone
                    new Prize(25, item(9550, 2)), // Dark Stone
                    new Prize(22, item(9551, 2)), // Holy Stone
                    new Prize(19, item(8947, 1)), // L2day - Rabbit Ears
                    new Prize(16, item(8948, 1)), // L2day - Little Angel Wings
                    new Prize(13, item(8949, 1)), // L2day - Fairy Antennae
                    new Prize(10, item(3959, 2)), // Blessed Scroll of Resurrection (Event)
                    new Prize(7, item(3958, 2)), // Blessed Scroll of Escape (Event)
                    new Prize(4, item(8752, 2)), // High-Grade Life Stone - Level 76
                    new Prize(1, item(8762, 1)), // Top-Grade Life Stone - Level 76
                    new Prize(0, item(6660, 1)))); // Ring of Queen Ant
    private static final Word NCSOFT = new Word(
            letters(N, C, S, O, F, T),
            1,
            List.of(
                    new Prize(90, item(10260, 2)), // Alacrity Juice
                    new Prize(85, item(10261, 2)), // Accuracy Juice
                    new Prize(80, item(10262, 2)), // Critical Hit Juice
                    new Prize(75, item(10263, 2)), // Critical Rate Juice
                    new Prize(70, item(10264, 2)), // Casting Spd. Juice
                    new Prize(65, item(10265, 2)), // Evasion Juice
                    new Prize(60, item(10266, 2)), // M. Atk. Juice
                    new Prize(55, item(10267, 2)), // Power Juice
                    new Prize(50, item(10268, 2)), // Speed Juice
                    new Prize(45, item(10269, 2)), // Defense Juice
                    new Prize(40, item(10270, 2)), // MP Consumption Juice
                    new Prize(37, item(9546, 1)), // Fire Stone
                    new Prize(34, item(9547, 1)), // Water Stone
                    new Prize(31, item(9548, 1)), // Earth Stone
                    new Prize(28, item(9549, 1)), // Wind Stone
                    new Prize(25, item(9550, 1)), // Dark Stone
                    new Prize(22, item(9551, 1)), // Holy Stone
                    new Prize(19, item(8948, 1)), // L2day - Little Angel Wings
                    new Prize(16, item(8949, 1)), // L2day - Fairy Antennae
                    new Prize(13, item(8950, 1)), // L2day - Feathered Hat
                    new Prize(10, item(3959, 1)), // Blessed Scroll of Resurrection (Event)
                    new Prize(7, item(3958, 1)), // Blessed Scroll of Escape (Event)
                    new Prize(4, item(8742, 2)), // Mid-Grade Life Stone - Level 76
                    new Prize(1, item(8752, 1)), // High-Grade Life Stone - Level 76
                    new Prize(0, item(6661, 1)))); // Earring of Orfen
    private static final Word CHRONICLE = new Word(
            letters(C, H, R, O, N, I, C, L, E),
            1,
            List.of(
                    new Prize(90, item(10260, 1)), // Alacrity Juice
                    new Prize(85, item(10261, 1)), // Accuracy Juice
                    new Prize(80, item(10262, 1)), // Critical Hit Juice
                    new Prize(75, item(10263, 1)), // Critical Rate Juice
                    new Prize(70, item(10264, 1)), // Casting Spd. Juice
                    new Prize(65, item(10265, 1)), // Evasion Juice
                    new Prize(60, item(10266, 1)), // M. Atk. Juice
                    new Prize(55, item(10267, 1)), // Power Juice
                    new Prize(50, item(10268, 1)), // Speed Juice
                    new Prize(45, item(10269, 1)), // Defense Juice
                    new Prize(40, item(10270, 1)), // MP Consumption Juice
                    new Prize(37, item(9546, 1)), // Fire Stone
                    new Prize(34, item(9547, 1)), // Water Stone
                    new Prize(31, item(9548, 1)), // Earth Stone
                    new Prize(28, item(9549, 1)), // Wind Stone
                    new Prize(25, item(9550, 1)), // Dark Stone
                    new Prize(22, item(9551, 1)), // Holy Stone
                    new Prize(19, item(8949, 1)), // L2day - Fairy Antennae
                    new Prize(16, item(8950, 1)), // L2day - Feathered Hat
                    new Prize(13, item(8951, 1)), // L2day - Artisan's Goggles
                    new Prize(10, item(3959, 1)), // Blessed Scroll of Resurrection (Event)
                    new Prize(7, item(3958, 1)), // Blessed Scroll of Escape (Event)
                    new Prize(4, item(8742, 1)), // Mid-Grade Life Stone - Level 76
                    new Prize(1, item(8752, 1)), // High-Grade Life Stone - Level 76
                    new Prize(0, item(6662, 1)))); // Ring of Core

    private final Events events;
    private final Items items;

    /**
     * @param scrolls how many of them come when it is a scroll
     * @param prizes the best chance first; the last one is for whatever is left
     */
    private record Word(List<ItemHolder> letters, int scrolls, List<Prize> prizes) {}

    /** @param from the lowest roll of 100 it comes for */
    private record Prize(int from, ItemHolder items) {}

    private static List<ItemHolder> letters(int... letters) {
        return Arrays.stream(letters).mapToObj(letter -> item(letter, 1)).toList();
    }

    @Override
    public void register(ScriptRegistration on) {
        final EventRegistration event = events.define(on);
        SCROLLS.forEach((manager, scroll) -> event.npc(manager)
                .firstTalk("manager-1.htm")
                .pages("manager-1.htm", "manager-2.htm")
                .link("collect_l2", click -> exchange(click, LINEAGE_II, scroll))
                .link("collect_nc", click -> exchange(click, NCSOFT, scroll))
                .link("collect_ch", click -> exchange(click, CHRONICLE, scroll)));
    }

    private void exchange(Click click, Word word, int scroll) {
        final Player player = click.player();
        final ItemHolder scrolls = item(scroll, word.scrolls());
        final List<ItemHolder> possible = Stream.concat(
                        Stream.of(scrolls), word.prizes().stream().map(Prize::items))
                .toList();
        final Exchanged outcome =
                items.exchangeForOneLotOf(player, word.letters(), possible, () -> draw(word, scrolls));
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "manager-1.htm" : "manager-no.htm");
        }
    }

    private static ItemHolder draw(Word word, ItemHolder scrolls) {
        final int roll = ClockBridge.random().nextInt(100);
        if (roll >= SCROLL_FROM) {
            return scrolls;
        }
        return word.prizes().stream()
                .filter(prize -> roll >= prize.from())
                .findFirst()
                .orElseThrow()
                .items();
    }
}
