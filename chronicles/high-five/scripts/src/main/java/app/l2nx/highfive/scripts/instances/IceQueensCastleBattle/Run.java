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
package app.l2nx.highfive.scripts.instances.IceQueensCastleBattle;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.TimerScope;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/** What is remembered of one battle. */
@RequiredArgsConstructor
final class Run {
    /** Whole seconds, both ends included. */
    record Seconds(int least, int most) {
        Duration draw() {
            return Duration.ofSeconds(ClockBridge.random().nextInt(least, most + 1));
        }
    }

    enum Mode {
        EASY(
                29179,
                18855,
                25699,
                new SkillHolder(6274, 1),
                new Seconds(55, 60),
                0,
                new Seconds(15, 20),
                new Seconds(50, 60)),
        HARD(
                29180,
                18856,
                25700,
                new SkillHolder(6275, 1),
                new Seconds(35, 40),
                4,
                new Seconds(5, 10),
                new Seconds(30, 60));

        /** She herself, in the third act. */
        final int freya;

        final int knight;
        final int glakias;
        final SkillHolder blizzard;
        final Seconds untilTheNextBlizzard;
        /** So many in a run. */
        final int strongBlizzards;

        /** A knight out of a statue. */
        final Seconds sleepOfAKnight;

        final Seconds untilAKnightReturns;

        Mode(
                int freya,
                int knight,
                int glakias,
                SkillHolder blizzard,
                Seconds untilTheNextBlizzard,
                int strongBlizzards,
                Seconds sleepOfAKnight,
                Seconds untilAKnightReturns) {
            this.freya = freya;
            this.knight = knight;
            this.glakias = glakias;
            this.blizzard = blizzard;
            this.untilTheNextBlizzard = untilTheNextBlizzard;
            this.strongBlizzards = strongBlizzards;
            this.sleepOfAKnight = sleepOfAKnight;
            this.untilAKnightReturns = untilAKnightReturns;
        }
    }

    enum Stage {
        ENTRANCE,
        /** The first act. */
        THRONE,
        /** The second act, until the tenth knight has fallen. */
        KNIGHTS,
        /** The rest of the second act. */
        GLAKIAS,
        /** The third act. */
        HERSELF
    }

    final Mode mode;
    Stage stage = Stage.ENTRANCE;
    boolean hasOpenedTheDoor;

    /** The handle of Freya in the shape she has now, 0 for none; after her death that of her body. */
    int freya;
    /** The handles of who helps against her, 0 until they come. */
    int jinia;

    int kegor;

    /** Whether she has left her throne in this act. */
    boolean hasMoved;

    boolean hasCalledForHelp;
    /** In the second act, until Glakias comes. */
    int slainKnights;

    int strongBlizzards;
    /** When the time for the knights and Glakias is over, in the time of the game. */
    long timeIsUpAt;

    /** In the hard mode, in the time of the game. */
    long nextBlessingAt;

    /** Another glacier is on its way already. */
    boolean awaitsAGlacier;

    /** What ends with the act; {@code null} without one: no monster comes then and nothing counts. */
    private TimerScope act;
    /** After her death, until the run closes; {@code null} before. */
    private TimerScope farewell;

    void beginAct(TimerScope timers) {
        act = timers;
        hasMoved = false;
        awaitsAGlacier = false;
    }

    boolean isInAnAct() {
        return act != null;
    }

    TimerScope act() {
        return act;
    }

    /** @return {@code false} when it was over already */
    boolean endAct() {
        if (act == null) {
            return false;
        }
        act.cancelAll();
        act = null;
        return true;
    }

    /** In place of an earlier one. */
    void closeAfter(Duration rest, TimerScope timers, Runnable close) {
        if (farewell != null) {
            farewell.cancelAll();
        }
        farewell = timers;
        farewell.after(rest, close);
    }
}
