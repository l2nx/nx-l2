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
package app.l2nx.highfive.scripts.ai.areas.KetraOrcOutpust.KetraOrcSupport;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.areas.TribeSupport.TribeSupport;
import app.l2nx.highfive.scripts.ai.areas.TribeSupport.TribeSupport.Tribe;
import lombok.RequiredArgsConstructor;

/**
 * The camp of the Ketra Orcs; a buff costs horns of a buffalo.
 *
 * @author Nyaran
 */
@RequiredArgsConstructor
public final class KetraOrcSupport implements Script {
    private static final Tribe TRIBE = Tribe.builder()
            .hierarch(31370)
            .messenger(31371)
            .soulGuide(31372)
            .grocer(31373)
            .warehouseKeeper(31374)
            .trader(31375)
            .gatekeeper(31376)
            .firstMark(7211)
            .payment(7187)
            .build();

    private final TribeSupport support;

    @Override
    public void register(ScriptRegistration on) {
        support.register(on, TRIBE);
    }
}
