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
package app.l2nx.highfive.mechanics.siege;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.partition.WorldPartition;
import lombok.extern.slf4j.Slf4j;

/**
 * Class managing periodical events with castle
 * @author Vice
 */
@Slf4j
@SingleWriter
public class FortUpdater implements Runnable {

    private final Clan clan;
    private final Fort fort;

    private final FortUpdaterType updaterType;

    public FortUpdater(Fort fort, Clan clan, FortUpdaterType ut) {
        this.fort = fort;
        this.clan = clan;
        updaterType = ut;
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        try {
            switch (updaterType) {
                case PERIODIC_UPDATE: {
                    if ((fort.getOwnerClan() == null) || (fort.getOwnerClan() != clan)) {
                        return;
                    }

                    fort.getOwnerClan().increaseBloodOathCount();

                    if (fort.getFortState() == 2) {
                        if (WorldPartition.writeBehind().move(this::payFee)) {
                            fort.raiseSupplyLeveL();
                        } else {
                            fort.setFortState(1, 0);
                        }
                    }

                    break;
                }
                case MAX_OWN_TIME: {
                    if ((fort.getOwnerClan() == null) || (fort.getOwnerClan() != clan)) {
                        return;
                    }

                    if (fort.getOwnedTime() > (FeatureConfig.FS_MAX_OWN_TIME * 3600)) {
                        fort.removeOwner();
                        fort.setFortState(0, 0);
                    }
                    break;
                }
            }
        } catch (Exception e) {
            log.warn("run: ", e);
        }
    }

    private boolean payFee() {
        // A server may set no fee; a warehouse refuses to take zero.
        if ((FeatureConfig.FS_FEE_FOR_CASTLE > 0)
                && (ItemTransfers.take(
                                ItemProcessType.FEE,
                                clan.getWarehouse(),
                                Inventory.ADENA_ID,
                                FeatureConfig.FS_FEE_FOR_CASTLE,
                                null,
                                null)
                        != null)) {
            return false;
        }

        fort.getContractedCastle().deposit(FeatureConfig.FS_FEE_FOR_CASTLE);
        return true;
    }
}
