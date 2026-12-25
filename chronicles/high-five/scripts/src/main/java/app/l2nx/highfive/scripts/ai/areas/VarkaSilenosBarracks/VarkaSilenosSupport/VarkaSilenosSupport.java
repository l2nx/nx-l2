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
package app.l2nx.highfive.scripts.ai.areas.VarkaSilenosBarracks.VarkaSilenosSupport;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.areas.TribeSupport.TribeSupport;
import app.l2nx.highfive.scripts.ai.areas.TribeSupport.TribeSupport.Tribe;
import lombok.RequiredArgsConstructor;

/**
 * The camp of the Varka Silenos; a buff costs seeds of nepenthes.
 *
 * @author Nyaran
 */
@RequiredArgsConstructor
public final class VarkaSilenosSupport implements Script {
    private static final Tribe TRIBE = Tribe.builder()
            .hierarch(31377)
            .messenger(31378)
            .soulGuide(31379)
            .grocer(31380)
            .warehouseKeeper(31381)
            .trader(31382)
            .gatekeeper(31383)
            .firstMark(7222)
            .payment(7187)
            .build();

    private final TribeSupport support;

    @Override
    public void register(ScriptRegistration on) {
        support.register(on, TRIBE);
    }
}
