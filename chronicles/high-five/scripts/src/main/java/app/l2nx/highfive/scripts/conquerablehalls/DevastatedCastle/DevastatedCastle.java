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
package app.l2nx.highfive.scripts.conquerablehalls.DevastatedCastle;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.network.NpcStringId;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Devastated Castle clan hall siege script.
 * @author BiggBoss
 */
@SingleWriter
public class DevastatedCastle extends ClanHallSiegeEngine {
    private static final int GUSTAV = 35410;
    private static final int MIKHAIL = 35409;
    private static final int DIETRICH = 35408;

    private final Map<Integer, Integer> damageToGustav = new HashMap<>();

    private DevastatedCastle() {
        super(DEVASTATED_CASTLE);
        addKillId(GUSTAV);
        addSpawnId(MIKHAIL, DIETRICH);
        addAttackId(GUSTAV);
    }

    @Override
    protected void onSiegeStarts() {
        damageToGustav.clear();
        super.onSiegeStarts();
    }

    @Override
    public void onSpawn(Npc npc) {
        WorldPartition.assertOwner();
        if (npc.getId() == MIKHAIL) {
            npc.broadcastSay(
                    ChatType.NPC_SHOUT,
                    NpcStringId.GLORY_TO_ADEN_THE_KINGDOM_OF_THE_LION_GLORY_TO_SIR_GUSTAV_OUR_IMMORTAL_LORD);
        } else if (npc.getId() == DIETRICH) {
            npc.broadcastSay(ChatType.NPC_SHOUT, NpcStringId.SOLDIERS_OF_GUSTAV_GO_FORTH_AND_DESTROY_THE_INVADERS);
        }
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon) {
        WorldPartition.assertOwner();
        if (!hall.isInSiege()) {
            return;
        }

        final Clan clan = attacker.getClan();
        if ((clan != null) && checkIsAttacker(clan)) {
            damageToGustav.merge(clan.getId(), damage, Integer::sum);
        }

        if (!npc.isCastingNow() && (npc.getCurrentHp() < (npc.getMaxHp() / 12))) {
            npc.broadcastSay(
                    ChatType.NPC_GENERAL,
                    NpcStringId.THIS_IS_UNBELIEVABLE_HAVE_I_REALLY_BEEN_DEFEATED_I_SHALL_RETURN_AND_TAKE_YOUR_HEAD);
            npc.getAI().setIntentionCast(SkillData.getInstance().getSkill(4235, 1), npc);
        }
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        WorldPartition.assertOwner();
        if (!hall.isInSiege()) {
            return;
        }

        missionAccomplished = true;
        cancelSiegeTask();
        endSiege();
    }

    @Override
    public Clan getWinner() {
        WorldPartition.assertOwner();
        if (damageToGustav.isEmpty()) {
            return null;
        }

        final int clanId = Collections.max(damageToGustav.entrySet(), Map.Entry.comparingByValue())
                .getKey();
        return ClanTable.getInstance().getClan(clanId);
    }

    public static void main(String[] args) {
        WorldPartition.assertOwner();
        new DevastatedCastle();
    }
}
