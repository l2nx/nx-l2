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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Warpgate;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.script.ZoneVisit;
import app.l2nx.highfive.scripts.quests.Q00130_PathToHellbound.Q00130_PathToHellbound;
import app.l2nx.highfive.scripts.quests.Q00133_ThatsBloodyHot.Q00133_ThatsBloodyHot;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * The warp gates lead to Hellbound. Whoever may not be there is sent back.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Warpgate implements Script {
    private static final int[] WARPGATES = {32314, 32315, 32316, 32317, 32318, 32319};
    private static final int HELLBOUND = 40101;
    private static final Location ENTRANCE = new Location(-11272, 236464, -3248);
    private static final Location OUTSIDE = new Location(-16555, 209375, -3670);
    private static final int MAP_OF_HELLBOUND = 9994;
    private static final Duration UNTIL_SENT_BACK = Duration.ofSeconds(1);

    private final Quests quests;
    private final Items items;
    private final Timers timers;
    private final Movements movements;
    private final Hellbound hellbound;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(WARPGATES)
                .firstTalk(talk -> talk.open(hellbound.isLocked() ? "Warpgate-01.html" : "Warpgate-02.html"))
                .link("enter", this::enter);
        on.zone(HELLBOUND).enter(this::receive);
    }

    private void enter(Click click) {
        if (mayEnter(click.player())) {
            movements.teleportNear(click.player(), ENTRANCE);
        } else {
            click.open("Warpgate-03.html");
        }
    }

    private void receive(ZoneVisit visit) {
        if (!(visit.creature() instanceof Player player)) {
            return;
        }
        if (!mayEnter(player) && !player.isGM() && !EventPlayers.isOn(player)) {
            sendBackSoon(player);
        } else if (!Radar.isMapAllowed(player) && items.has(player, MAP_OF_HELLBOUND)) {
            Radar.allowMap(player);
        }
    }

    private void sendBackSoon(Player player) {
        timers.with(player).after(UNTIL_SENT_BACK, () -> sendBack(player));
    }

    /** The ferry from Giran sails through: its passengers are left alone, and asked again should one go overboard here. */
    private void sendBack(Player player) {
        if (!ZoneManager.getInstance().getZoneById(HELLBOUND).isCharacterInZone(player)) {
            return;
        }
        if (Vehicle.isStillAboard(player)) {
            sendBackSoon(player);
        } else {
            movements.teleportNear(player, OUTSIDE);
        }
    }

    private boolean mayEnter(Player player) {
        return !player.isFlying()
                && (GameSettings.HELLBOUND.get().withoutQuest()
                        || quests.of(player, Q00130_PathToHellbound.class).isCompleted()
                        || quests.of(player, Q00133_ThatsBloodyHot.class).isCompleted());
    }
}
