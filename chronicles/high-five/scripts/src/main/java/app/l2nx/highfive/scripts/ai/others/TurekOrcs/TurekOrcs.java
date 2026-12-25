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
package app.l2nx.highfive.scripts.ai.others.TurekOrcs;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Heard;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptEvent;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * A wounded Turek Orc runs for help, and those it meets there go for whoever has struck it.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class TurekOrcs implements Script {
    private static final int[] ORCS = {20494, 20495, 20497, 20498, 20499, 20500};
    private static final int FIRST_LINE = 1000007;
    private static final int LAST_LINE = 1000027;
    private static final int CHANCE_TO_FLEE = 10;
    private static final double FLEES_BELOW = 0.5;
    private static final double TOO_WEAK_TO_FLEE = 0.3;
    private static final double RECOVERED = 0.7;
    /** Of a player who is about to fall it is not afraid. */
    private static final double WEAK_ENEMY = 0.25;

    private static final Duration REST = Duration.ofSeconds(15);
    private static final int EARSHOT = 400;
    private static final int FURIOUS = 99_999;

    private final Movements movements;
    private final NpcAi ai;
    private final ScriptEvents events;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Courage> courages = ScriptState.of(Courage.class, Courage::new);

    /** @param enemyHandle of the player it has run from */
    private record Warning(int enemyHandle) implements ScriptEvent {}

    private enum Mood {
        CALM,
        FLEEING,
        SAFE,
        /** On its way to somebody or back home. */
        LEAVING
    }

    private static final class Courage {
        private boolean wasStruck;
        private Mood mood = Mood.CALM;
        private int enemyHandle;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ORCS).attack(this::mayFlee).moveFinished(this::arrive).hears(Warning.class, this::help);
    }

    private void mayFlee(Attack attack) {
        final Npc orc = attack.npc();
        final Courage courage = courages.of(orc);
        if (!courage.wasStruck) {
            courage.wasStruck = true;
            return;
        }
        final RandomGenerator random = ClockBridge.random();
        final Player enemy = attack.player();
        if ((orc.getCurrentHp() >= (orc.getMaxHp() * FLEES_BELOW))
                || (orc.getCurrentHp() <= (orc.getMaxHp() * TOO_WEAK_TO_FLEE))
                || (enemy.getCurrentHp() <= (enemy.getMaxHp() * WEAK_ENEMY))
                || !hasAPlaceToFleeTo(orc)
                || (courage.mood != Mood.CALM)
                || (random.nextInt(100) >= CHANCE_TO_FLEE)) {
            return;
        }
        courage.mood = Mood.FLEEING;
        courage.enemyHandle = enemy.getObjectId();
        speech.sayInGeneralChat(orc, NpcStringId.of(random.nextInt(FIRST_LINE, LAST_LINE + 1)));
        ai.pause(orc);
        movements.runTo(orc, placeToFleeTo(orc));
    }

    private static boolean hasAPlaceToFleeTo(Npc orc) {
        return orc.hasAIValue("fleeX") && orc.hasAIValue("fleeY") && orc.hasAIValue("fleeZ");
    }

    private static Location placeToFleeTo(Npc orc) {
        return new Location(orc.getAIValue("fleeX"), orc.getAIValue("fleeY"), orc.getAIValue("fleeZ"));
    }

    private void arrive(Npc orc) {
        final Courage courage = courages.of(orc);
        if (courage.mood == Mood.FLEEING) {
            final Location refuge = placeToFleeTo(orc);
            if ((orc.getX() != refuge.getX()) || (orc.getY() != refuge.getY())) {
                movements.runTo(orc, refuge);
                return;
            }
            courage.mood = Mood.SAFE;
            ai.resume(orc);
            timers.with(orc).after(REST, () -> lookAround(orc));
            events.send(orc, EARSHOT, new Warning(courage.enemyHandle));
        } else if ((courage.mood == Mood.LEAVING) && movements.isAtHome(orc)) {
            courage.mood = Mood.CALM;
            ai.resume(orc);
        }
    }

    private void lookAround(Npc orc) {
        if (orc.isDead() || (ai.intentionOf(orc) == Intention.ATTACK)) {
            return;
        }
        final Courage courage = courages.of(orc);
        if ((courage.mood == Mood.SAFE) && (orc.getCurrentHp() > (orc.getMaxHp() * RECOVERED))) {
            courage.mood = Mood.LEAVING;
            movements.goHome(orc);
        } else {
            courage.mood = Mood.CALM;
        }
    }

    private void help(Heard<Warning> heard) {
        // Its mind rests while it runs: turned back halfway, it would stand there and let itself be struck.
        if (courages.of(heard.npc()).mood == Mood.FLEEING) {
            return;
        }
        final Player enemy = World.getPlayer(heard.event().enemyHandle);
        if ((enemy != null) && !enemy.isDead() && (ai.intentionOf(heard.npc()) != Intention.ATTACK)) {
            courages.of(heard.npc()).mood = Mood.LEAVING;
            ai.attack(heard.npc(), enemy, FURIOUS);
        }
    }
}
