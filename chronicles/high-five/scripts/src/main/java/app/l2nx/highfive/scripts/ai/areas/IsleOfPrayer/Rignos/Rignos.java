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
package app.l2nx.highfive.scripts.ai.areas.IsleOfPrayer.Rignos;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Rignos lets one player at a time run through the isle of prayer for the stamps, and trades them for keys.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class Rignos implements Script {
    private static final int RIGNOS = 32349;
    private static final int RACE_STAMP = 10013;
    private static final int STAMPS_OF_A_RACE = 4;
    private static final int SECRET_KEY = 9694;
    private static final int KEYS_FOR_A_RACE = 4;
    private static final SkillHolder EVENT_TIMER = new SkillHolder(5239, 5);
    private static final Duration LENGTH_OF_A_RACE = Duration.ofMinutes(30);
    private static final int MIN_LEVEL = 78;

    private final Items items;
    private final Casting casting;
    private final Timers timers;

    private final ScriptState<Race> races = ScriptState.of(Race.class, Race::new);

    private static final class Race {
        private boolean isOn;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(RIGNOS)
                .firstTalk(this::welcome)
                .pages("32349-03.html")
                .link("startRace", this::startARace)
                .link("exchange", this::tradeTheStamps);
    }

    private void welcome(Talk talk) {
        final Player player = talk.player();
        if (items.count(player, RACE_STAMP) >= STAMPS_OF_A_RACE) {
            talk.open("32349-01.html");
        } else {
            final boolean mayRun = !races.of(talk.npc()).isOn && (player.getLevel() >= MIN_LEVEL);
            talk.open(mayRun ? "32349.html" : "32349-02.html");
        }
    }

    private void startARace(Click click) {
        final Race race = races.of(click.npc());
        if (race.isOn) {
            return;
        }
        race.isOn = true;
        timers.with(click.npc()).after(LENGTH_OF_A_RACE, () -> race.isOn = false);
        final Player player = click.player();
        casting.strikeEach(player.hasSummon() ? List.of(player, player.getSummon()) : List.of(player), EVENT_TIMER);
        items.takeAll(player, RACE_STAMP);
    }

    private void tradeTheStamps(Click click) {
        final long stamps = items.count(click.player(), RACE_STAMP);
        if (stamps >= STAMPS_OF_A_RACE) {
            items.exchange(click.player(), Items.item(RACE_STAMP, stamps), Items.item(SECRET_KEY, KEYS_FOR_A_RACE));
        }
    }
}
