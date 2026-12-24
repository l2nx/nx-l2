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
package app.l2nx.highfive.scripts.ai.others.CastleWarehouse;

import app.l2nx.highfive.clan.BloodAlliances;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * The warehouse keepers of the castles keep the Blood Alliances of the clan for its lord and change one for Blood Oaths.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class CastleWarehouse implements Script {
    private static final int[] WAREHOUSE_KEEPERS = {
        35099, // Gludio
        35141, // Dion
        35183, // Giran
        35225, // Oren
        35273, // Aden
        35315, // Innadril
        35362, // Goddard
        35508, // Rune
        35554, // Schuttgart
    };

    private static final int BLOOD_OATH = 9910;
    private static final int BLOOD_ALLIANCE = 9911;
    private static final int OATHS_FOR_AN_ALLIANCE = 30;

    private final Items items;
    private final BloodAlliances bloodAlliances;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(WAREHOUSE_KEEPERS)
                .firstTalk("warehouse-01.html")
                .pages("warehouse-01.html", "warehouse-02.html", "warehouse-03.html")
                .link("warehouse-04.html", ofTheLord(CastleWarehouse::showCount))
                .link("Receive", ofTheLord(this::receive))
                .link("Exchange", ofTheLord(this::exchange));
    }

    private static Consumer<Click> ofTheLord(Consumer<Click> handler) {
        return click -> {
            if (click.npc().isMyLord(click.player())) {
                handler.accept(click);
            } else {
                click.open("warehouse-no.html");
            }
        };
    }

    private static void showCount(Click click) {
        final int count = click.player().getClan().getBloodAllianceCount();
        click.open("warehouse-04.html", Map.of("blood", Integer.toString(count)));
    }

    private void receive(Click click) {
        click.open(bloodAlliances.handOut(click.player()) ? "warehouse-06.html" : "warehouse-05.html");
    }

    private void exchange(Click click) {
        final Exchanged outcome = items.exchange(
                click.player(), Items.item(BLOOD_ALLIANCE, 1), Items.item(BLOOD_OATH, OATHS_FOR_AN_ALLIANCE));
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "warehouse-07.html" : "warehouse-08.html");
        }
    }
}
