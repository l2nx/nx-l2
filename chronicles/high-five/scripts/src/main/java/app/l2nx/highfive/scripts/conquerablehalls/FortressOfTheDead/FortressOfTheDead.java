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
package app.l2nx.highfive.scripts.conquerablehalls.FortressOfTheDead;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSiegeKind;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

/**
 * Fortress of the Dead clan hall siege script.
 * @author BiggBoss
 */
@SingleWriter
public class FortressOfTheDead extends ClanHallSiegeEngine {
    private static final int LIDIA = 35629;
    private static final int ALFRED = 35630;
    private static final int GISELLE = 35631;

    private static Map<Integer, Integer> damageToLidia = new HashMap<>();

    public FortressOfTheDead() {
        super(ClanHallSiege.FORTRESS_OF_DEAD, HallSiegeKind.STORM);
        addKillId(LIDIA);
        addKillId(ALFRED);
        addKillId(GISELLE);

        addSpawnId(LIDIA);
        addSpawnId(ALFRED);
        addSpawnId(GISELLE);

        addAttackId(LIDIA);
    }

    @Override
    public void onSpawn(Npc npc) {
        WorldPartition.assertOwner();
        if (npc.getId() == LIDIA) {
            npc.say(
                    ChatType.NPC_SHOUT,
                    NpcStringId
                            .HMM_THOSE_WHO_ARE_NOT_OF_THE_BLOODLINE_ARE_COMING_THIS_WAY_TO_TAKE_OVER_THE_CASTLE_HUMPH_THE_BITTER_GRUDGES_OF_THE_DEAD_YOU_MUST_NOT_MAKE_LIGHT_OF_THEIR_POWER);
        } else if (npc.getId() == ALFRED) {
            npc.say(
                    ChatType.NPC_SHOUT,
                    NpcStringId
                            .HEH_HEH_I_SEE_THAT_THE_FEAST_HAS_BEGUN_BE_WARY_THE_CURSE_OF_THE_HELLMANN_FAMILY_HAS_POISONED_THIS_LAND);
        } else if (npc.getId() == GISELLE) {
            npc.say(
                    ChatType.NPC_SHOUT,
                    NpcStringId
                            .ARISE_MY_FAITHFUL_SERVANTS_YOU_MY_PEOPLE_WHO_HAVE_INHERITED_THE_BLOOD_IT_IS_THE_CALLING_OF_MY_DAUGHTER_THE_FEAST_OF_BLOOD_WILL_NOW_BEGIN);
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
            final int id = clan.getId();
            if ((id > 0) && damageToLidia.containsKey(id)) {
                int newDamage = damageToLidia.get(id);
                newDamage += damage;
                damageToLidia.put(id, newDamage);
            } else {
                damageToLidia.put(id, damage);
            }
        }
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        WorldPartition.assertOwner();
        if (!hall.isInSiege()) {
            return;
        }

        final int npcId = npc.getId();
        if ((npcId == ALFRED) || (npcId == GISELLE)) {
            npc.say(ChatType.NPC_SHOUT, NpcStringId.AARGH_IF_I_DIE_THEN_THE_MAGIC_FORCE_FIELD_OF_BLOOD_WILL);
        }

        if (npcId == LIDIA) {
            npc.say(
                    ChatType.NPC_SHOUT,
                    NpcStringId
                            .GRARR_FOR_THE_NEXT_2_MINUTES_OR_SO_THE_GAME_ARENA_ARE_WILL_BE_CLEANED_THROW_ANY_ITEMS_YOU_DON_T_NEED_TO_THE_FLOOR_NOW);
            missionAccomplished = true;
            cancelSiegeTask();
            endSiege();
        }
    }

    @Override
    public Clan getWinner() {
        WorldPartition.assertOwner();
        int counter = 0;
        int damagest = 0;
        for (Entry<Integer, Integer> e : damageToLidia.entrySet()) {
            final int damage = e.getValue();
            if (damage > counter) {
                counter = damage;
                damagest = e.getKey();
            }
        }

        return ClanTable.getInstance().getClan(damagest);
    }

    @Override
    protected void onSiegeStarts() {
        damageToLidia.clear();
    }

    @Override
    public void startSiege() {
        WorldPartition.assertOwner();
        // Siege must start at night
        final int hoursLeft = (GameTime.minutesOfDay() / 60) % 24;
        if ((hoursLeft < 0) || (hoursLeft > 6)) {
            cancelSiegeTask();
            final long scheduleTime = (24 - hoursLeft) * 10 * 60000;
            // A restart until then does not lose the siege.
            hall.setNextSiegeDate(ClockBridge.wallMillis() + scheduleTime);
            scheduleSiegeStart(scheduleTime);
        } else {
            super.startSiege();
        }
    }

    public static void main(String[] args) {
        WorldPartition.assertOwner();
        new FortressOfTheDead();
    }
}
