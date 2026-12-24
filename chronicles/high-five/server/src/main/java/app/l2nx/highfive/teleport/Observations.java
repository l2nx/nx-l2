/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.teleport;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.movement.Falls;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.teleport.view.ObservationEnded;
import app.l2nx.highfive.teleport.view.ObservationStarted;

/** Takes a player from a broadcasting tower to the place it shows, and back. */
public final class Observations {
    private Observations() {}

    public static void begin(Player player, Location loc) {
        player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, AbnormalType.HIDE);
        Observers.begin(player);
        player.setTarget(null);
        player.setParalyzed(true);
        player.startParalyze();
        player.setInvul(true);
        player.setInvisible(true);
        player.tell(new ObservationStarted(loc.getX(), loc.getY(), loc.getZ()));
        player.teleToLocation(loc, false);
        player.broadcastUserInfo();
    }

    public static void end(Player player) {
        player.setTarget(null);

        player.teleToLocation(Observers.placeOf(player), false);
        player.tell(new ObservationEnded(player.getX(), player.getY(), player.getZ()));
        player.setParalyzed(false);
        if (!player.isGM()) {
            player.setInvisible(false);
            player.setInvul(false);
        }

        if (player.hasAI()) {
            player.getAI().setIntentionIdle();
        }

        Falls.ignore(player);
        Observers.end(player);
        player.broadcastUserInfo();
    }
}
