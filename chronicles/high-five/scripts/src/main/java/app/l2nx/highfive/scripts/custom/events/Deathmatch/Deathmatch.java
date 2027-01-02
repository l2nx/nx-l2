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
package app.l2nx.highfive.scripts.custom.events.Deathmatch;

import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.custom.events.ArenaEvents;
import app.l2nx.highfive.scripts.custom.events.ArenaGame;
import app.l2nx.highfive.scripts.custom.events.ArenaRules;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Everybody against everybody in the Coliseum for three minutes. The one with the most kills wins.
 * @author NasSeKa
 */
@RequiredArgsConstructor
public final class Deathmatch implements Script, ArenaGame {
    private final ArenaEvents arena;

    @Override
    public void register(ScriptRegistration on) {
        arena.define(
                on,
                ArenaRules.builder()
                        .manager(70011)
                        .reflection(3049)
                        .name(ScriptText.NAME_OF_DEATHMATCH)
                        .beginning(ScriptText.EVENT_FIGHT_BEGINS)
                        .signUp(Duration.ofMinutes(1))
                        .gathering(Duration.ofSeconds(20))
                        .fight(Duration.ofMinutes(3))
                        .lowestLevel(85)
                        .prize(1_000_000)
                        .places(Map.of(Team.NONE, ArenaRules.somewhereIn(on, 200138, 200139, 200140)))
                        .build(),
                this);
    }
}
