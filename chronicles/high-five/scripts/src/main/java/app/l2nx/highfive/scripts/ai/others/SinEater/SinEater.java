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
package app.l2nx.highfive.scripts.ai.others.SinEater;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import java.time.Duration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * @author St3eT
 */
@RequiredArgsConstructor
public final class SinEater implements Script {
    private static final int SIN_EATER = 12564;
    private static final Duration BETWEEN_COMPLAINTS = Duration.ofMinutes(1);

    private static final Occasion APPEARANCE = new Occasion(
            100,
            List.of(
                    new Line(50, NpcStringId.HEY_IT_SEEMS_LIKE_YOU_NEED_MY_HELP_DOESN_T_IT),
                    new Line(50, NpcStringId.ALMOST_GOT_IT_OUCH_STOP_DAMN_THESE_BLOODY_MANACLES)));
    private static final Occasion MINUTE = new Occasion(
            30,
            List.of(
                    new Line(20, NpcStringId.YAWWWWN_IT_S_SO_BORING_HERE_WE_SHOULD_GO_AND_FIND_SOME_ACTION),
                    new Line(20, NpcStringId.HEY_IF_YOU_CONTINUE_TO_WASTE_TIME_YOU_WILL_NEVER_FINISH_YOUR_PENANCE),
                    new Line(20, NpcStringId.I_KNOW_YOU_DON_T_LIKE_ME_THE_FEELING_IS_MUTUAL),
                    new Line(20, NpcStringId.I_NEED_A_DRINK),
                    new Line(
                            20,
                            NpcStringId
                                    .OH_THIS_IS_DRAGGING_ON_TOO_LONG_AT_THIS_RATE_I_WON_T_MAKE_IT_HOME_BEFORE_THE_SEVEN_SEALS_ARE_BROKEN)));
    private static final Occasion CLICK = new Occasion(
            10,
            List.of(
                    new Line(25, NpcStringId.USING_A_SPECIAL_SKILL_HERE_COULD_TRIGGER_A_BLOODBATH),
                    new Line(25, NpcStringId.HEY_WHAT_DO_YOU_EXPECT_OF_ME),
                    new Line(25, NpcStringId.UGGGGGH_PUSH_IT_S_NOT_COMING_OUT),
                    new Line(25, NpcStringId.AH_I_MISSED_THE_MARK)));
    private static final Occasion SWING = new Occasion(
            30,
            List.of(
                    new Line(35, NpcStringId.OH_THAT_SMARTS),
                    new Line(35, NpcStringId.HEY_MASTER_PAY_ATTENTION_I_M_DYING_OVER_HERE),
                    new Line(30, NpcStringId.WHAT_HAVE_I_DONE_TO_DESERVE_THIS)));
    private static final Occasion DEATH = new Occasion(
            100,
            List.of(
                    new Line(30, NpcStringId.OH_THIS_IS_JUST_GREAT_WHAT_ARE_YOU_GOING_TO_DO_NOW),
                    new Line(40, NpcStringId.YOU_INCONSIDERATE_MORON_CAN_T_YOU_EVEN_TAKE_CARE_OF_LITTLE_OLD_ME),
                    new Line(30, NpcStringId.OH_NO_THE_MAN_WHO_EATS_ONE_S_SINS_HAS_DIED_PENITENCE_IS_FURTHER_AWAY)));

    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Grumbling> grumblings = ScriptState.of(Grumbling.class, Grumbling::new);

    private static final class Grumbling {
        private TimerScope minutes;
    }

    /** The parts of its lines are 100 together. */
    @Builder(toBuilder = true)
    private record Occasion(int chance, List<Line> lines) {
        NpcStringId draw() {
            int left = ClockBridge.random().nextInt(100);
            int number = 0;
            while (left >= lines.get(number).part()) {
                left -= lines.get(number++).part();
            }
            return lines.get(number).text();
        }
    }

    @Builder(toBuilder = true)
    private record Line(int part, NpcStringId text) {}

    @Override
    public void register(ScriptRegistration on) {
        on.summon(SIN_EATER)
                .appears(this::begin)
                .clicked(sinEater -> speak(sinEater, CLICK))
                .struckAt(sinEater -> speak(sinEater, SWING))
                .died(death -> speak(death.summon(), DEATH));
    }

    private void begin(Summon sinEater) {
        speak(sinEater, APPEARANCE);
        final Player owner = sinEater.getOwner();
        final Grumbling grumbling = grumblings.of(owner);
        if ((grumbling.minutes == null) || !grumbling.minutes.isRunning()) {
            grumbling.minutes = timers.with(owner);
            grumbling.minutes.every(BETWEEN_COMPLAINTS, () -> grumble(owner, grumbling));
        }
    }

    /** The minutes belong to the owner: any other summon they have by now speaks for the Sin Eater. */
    private void grumble(Player owner, Grumbling grumbling) {
        final Summon summon = owner.getSummon();
        if (summon == null) {
            grumbling.minutes.cancelAll();
        } else {
            speak(summon, MINUTE);
        }
    }

    private void speak(Summon summon, Occasion occasion) {
        if (ClockBridge.random().nextInt(100) < occasion.chance()) {
            speech.sayBySummon(summon, occasion.draw());
        }
    }
}
