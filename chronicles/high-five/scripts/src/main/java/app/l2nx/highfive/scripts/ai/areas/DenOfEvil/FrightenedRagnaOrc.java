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
package app.l2nx.highfive.scripts.ai.areas.DenOfEvil;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * An orc that offers ten million adena for its life. Whoever lets it live gets nearly always nothing.
 *
 * @author Gladicek, malyelfik
 */
@RequiredArgsConstructor
public final class FrightenedRagnaOrc implements Script {
    private static final int FRIGHTENED_RAGNA_ORC = 18807;
    private static final SkillHolder ADENA_FIREWORK = new SkillHolder(6234, 1);
    private static final int CHANCES = 100_000;
    private static final int CHANCE_OF_WHAT_IT_PROMISED = 10;
    private static final int CHANCE_OF_A_LITTLE = 1_000;
    private static final int PILES = 10;
    private static final int PILE_OF_WHAT_IT_PROMISED = 1_000_000;
    private static final int LITTLE_PILE = 10_000;
    private static final Duration IT_WAITS = Duration.ofSeconds(10);
    private static final Duration UNTIL_IT_IS_GONE = Duration.ofSeconds(1);

    private final Speech speech;
    private final Casting casting;
    private final Drops drops;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Fear> fears = ScriptState.of(Fear.class, Fear::new);

    private static final class Fear {
        private TimerScope complaints;
        private boolean begs;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(FRIGHTENED_RAGNA_ORC)
                .attack(this::struck)
                .kill(kill -> speech.say(
                        kill.npc(),
                        oneOf(NpcStringId.UGH_A_CURSE_UPON_YOU, NpcStringId.I_REALLY_DIDN_T_WANT_TO_FIGHT)));
    }

    private void struck(Attack attack) {
        final Npc orc = attack.npc();
        if (orc.isDead()) {
            return;
        }
        final Fear fear = fears.of(orc);
        if (fear.complaints == null) {
            fear.complaints = timers.with(orc);
            fear.complaints.every(Duration.ofSeconds(ClockBridge.random().nextInt(5) + 3L), () -> complain(orc));
        } else if (!fear.begs && (orc.getCurrentHp() < (orc.getMaxHp() * 0.2))) {
            fear.begs = true;
            fear.complaints.cancelAll();
            timers.with(orc).after(IT_WAITS, () -> thank(orc, attack.player()));
            speech.say(orc, NpcStringId.WAIT_WAIT_STOP_SAVE_ME_AND_I_LL_GIVE_YOU_10_000_000_ADENA);
        }
    }

    private void complain(Npc orc) {
        if (!orc.isDead()) {
            speech.say(orc, oneOf(NpcStringId.I_DON_T_WANT_TO_FIGHT, NpcStringId.IS_THIS_REALLY_NECESSARY));
        }
    }

    private void thank(Npc orc, Player player) {
        if (orc.isDead()) {
            return;
        }
        if (ClockBridge.random().nextInt(CHANCES) < CHANCE_OF_WHAT_IT_PROMISED) {
            speech.say(
                    orc,
                    oneOf(
                            NpcStringId.TH_THANKS_I_COULD_HAVE_BECOME_GOOD_FRIENDS_WITH_YOU,
                            NpcStringId
                                    .I_LL_GIVE_YOU_10_000_000_ADENA_LIKE_I_PROMISED_I_MIGHT_BE_AN_ORC_WHO_KEEPS_MY_PROMISES));
            pay(orc, player, PILE_OF_WHAT_IT_PROMISED);
        } else if (ClockBridge.random().nextInt(CHANCES) < CHANCE_OF_A_LITTLE) {
            speech.say(
                    orc,
                    oneOf(
                            NpcStringId.TH_THANKS_I_COULD_HAVE_BECOME_GOOD_FRIENDS_WITH_YOU,
                            NpcStringId.SORRY_BUT_THIS_IS_ALL_I_HAVE_GIVE_ME_A_BREAK));
            pay(orc, player, LITTLE_PILE);
        } else {
            speech.say(
                    orc,
                    oneOf(
                            NpcStringId.THANKS_BUT_THAT_THING_ABOUT_10_000_000_ADENA_WAS_A_LIE_SEE_YA,
                            NpcStringId.YOU_RE_PRETTY_DUMB_TO_BELIEVE_ME));
        }
        timers.with(orc).after(UNTIL_IT_IS_GONE, () -> spawns.despawn(orc));
    }

    private void pay(Npc orc, Player player, int pile) {
        casting.cast(orc, ADENA_FIREWORK);
        for (int i = 0; i < PILES; i++) {
            drops.drop(orc, player, Inventory.ADENA_ID, pile);
        }
    }

    private static NpcStringId oneOf(NpcStringId one, NpcStringId other) {
        return ClockBridge.random().nextBoolean() ? one : other;
    }
}
