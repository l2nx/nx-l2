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
package app.l2nx.highfive.scripts.conquerablehalls.FortressOfResistance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.network.protocol.p267.serverpackets.NpcHtmlMessage;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.time.DateFormatUtils;

/**
 * Fortress of Resistance clan hall siege Script.
 * @author BiggBoss
 */
@Slf4j
@SingleWriter
public class FortressOfResistance extends ClanHallSiegeEngine {
    private static final int MESSENGER = 35382;
    private static final int BLOODY_LORD_NURKA = 35375;

    private final Location[] NURKA_COORDS = {
        new Location(45109, 112124, -1900), // 30%
        new Location(47653, 110816, -2110), // 40%
        new Location(47247, 109396, -2000), // 30%
    };

    private Spawn nurka;
    private final Map<Integer, Long> damageToNurka = new HashMap<>();
    private NpcHtmlMessage messengerMsg;

    private FortressOfResistance() {
        super(FORTRESS_RESSISTANCE);
        addFirstTalkId(MESSENGER);
        addKillId(BLOODY_LORD_NURKA);
        addAttackId(BLOODY_LORD_NURKA);
        buildMessengerMessage();

        try {
            nurka = new Spawn(BLOODY_LORD_NURKA);
            nurka.setAmount(1);
            nurka.setRespawnDelay(10800);
            // 			@formatter:off
            // 			int chance = getRandom(100) + 1;
            // 			if (chance <= 30)
            // 			{
            // 				coords = NURKA_COORDS[0];
            // 			}
            // 			else if ((chance > 30) && (chance <= 70))
            // 			{
            // 				coords = NURKA_COORDS[1];
            // 			}
            // 			else
            // 			{
            // 				coords = NURKA_COORDS[2];
            // 			}
            // 			@formatter:on
            nurka.setLocation(NURKA_COORDS[0]);
        } catch (Exception e) {
            log.warn("{}: Could not set the Bloody Lord Nurka spawn", getName(), e);
        }
    }

    private void buildMessengerMessage() {
        final String html = HtmCache.getInstance()
                .getHtm(null, "data/scripts/conquerablehalls/FortressOfResistance/partisan_ordery_brakel001.htm");
        if (html != null) {
            // FIXME: We don't have an object id to put in here :(
            messengerMsg = new NpcHtmlMessage();
            messengerMsg.setHtml(html);
            messengerMsg.replace(
                    "%nextSiege%", DateFormatUtils.format(hall.getSiegeDate().getTime(), "yyyy-MM-dd HH:mm:ss"));
        }
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        WorldPartition.assertOwner();
        player.sendPacket(messengerMsg);
        return null;
    }

    @Override
    public void onAttack(Npc npc, Player player, int damage, boolean isSummon) {
        WorldPartition.assertOwner();
        if (!hall.isInSiege()) {
            return;
        }

        final int clanId = player.getClanId();
        if (clanId > 0) {
            final long clanDmg = (damageToNurka.containsKey(clanId)) ? damageToNurka.get(clanId) + damage : damage;
            damageToNurka.put(clanId, clanDmg);
        }
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        WorldPartition.assertOwner();
        if (!hall.isInSiege()) {
            return;
        }

        missionAccomplished = true;

        npc.getSpawn().stopRespawn();
        npc.deleteMe();
        cancelSiegeTask();
        endSiege();
    }

    @Override
    public Clan getWinner() {
        WorldPartition.assertOwner();
        int winnerId = 0;
        long counter = 0;
        for (Entry<Integer, Long> e : damageToNurka.entrySet()) {
            final long dam = e.getValue();
            if (dam > counter) {
                winnerId = e.getKey();
                counter = dam;
            }
        }

        return ClanTable.getInstance().getClan(winnerId);
    }

    @Override
    protected void onSiegeStarts() {
        nurka.init();
    }

    @Override
    protected void onSiegeEnds() {
        buildMessengerMessage();
    }

    public static void main(String[] args) {
        WorldPartition.assertOwner();
        new FortressOfResistance();
    }
}
