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
package app.l2nx.highfive.entity.actor;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.instance.UCTower;

/** The side of a duel, an event or a match, shown as a ring of its colour. */
public final class Teams {
    private static final ComponentKey<Member> MEMBER = ComponentKey.of(Member.class);

    private Teams() {}

    private record Member(Team team) {}

    /** A summon is on the side of its owner. */
    public static Team of(Creature creature) {
        return switch (creature) {
            case Summon summon -> summon.getOwner() == null ? Team.NONE : of(summon.getOwner());
            case UCTower tower -> tower.team();
            default -> {
                final Member member = MEMBER.get(creature);
                yield member == null ? Team.NONE : member.team();
            }
        };
    }

    /** Whoever sees the creature is told. */
    public static void set(Creature creature, Team team) {
        if (team == Team.NONE) {
            MEMBER.detach(creature);
        } else {
            MEMBER.attach(creature, new Member(team));
        }
        if (creature instanceof Player player) {
            player.broadcastUserInfo();
            if (player.hasSummon()) {
                player.getSummon().broadcastStatusUpdate();
            }
        } else if (creature instanceof Npc npc) {
            npc.broadcastInfo();
        }
    }
}
