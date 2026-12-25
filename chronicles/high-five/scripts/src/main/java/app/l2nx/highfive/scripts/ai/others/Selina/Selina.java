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
package app.l2nx.highfive.scripts.ai.others.Selina;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.casting.Casting;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Selina, the medic of the mercenaries, sells buffs to the soldiers of the Golden Ram for its coins.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Selina implements Script {
    private static final int SELINA = 31556;
    private static final int GOLDEN_RAM_BADGE_RECRUIT = 7246;
    private static final int GOLDEN_RAM_BADGE_SOLDIER = 7247;
    private static final int GOLDEN_RAM_COIN = 7251;
    private static final List<Buff> BUFFS = List.of(
            new Buff(new SkillHolder(4359, 2), 2), // Focus
            new Buff(new SkillHolder(4360, 2), 2), // Death Whisper
            new Buff(new SkillHolder(4345, 3), 3), // Might
            new Buff(new SkillHolder(4355, 2), 3), // Acumen
            new Buff(new SkillHolder(4352, 1), 3), // Berserker Spirit
            new Buff(new SkillHolder(4354, 2), 3), // Vampiric Rage
            new Buff(new SkillHolder(4356, 1), 6), // Empower
            new Buff(new SkillHolder(4357, 2), 6)); // Haste

    private final Items items;
    private final Casting casting;

    private record Buff(SkillHolder skill, int price) {}

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks selina = on.npc(SELINA).firstTalk(talk -> talk.open(pageFor(talk.player())));
        BUFFS.forEach(buff -> selina.link(Integer.toString(buff.skill().getSkillId()), click -> sell(click, buff)));
    }

    private String pageFor(Player player) {
        if (items.has(player, GOLDEN_RAM_BADGE_SOLDIER)) {
            return "31556-08.html";
        }
        return items.has(player, GOLDEN_RAM_BADGE_RECRUIT) ? "31556-01.html" : "31556-09.html";
    }

    private void sell(Click click, Buff buff) {
        if (items.count(click.player(), GOLDEN_RAM_COIN) < buff.price()) {
            click.open("31556-02.html");
        } else if (casting.canCast(click.npc(), buff.skill())
                && items.take(click.player(), GOLDEN_RAM_COIN, buff.price())) {
            casting.cast(click.npc(), click.player(), buff.skill());
        }
    }
}
