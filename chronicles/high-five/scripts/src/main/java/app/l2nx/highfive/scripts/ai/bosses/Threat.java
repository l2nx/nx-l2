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
package app.l2nx.highfive.scripts.ai.bosses;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Attack;
import java.util.Arrays;
import java.util.Comparator;

/** The three an epic boss is angriest at, apart from the hate every monster keeps. */
public final class Threat {
    private static final int MAX_DISTANCE = 9_000;
    private static final int AFTER_A_SKILL = 500;

    private final Rival[] rivals = {new Rival(), new Rival(), new Rival()};

    private static final class Rival {
        /** 0 for nobody. */
        private int handle;

        private int hate;
    }

    /** Whoever strikes with a weapon stands close and draws far more than a caster. */
    public void struck(Attack hit) {
        final int threat = threatOf(hit);
        add(hit.player(), threat, threat);
    }

    private static int threatOf(Attack hit) {
        final int damage = hit.damage();
        if (hit.skill() == null) {
            return damage * 1_000;
        }

        final Npc boss = hit.npc();
        final double health = boss.getCurrentHp() / boss.getMaxHp();
        if (health < 0.25) {
            return (damage / 3) * 100;
        } else if (health < 0.5) {
            return damage * 20;
        } else if (health < 0.75) {
            return damage * 10;
        }
        return (damage / 3) * 20;
    }

    /**
     * Somebody new takes the place of the weakest.
     *
     * @param kept one of the three keeps a threat that is higher than this by a thousand
     */
    public void add(Creature enemy, int threat, int kept) {
        final Rival known = Arrays.stream(rivals)
                .filter(rival -> rival.handle == enemy.getObjectId())
                .findFirst()
                .orElse(null);
        if ((known != null) && (known.hate >= (kept + 1_000))) {
            return;
        }

        final Rival rival =
                known != null ? known : Arrays.stream(rivals).min(byHate()).orElseThrow();
        rival.handle = enemy.getObjectId();
        rival.hate = threat + ClockBridge.random().nextInt(3_000);
    }

    public void fade() {
        for (Rival rival : rivals) {
            if (rival.hate > 10) {
                rival.hate -= ClockBridge.random().nextInt(10);
            }
        }
    }

    /**
     * Mostly calms the boss towards the one it returns, so that the next skill meets somebody else.
     *
     * @return {@code null} when nobody of them is near and alive
     */
    public Creature strongest(Npc boss) {
        for (Rival rival : rivals) {
            final Creature enemy = enemyOf(rival);
            if ((enemy == null) || enemy.isDead() || (boss.calculateDistance3D(enemy) > MAX_DISTANCE)) {
                rival.hate = 0;
            }
        }

        final Rival strongest = Arrays.stream(rivals).max(byHate()).orElseThrow();
        if (strongest.hate <= 0) {
            return null;
        }
        if (ClockBridge.random().nextInt(100) < 70) {
            strongest.hate = AFTER_A_SKILL;
        }
        return enemyOf(strongest);
    }

    private static Creature enemyOf(Rival rival) {
        return World.findObject(rival.handle) instanceof Creature enemy ? enemy : null;
    }

    private static Comparator<Rival> byHate() {
        return Comparator.comparingInt(rival -> rival.hate);
    }
}
