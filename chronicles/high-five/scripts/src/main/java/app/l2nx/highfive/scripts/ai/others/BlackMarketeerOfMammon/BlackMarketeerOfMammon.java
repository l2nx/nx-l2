/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.others.BlackMarketeerOfMammon;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import java.time.Instant;
import java.time.ZonedDateTime;
import lombok.RequiredArgsConstructor;

/**
 * The Black Marketeer of Mammon exchanges adena for ancient adena in the evening, once a day.
 *
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class BlackMarketeerOfMammon implements Script {
    private static final int BLACK_MARKETEER = 31092;
    private static final int MIN_LEVEL = 60;
    private static final int PRICE = 2_000_000;
    private static final int ANCIENT_ADENA = 500_000;
    private static final int OPENS_AT_HOUR = 20;
    private static final int RESET_HOUR = 6;
    private static final int RESET_MINUTE = 30;
    private static final CharacterValue EXCHANGE_AGAIN_AT =
            CharacterValue.named("BlackMarketeerOfMammon", "exchangeAgainAt");

    private final Items items;
    private final GameClock clock;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(BLACK_MARKETEER).talk(this::welcome).link("exchange", this::exchange);
    }

    private void welcome(Talk talk) {
        talk.open(isOpen(now()) ? "31092-01.html" : "31092-02.html");
    }

    private void exchange(Click click) {
        final Player player = click.player();
        final ZonedDateTime now = now();
        if (!isOpen(now)) {
            click.open("31092-02.html");
        } else if (player.getLevel() < MIN_LEVEL) {
            click.open("31092-06.html");
        } else if (EXCHANGE_AGAIN_AT.of(player) > ClockBridge.wallMillis()) {
            click.open("31092-03.html");
        } else {
            sell(click, now);
        }
    }

    private void sell(Click click, ZonedDateTime now) {
        final Player player = click.player();
        switch (items.exchange(player, Items.adena(PRICE), Items.item(Inventory.ANCIENT_ADENA_ID, ANCIENT_ADENA))) {
            case DONE -> {
                // The shop is open after the reset hour only, so the next reset is tomorrow's.
                final ZonedDateTime reset = now.plusDays(1).withHour(RESET_HOUR).withMinute(RESET_MINUTE);
                EXCHANGE_AGAIN_AT.set(player, reset.toInstant().toEpochMilli());
                click.open("31092-04.html");
            }
            case NOT_ENOUGH -> click.open("31092-05.html");
            case REFUSED -> {}
        }
    }

    private ZonedDateTime now() {
        return Instant.ofEpochMilli(ClockBridge.wallMillis())
                .atZone(clock.wallClock().getZone());
    }

    private static boolean isOpen(ZonedDateTime time) {
        return time.getHour() >= OPENS_AT_HOUR;
    }
}
