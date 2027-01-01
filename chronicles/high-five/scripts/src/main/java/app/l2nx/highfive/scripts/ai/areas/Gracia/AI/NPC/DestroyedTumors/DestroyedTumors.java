/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.DestroyedTumors;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The destroyed tumors of the Halls of Erosion and of the Hearts of Infinity: the leader of a party reads where the ways between them lead
 * and what they cost. The script of the hall does the rest.
 *
 * @author LordWinter, Mobius
 */
@RequiredArgsConstructor
public final class DestroyedTumors implements Script {
    private static final int DESTROYED_TUMOR = 32535;
    private static final int TUMOR_BEFORE_THE_HEART = 32536;
    private static final int TEAR_OF_A_FREED_SOUL = 13797;
    private static final int TEARS_TO_THE_HEART = 3;

    private static final int EROSION_ATTACK = 119;
    private static final int EROSION_DEFENCE = 120;
    private static final int HEART_ATTACK = 121;
    private static final int HEART_DEFENCE = 122;

    private static final String EXAMINE = "examine_tumor";
    private static final String NOT_ALONE = "32535-2.htm";
    private static final String NOWHERE_TO_GO = "32535-3.htm";
    private static final String NOT_READY = "32535-4.htm";
    private static final String NO_TEAR = "32535-6.htm";
    private static final String WAY_TO_THE_HEART = "32535-8.htm";
    private static final String HEART_LOOK = "32536-1.htm";
    private static final String HEART_NOT_ALONE = "32536-2.htm";

    private final Reflections reflections;
    private final Parties parties;
    private final Items items;

    /**
     * @param look what the leader of a party sees in a tumor
     * @param way how to go through it
     * @param fewest so many have to be destroyed, or there is nowhere to go
     */
    @Builder(toBuilder = true)
    private record Hall(ReflectionScope<Object> runs, String look, String way, int fewest) {}

    @Override
    public void register(ScriptRegistration on) {
        final List<Hall> halls = List.of(
                Hall.builder()
                        .runs(runsOf(EROSION_ATTACK))
                        .look("32535-1.htm")
                        .way("32535-5a.htm")
                        .fewest(2)
                        .build(),
                Hall.builder()
                        .runs(runsOf(EROSION_DEFENCE))
                        .look("32535-1.htm")
                        .way("32535-5b.htm")
                        .fewest(1)
                        .build(),
                Hall.builder()
                        .runs(runsOf(HEART_ATTACK))
                        .look("32535-7.htm")
                        .way("32535-5.htm")
                        .fewest(2)
                        .build());
        halls.forEach(hall -> List.of(hall.look(), hall.way()).forEach(on::requirePage));
        List.of(NOT_ALONE, NOWHERE_TO_GO, NOT_READY, NO_TEAR, WAY_TO_THE_HEART, HEART_LOOK, HEART_NOT_ALONE)
                .forEach(on::requirePage);

        final ReflectionScope<Object> heartAttack = runsOf(HEART_ATTACK);
        final ReflectionScope<Object> heartDefence = runsOf(HEART_DEFENCE);
        on.npc(DESTROYED_TUMOR)
                .firstTalk("32535.htm")
                .link(EXAMINE, click -> examine(click, halls, heartDefence))
                .link("showcheckpage", click -> showTheWay(click, halls));
        heartAttack.npc(on, DESTROYED_TUMOR).link("reenter", this::showTheWayToTheHeart);
        on.npc(TUMOR_BEFORE_THE_HEART).firstTalk("32536.htm");
        heartAttack
                .npc(on, TUMOR_BEFORE_THE_HEART)
                .link(EXAMINE, click -> click.open(leadsAParty(click.player()) ? HEART_LOOK : HEART_NOT_ALONE));
    }

    private ReflectionScope<Object> runsOf(int template) {
        return reflections.of(template, Object.class, Object::new);
    }

    private boolean leadsAParty(Player player) {
        return (player.getParty() != null) && parties.leadsParty(player);
    }

    private void examine(Click click, List<Hall> halls, ReflectionScope<Object> heartDefence) {
        if (heartDefence.isInside(click.npc())) {
            click.open(NOT_READY);
            return;
        }
        halls.stream()
                .filter(hall -> hall.runs().isInside(click.npc()))
                .forEach(hall -> click.open(leadsAParty(click.player()) ? hall.look() : NOT_ALONE));
    }

    private void showTheWay(Click click, List<Hall> halls) {
        halls.stream()
                .filter(hall -> hall.runs().isInside(click.npc()))
                .forEach(hall -> click.open(wayFrom(click, hall)));
    }

    private String wayFrom(Click click, Hall hall) {
        if (!items.has(click.player(), TEAR_OF_A_FREED_SOUL)) {
            return NO_TEAR;
        }
        final int destroyed = hall.runs().findAll(click.npc(), DESTROYED_TUMOR).size();
        return destroyed < hall.fewest() ? NOWHERE_TO_GO : hall.way();
    }

    private void showTheWayToTheHeart(Click click) {
        final long tears = items.count(click.player(), TEAR_OF_A_FREED_SOUL);
        click.open(tears < TEARS_TO_THE_HEART ? NO_TEAR : WAY_TO_THE_HEART);
    }
}
