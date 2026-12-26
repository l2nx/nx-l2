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
package app.l2nx.highfive.scripts.ai.areas.FrozenLabyrinth.Sirra;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;

/**
 * @author St3eT
 */
public final class Sirra implements Script {
    private static final int SIRRA = 32762;
    private static final int EASY_BATTLE = 139;
    private static final int HARD_BATTLE = 144;

    private final ReflectionScope<Object> easy;
    private final ReflectionScope<Object> hard;

    Sirra(Reflections reflections) {
        easy = reflections.of(EASY_BATTLE, Object.class, Object::new);
        hard = reflections.of(HARD_BATTLE, Object.class, Object::new);
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SIRRA).firstTalk(talk -> talk.open(pageOf(talk.npc())));
    }

    private String pageOf(Npc sirra) {
        if (easy.isInside(sirra)) {
            return easy.status(sirra) == 0 ? "32762-easy.html" : "32762-easyfight.html";
        }
        if (hard.isInside(sirra)) {
            return hard.status(sirra) == 0 ? "32762-hard.html" : "32762-hardfight.html";
        }
        return "32762.html";
    }
}
