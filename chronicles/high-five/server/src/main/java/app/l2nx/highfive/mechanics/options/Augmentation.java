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
package app.l2nx.highfive.mechanics.options;

import app.l2nx.highfive.data.xml.OptionData;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/** Two options of an item, packed into one number as the client shows it. */
@Slf4j
@Getter
public class Augmentation {
    private final int augmentationId;
    private final List<Options> options = new ArrayList<>(2);

    public Augmentation(int augmentationId) {
        this.augmentationId = augmentationId;
        for (int id : new int[] {augmentationId & 0xFFFF, augmentationId >> 16}) {
            final Options option = OptionData.getInstance().getOptions(id);
            if (option != null) {
                options.add(option);
            } else {
                log.warn("Couldn't find option: {}", id);
            }
        }
    }
}
