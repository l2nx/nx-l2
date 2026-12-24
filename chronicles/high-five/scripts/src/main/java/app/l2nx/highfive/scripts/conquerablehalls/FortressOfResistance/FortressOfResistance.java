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
package app.l2nx.highfive.scripts.conquerablehalls.FortressOfResistance;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallBattle;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSiegeKind;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.mechanics.siege.clanhalls.PlainRegistrations;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.conquerablehalls.ClanDamage;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.time.DateFormatUtils;

/**
 * The siege of the Fortress of Resistance: Bloody Lord Nurka visits it, and the hall goes to the clan that has hurt him most
 * by the time he dies. Nobody has to register.
 *
 * @author BiggBoss
 */
public final class FortressOfResistance implements Script {
    private static final int MESSENGER = 35382;
    private static final int NURKA = 35375;

    private final ClanHallSiege<Visit> siege;

    /** Of Nurka, in one siege. */
    @RequiredArgsConstructor
    private static final class Visit implements HallBattle {
        private final ClanDamage damage = new ClanDamage();
        private final Spawns spawns;
        private final int nurkaHandle;

        /** He comes as the siege begins. */
        private static Visit begin(Spawns spawns) {
            final int roll = ClockBridge.random().nextInt(100);
            return new Visit(spawns, spawns.spawn(NURKA, placeOfNurka(roll)).getObjectId());
        }

        @Override
        public void ends() {
            if ((World.findObject(nurkaHandle) instanceof Npc npc) && (npc.getId() == NURKA)) {
                spawns.despawn(npc);
            }
        }
    }

    FortressOfResistance(HallSieges sieges, Spawns spawns) {
        siege = sieges.of(
                ClanHallSiege.FORTRESS_OF_RESISTANCE,
                HallSiegeKind.STORM.toBuilder().leastClans(0).build(),
                new PlainRegistrations(ClanHallSiege.FORTRESS_OF_RESISTANCE),
                () -> Visit.begin(spawns));
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MESSENGER).firstTalk(this::tellOfTheNextVisit);
        on.npc(NURKA)
                .attack(blow -> siege.battle().ifPresent(visit -> struck(visit.damage, blow)))
                .kill(_ -> siege.battle()
                        .ifPresent(visit -> visit.damage.most().ifPresentOrElse(siege::wonBy, siege::endInADraw)));
        on.whenLoaded(siege::load);
    }

    /** @param roll of a hundred */
    static Location placeOfNurka(int roll) {
        if (roll < 30) {
            return new Location(45109, 112124, -1900);
        }
        return roll < 70 ? new Location(47653, 110816, -2110) : new Location(47247, 109396, -2000);
    }

    private void tellOfTheNextVisit(Talk talk) {
        talk.open(
                "partisan_ordery_brakel001.htm",
                Map.of("nextSiege", DateFormatUtils.format(siege.getSiegeDate().getTime(), "yyyy-MM-dd HH:mm:ss")));
    }

    private void struck(ClanDamage damage, Attack blow) {
        final Clan clan = blow.player().getClan();
        if ((clan != null) && !siege.ownsAnotherHall(clan)) {
            damage.add(clan, blow.damage());
        }
    }
}
