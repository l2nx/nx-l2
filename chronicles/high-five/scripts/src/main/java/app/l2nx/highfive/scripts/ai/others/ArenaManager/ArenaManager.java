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
package app.l2nx.highfive.scripts.ai.others.ArenaManager;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * The managers of the arenas sell recovery and buffs.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class ArenaManager implements Script {
    private static final int ARENA_DIRECTOR_OF_THE_MONSTER_DERBY_TRACK = 31226;
    private static final int ARENA_MANAGER_OF_THE_COLISEUM = 31225;
    private static final List<SkillHolder> BUFFS = List.of(
            new SkillHolder(6805, 1), // Arena Empower
            new SkillHolder(6806, 1), // Arena Acumen
            new SkillHolder(6807, 1), // Arena Concentration
            new SkillHolder(6808, 1), // Arena Might
            new SkillHolder(6804, 1), // Arena Wind Walk
            new SkillHolder(6812, 1)); // Arena Berserker Spirit
    private static final SkillHolder CP_RECOVERY = new SkillHolder(4380, 1);
    private static final SkillHolder HP_RECOVERY = new SkillHolder(6817, 1);
    private static final int CP_COST = 1000;
    private static final int HP_COST = 1000;
    private static final int BUFF_COST = 2000;
    private static final Duration UNTIL_THE_RECOVERY = Duration.ofSeconds(2);

    private final Items items;
    private final Timers timers;
    private final Casting casting;

    private final ScriptState<Awaited> awaited = ScriptState.of(Awaited.class, () -> new Awaited(new HashMap<>()));

    private record Recovery(int npcHandle, SkillHolder skill) {}

    private record Awaited(Map<Recovery, TimerScope> recoveries) {}

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ARENA_DIRECTOR_OF_THE_MONSTER_DERBY_TRACK, ARENA_MANAGER_OF_THE_COLISEUM)
                .firstTalk(talk -> talk.open(talk.npc().getId() + ".html"))
                .link("CPrecovery", click -> sellRecovery(click, CP_RECOVERY, CP_COST))
                .link("HPrecovery", click -> sellRecovery(click, HP_RECOVERY, HP_COST))
                .link("Buff", this::sellBuffs);
    }

    /** A click while the same recovery is still awaited is paid for too, and brings no second one. */
    private void sellRecovery(Click click, SkillHolder skill, int price) {
        final Player player = click.player();
        final Npc npc = click.npc();
        if (!items.take(player, Inventory.ADENA_ID, price)) {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            return;
        }
        final Map<Recovery, TimerScope> recoveries = awaited.of(player).recoveries();
        final Recovery recovery = new Recovery(npc.getObjectId(), skill);
        final TimerScope last = recoveries.get(recovery);
        if ((last != null) && last.isRunning()) {
            return;
        }
        final TimerScope scope = timers.with(npc, player);
        recoveries.put(recovery, scope);
        scope.after(UNTIL_THE_RECOVERY, () -> {
            if (!player.isInsideZone(ZoneId.PVP)) {
                casting.cast(npc, player, skill);
            }
        });
    }

    private void sellBuffs(Click click) {
        final Player player = click.player();
        if (items.take(player, Inventory.ADENA_ID, BUFF_COST)) {
            BUFFS.forEach(buff -> casting.cast(click.npc(), player, buff));
        } else {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        }
    }
}
