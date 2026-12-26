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
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SecretArea;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;

/**
 * Quest pages link here: Birth of the Seed to "enter", Light Fragment to "enter" and "exit".
 *
 * @author Gladicek
 */
public final class SecretArea implements Script {
    private static final int GINBY = 32566;
    private static final int LELRIKIA = 32567;

    private static final Location INSIDE = new Location(-23758, -8959, -5384);
    private static final Location FORTRESS = new Location(-185057, 242821, 1576);

    private static final int TEMPLATE_ID = 117;

    private final Movements movements;
    private final ReflectionScope<Object> area;

    SecretArea(Reflections reflections, Movements movements) {
        this.movements = movements;
        area = reflections.of(TEMPLATE_ID, Object.class, Object::new);
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GINBY).link("enter", this::enter);
        on.npc(LELRIKIA).link("exit", this::exit);
    }

    private void enter(Click click) {
        area.enter(click.player(), INSIDE);
        if (area.isInside(click.player())) {
            click.open("32566-01.html");
        }
    }

    private void exit(Click click) {
        movements.teleportNear(click.player(), FORTRESS);
        click.open("32567-01.html");
    }
}
