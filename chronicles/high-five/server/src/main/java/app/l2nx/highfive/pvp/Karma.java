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
package app.l2nx.highfive.pvp;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.xml.KarmaLossData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.replication.RelationUpdates;

/** What a murder brings, and how a murderer gets rid of it. */
public final class Karma {
    /** Less than this goes with one death. */
    private static final int LITTLE = 200;

    private static final ComponentKey<Burden> BURDEN = ComponentKey.of(Burden.class);

    private Karma() {}

    private record Burden(int karma) {}

    /** Of a summon and of a trap it is that of the owner. */
    public static int of(Creature creature) {
        return switch (creature) {
            case Summon summon -> summon.getOwner() == null ? 0 : of(summon.getOwner());
            case Trap trap -> trap.getOwner() == null ? 0 : of(trap.getOwner());
            default -> {
                final Burden burden = BURDEN.get(creature);
                yield burden == null ? 0 : burden.karma();
            }
        };
    }

    /** Whoever sees a player is told, and the guards around wake up for a new murderer. */
    public static void set(Creature creature, int value) {
        final int before = of(creature);
        final int karma = Math.max(value, 0);
        if (karma == 0) {
            BURDEN.detach(creature);
        } else {
            BURDEN.attach(creature, new Burden(karma));
        }
        if (!(creature instanceof Player player)) {
            return;
        }
        if ((before == 0) && (karma > 0)) {
            World.forEachVisibleObject(player, Guard.class, guard -> {
                if (guard.getAI().getIntention() == Intention.IDLE) {
                    guard.getAI().setIntentionActive();
                }
            });
        }
        player.updateUserInfo();
        RelationUpdates.tellViewers(player);
    }

    public static void addForAMurder(Player murderer, boolean ofASummon) {
        set(murderer, of(murderer) + ofAMurder(Kills.murders(murderer), ofASummon));
    }

    /** @param before the murders before this one */
    static int ofAMurder(int before, boolean ofASummon) {
        if (ofASummon) {
            return Math.min(10_800, (int) ((((before * 0.375) + 1) * 60) * 4) - 150);
        }
        if (before < 99) {
            return (int) ((((before * 0.5) + 1) * 60) * 12);
        }
        return before < 180 ? (int) ((((before * 0.125) + 37.75) * 60) * 12) : 43_200;
    }

    public static void workOff(Player player, long exp) {
        if (CursedHolders.isHolder(player) || (of(player) <= 0) || player.isInsideZone(ZoneId.PVP)) {
            return;
        }
        final double worth = exp > 0 ? exp / GameSettings.RATES.get().karmaLost() : -exp;
        final int lost = (int) (worth / KarmaLossData.getInstance().getModifier(player.getLevel()) / 30);
        if (lost > 0) {
            set(player, of(player) - lost);
            player.tell(MessageShown.builder(MessageKey.YOUR_KARMA_HAS_BEEN_CHANGED_TO_S1)
                    .number(of(player))
                    .build());
        }
    }

    // TODO: replace this temporary karma reduction when the retail formula is implemented
    public static void takeForADeath(Player dead) {
        final int karma = of(dead);
        if (karma > 0) {
            set(dead, karma < LITTLE ? 0 : karma - (karma / 4));
        }
    }
}
