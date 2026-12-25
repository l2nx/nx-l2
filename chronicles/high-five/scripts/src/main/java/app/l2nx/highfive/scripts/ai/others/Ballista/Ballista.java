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
package app.l2nx.highfive.scripts.ai.others.Ballista;

import app.l2nx.highfive.clan.ClanReputation;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import lombok.RequiredArgsConstructor;

/**
 * The ballista of a fortress falls only to the bombs made for it, and the clan that throws them in a siege wins reputation.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class Ballista implements Script {
    private static final int[] BALLISTAS = {
        35685, // Shanty Fortress
        35723, // Southern Fortress
        35754, // Hive Fortress
        35792, // Valley Fortress
        35823, // Ivory Fortress
        35854, // Narsell Fortress
        35892, // Bayou Fortress
        35923, // White Sands Fortress
        35961, // Borderland Fortress
        35999, // Swamp Fortress
        36030, // Archaic Fortress
        36068, // Floran Fortress
        36106, // Cloud Mountain Fortress
        36137, // Tanor Fortress
        36168, // Dragonspine Fortress
        36206, // Antharas's Fortress
        36244, // Western Fortress
        36282, // Hunter's Fortress
        36313, // Aaru Fortress
        36351, // Demon Fortress
        36389, // Monastic Fortress
    };
    private static final int BALLISTA_BOMB = 2342;
    private static final int CHANCE_OF_A_HIT = 40;
    private static final int MIN_CLAN_LEVEL = 5;

    private final NpcAi ai;
    private final Death death;
    private final ClanReputation reputation;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(BALLISTAS)
                .spawn(ballista -> {
                    ai.pause(ballista);
                    death.survive(ballista);
                })
                .skillSeen(this::hit);
    }

    private void hit(SkillSeen seen) {
        final Npc ballista = seen.npc();
        final Player thrower = seen.caster();
        if ((seen.skill().getId() != BALLISTA_BOMB)
                || (thrower.getTarget() != ballista)
                || (ClockBridge.random().nextInt(100) >= CHANCE_OF_A_HIT)) {
            return;
        }
        final Clan clan = thrower.getClan();
        if (ballista.getFort().getSiege().isInProgress() && (clan != null) && (clan.getLevel() >= MIN_CLAN_LEVEL)) {
            reputation.award(clan, GameSettings.CLAN.get().reputation().ballista());
            thrower.tell(
                    MessageKey.THE_BALLISTA_HAS_BEEN_SUCCESSFULLY_DESTROYED_THE_CLAN_S_REPUTATION_WILL_BE_INCREASED);
        }
        death.kill(ballista, thrower);
    }
}
