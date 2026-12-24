/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.manor.view.CropBuyersShown;
import app.l2nx.highfive.manor.view.CropPlanShown;
import app.l2nx.highfive.manor.view.CropProcurementShown;
import app.l2nx.highfive.manor.view.CropsToSellShown;
import app.l2nx.highfive.manor.view.ManorBasicsShown;
import app.l2nx.highfive.manor.view.ManorCastlesListed;
import app.l2nx.highfive.manor.view.SeedPlanShown;
import app.l2nx.highfive.manor.view.SeedProductionShown;
import app.l2nx.highfive.manor.view.SeedsForSaleShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.BuyListSeed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExSendManorList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowCropInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowCropSetting;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowManorDefaultInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowProcureCropDetail;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowSeedInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowSeedSetting;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowSellCropList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ManorMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ManorCastlesListed.class, ExSendManorList::new),
                shared(SeedsForSaleShown.class, BuyListSeed::new),
                shared(CropsToSellShown.class, ExShowSellCropList::new),
                shared(SeedProductionShown.class, ExShowSeedInfo::new),
                shared(CropProcurementShown.class, ExShowCropInfo::new),
                shared(ManorBasicsShown.class, ExShowManorDefaultInfo::new),
                shared(SeedPlanShown.class, ExShowSeedSetting::new),
                shared(CropPlanShown.class, ExShowCropSetting::new),
                shared(CropBuyersShown.class, ExShowProcureCropDetail::new));
    }
}
