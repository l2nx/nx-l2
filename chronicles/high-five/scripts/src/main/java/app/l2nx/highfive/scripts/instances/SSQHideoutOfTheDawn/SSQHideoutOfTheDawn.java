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
package app.l2nx.highfive.scripts.instances.SSQHideoutOfTheDawn;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;

/**
 * @author Adry_85
 */
public final class SSQHideoutOfTheDawn implements Script {
    private static final int WOOD = 32593;
    private static final int JAINA = 32617;

    private static final int TEMPLATE_ID = 113;
    private static final Location START = new Location(-23758, -8959, -5384);
    private static final Location EXIT = new Location(147072, 23743, -1984);

    private final Movements movements;
    private final ReflectionScope<Object> hideout;

    SSQHideoutOfTheDawn(Reflections reflections, Movements movements) {
        hideout = reflections.of(TEMPLATE_ID, Object.class, Object::new);
        this.movements = movements;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(WOOD).link("32593-01.html", this::letIn);
        hideout.npc(on, JAINA)
                .firstTalk("32617.html")
                .pages("32617-01.html", "32617-02a.html")
                .link("32617-02.html", this::letOut);
    }

    private void letIn(Click click) {
        hideout.enter(click.player(), START);
        click.open("32593-01.html");
    }

    /** The player still belongs to the hideout, and Wood lets them back into the same one. */
    private void letOut(Click click) {
        movements.teleportNear(click.player(), EXIT);
        click.open("32617-02.html");
    }
}
