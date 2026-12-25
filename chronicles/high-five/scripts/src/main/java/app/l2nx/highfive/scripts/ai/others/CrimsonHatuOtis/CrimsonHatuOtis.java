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
package app.l2nx.highfive.scripts.ai.others.CrimsonHatuOtis;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Crimson Hatu Otis of the Kamaloka for level 33.
 *
 * @author Gladicek
 */
@RequiredArgsConstructor
public final class CrimsonHatuOtis implements Script {
    private static final int CRIMSON_HATU_OTIS = 18558;
    private static final SkillHolder SPINNING_SLASH = new SkillHolder(4737, 1);
    private static final SkillHolder HASTE = new SkillHolder(4175, 1);
    private static final Duration UNTIL_THE_FIRST_SLASH = Duration.ofSeconds(5);
    private static final Duration BETWEEN_SLASHES = Duration.ofSeconds(60);
    private static final Duration UNTIL_THE_HASTE = Duration.ofSeconds(1);

    private final Casting casting;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Fight {
        private boolean begun;
        private boolean angry;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(CRIMSON_HATU_OTIS).attack(this::struck);
    }

    private void struck(Attack attack) {
        final Npc otis = attack.npc();
        final Fight fight = fights.of(otis);
        if (!fight.begun) {
            fight.begun = true;
            timers.with(otis).every(UNTIL_THE_FIRST_SLASH, BETWEEN_SLASHES, () -> {
                if (!otis.isDead()) {
                    // All around: it aims at nobody.
                    casting.cast(otis, null, SPINNING_SLASH);
                }
            });
        } else if (!fight.angry && !otis.isDead() && (otis.getCurrentHp() < (otis.getMaxHp() * 0.3))) {
            fight.angry = true;
            speech.say(otis, NpcStringId.I_VE_HAD_IT_UP_TO_HERE_WITH_YOU_I_LL_TAKE_CARE_OF_YOU);
            timers.with(otis).after(UNTIL_THE_HASTE, () -> {
                if (!otis.isDead()) {
                    casting.cast(otis, otis, HASTE);
                }
            });
        }
    }
}
