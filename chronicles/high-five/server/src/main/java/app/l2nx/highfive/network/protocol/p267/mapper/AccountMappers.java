/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.character.view.PcCafePointsShown;
import app.l2nx.highfive.character.view.TitleColorsOffered;
import app.l2nx.highfive.item.view.PremiumItemsShown;
import app.l2nx.highfive.item.view.PremiumItemsWaiting;
import app.l2nx.highfive.mail.view.MailContactAdded;
import app.l2nx.highfive.mail.view.MailContactsShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExConfirmAddingContact;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExGetPremiumItemList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExNotifyPremiumItem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPCCafePointInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExRequestChangeNicknameColor;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowContactList;
import java.util.List;
import org.springframework.stereotype.Component;

/** The address book, the colour of a title and what the player has from outside of the game. */
@Component
final class AccountMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(MailContactsShown.class, ExShowContactList::new),
                shared(MailContactAdded.class, ExConfirmAddingContact::new),
                shared(TitleColorsOffered.class, ExRequestChangeNicknameColor::new),
                shared(PcCafePointsShown.class, ExPCCafePointInfo::new),
                shared(PremiumItemsShown.class, ExGetPremiumItemList::new),
                shared(PremiumItemsWaiting.class, _ -> ExNotifyPremiumItem.STATIC_PACKET));
    }
}
