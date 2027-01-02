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
package app.l2nx.highfive.scripts.custom.events.TeamVsTeam;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.custom.events.ArenaEvents;
import app.l2nx.highfive.scripts.custom.events.ArenaGame;
import app.l2nx.highfive.scripts.custom.events.ArenaMatch;
import app.l2nx.highfive.scripts.custom.events.ArenaRules;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Two teams in the Coliseum for 20 minutes. The team with more kills wins.
 * @author Mobius
 */
@RequiredArgsConstructor
public final class TvT implements Script, ArenaGame {
    private static final Location BLUE = new Location(147447, 46722, -3416);
    private static final Location RED = new Location(151536, 46722, -3416);

    private final ArenaEvents arena;

    @Override
    public void register(ScriptRegistration on) {
        arena.define(
                on,
                ArenaRules.builder()
                        .manager(70010)
                        .reflection(3049)
                        .name(ScriptText.NAME_OF_TVT)
                        .beginning(ScriptText.EVENT_FIGHT_BEGINS)
                        .signUp(Duration.ofMinutes(10))
                        .gathering(Duration.ofMinutes(1))
                        .fight(Duration.ofMinutes(20))
                        .lowestLevel(76)
                        .prize(100_000)
                        .places(Map.of(Team.BLUE, () -> BLUE, Team.RED, () -> RED))
                        .lineInTheBaseOfTheEnemy(Duration.ofSeconds(10))
                        .build(),
                this);
    }

    @Override
    public void died(ArenaMatch match, Player dead, Player killer) {
        if ((killer != null) && (match.sideOf(killer) != match.sideOf(dead))) {
            match.addPoint(match.sideOf(killer));
        }
    }
}
