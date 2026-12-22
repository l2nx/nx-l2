/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.skill.view.EffectIcon;
import java.util.List;

/** All the icons next to the bars of a member or of a summon; the owner of a summon sees them without a party too. */
public record PartyMemberEffectsShown(int handle, Kind kind, List<EffectIcon> icons) implements ViewEvent {
    public PartyMemberEffectsShown {
        icons = List.copyOf(icons);
    }

    /** In the order of the numbers the clients know here; {@link PartySummonView#summonType()} counts the other way round. */
    public enum Kind {
        PLAYER,
        PET,
        SERVITOR
    }
}
