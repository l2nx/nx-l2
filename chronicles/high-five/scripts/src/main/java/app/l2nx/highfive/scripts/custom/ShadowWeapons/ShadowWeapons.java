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
package app.l2nx.highfive.scripts.custom.ShadowWeapons;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * @author DrLecter, Nyaran, jurchiks
 */
@RequiredArgsConstructor
public final class ShadowWeapons implements Script {
    // @formatter:off
    private static final int[] MASTERS = {
        30037, 30066, 30070, 30109, 30115, 30120, 30174, 30175, 30176, 30187,
        30191, 30195, 30288, 30289, 30290, 30297, 30373, 30462, 30474, 30498,
        30499, 30500, 30503, 30504, 30505, 30508, 30511, 30512, 30513, 30594,
        30595, 30676, 30677, 30681, 30685, 30687, 30689, 30694, 30699, 30704,
        30845, 30847, 30849, 30854, 30857, 30862, 30865, 30894, 30897, 30900,
        30905, 30910, 30913, 31269, 31272, 31276, 31279, 31285, 31288, 31314,
        31317, 31321, 31324, 31326, 31328, 31331, 31334, 31336, 31958, 31961,
        31965, 31968, 31974, 31977, 31996, 32092, 32093, 32094, 32095, 32096,
        32097, 32098, 32193, 32196, 32199, 32202, 32205, 32206, 32209, 32210,
        32213, 32214, 32217, 32218, 32221, 32222, 32225, 32226, 32229, 32230,
        32233, 32234
    };
    // @formatter:on
    private static final int COUPON_D = 8869;
    private static final int COUPON_C = 8870;

    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        List.of("exchange_both.html", "exchange_d.html", "exchange_c.html", "exchange_no.html")
                .forEach(on::requirePage);
        on.npc(MASTERS).talk(talk -> talk.open(pageFor(talk.player())));
    }

    private String pageFor(Player player) {
        final boolean hasD = items.has(player, COUPON_D);
        final boolean hasC = items.has(player, COUPON_C);
        if (hasD && hasC) {
            return "exchange_both.html";
        }
        if (hasD) {
            return "exchange_d.html";
        }
        return hasC ? "exchange_c.html" : "exchange_no.html";
    }
}
