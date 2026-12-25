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
package app.l2nx.highfive.scripts.events.HeavyMedal;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.event.EventRegistration;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * @author Gnacik
 */
@RequiredArgsConstructor
public final class HeavyMedal implements Script {
    private static final int ROY = 31228;
    private static final int WINNIE = 31229;

    private static final int GLITTERING_MEDAL = 6393;
    private static final int LOSS_PERCENT = 49;

    /** Each one is won with the one before it, the first with none. */
    private static final List<Token> TOKENS =
            List.of(new Token(6399, 5), new Token(6400, 10), new Token(6401, 20), new Token(6402, 40));

    private static final String HIGHEST_LEVEL = "31229-lvl-4.htm";

    private final Events events;
    private final Items items;

    /** @param medals the stake of the game it is won in */
    private record Token(int itemId, int medals) {}

    @Override
    public void register(ScriptRegistration on) {
        final EventRegistration event = events.define(on);
        for (int cat : new int[] {ROY, WINNIE}) {
            event.npc(cat)
                    .firstTalk(cat + ".htm")
                    .pages(cat + ".htm", cat + "-1.htm", cat + "-2.htm")
                    .link("talk", click -> click.open(cat + "-lvl-" + levelOf(click.player()) + ".htm"));
        }
        event.npc(WINNIE)
                .link("game", this::offerTheGame)
                .link("heads", click -> toss(click, "heads"))
                .link("tails", click -> toss(click, "tails"));
    }

    private void offerTheGame(Click click) {
        final int level = levelOf(click.player());
        if (level == TOKENS.size()) {
            click.open(HIGHEST_LEVEL);
            return;
        }

        final Token next = TOKENS.get(level);
        click.open(items.count(click.player(), GLITTERING_MEDAL) < next.medals() ? "31229-no.htm" : "31229-game.htm");
    }

    private void toss(Click click, String side) {
        final Player player = click.player();
        final int level = levelOf(player);
        if (level == TOKENS.size()) {
            // From a page that was open before the last token was won.
            click.open(HIGHEST_LEVEL);
            return;
        }

        final Token next = TOKENS.get(level);
        if (!items.take(player, GLITTERING_MEDAL, next.medals())) {
            click.open("31229-" + side + "-10.htm");
            return;
        }

        if (ClockBridge.random().nextInt(100) >= 100 - LOSS_PERCENT) {
            click.open("31229-" + side + "-0.htm");
            return;
        }

        if (level > 0) {
            items.takeAll(player, TOKENS.get(level - 1).itemId());
        }
        items.give(player, next.itemId(), 1);
        player.tell(QuestSound.ITEMSOUND_QUEST_ITEMGET.getEvent());
        click.open("31229-" + side + "-" + (level + 1) + ".htm");
    }

    /** By the highest token the player has, 0 without one. */
    private int levelOf(Player player) {
        int level = TOKENS.size();
        while ((level > 0) && !items.has(player, TOKENS.get(level - 1).itemId())) {
            level--;
        }
        return level;
    }
}
