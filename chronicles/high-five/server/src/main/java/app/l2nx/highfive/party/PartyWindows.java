/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.view.CreatureVitals;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.Premiums;
import app.l2nx.highfive.party.view.PartyMemberChanged;
import app.l2nx.highfive.party.view.PartyMemberJoined;
import app.l2nx.highfive.party.view.PartyMemberView;
import app.l2nx.highfive.party.view.PartyPositionsShown;
import app.l2nx.highfive.party.view.PartyShown;
import app.l2nx.highfive.party.view.PartySummonView;
import app.l2nx.highfive.vitality.Vitality;
import java.util.function.Function;

/** What the members of a party see of each other. */
public final class PartyWindows {
    private PartyWindows() {}

    /** To the other members: nobody has a row in their own window. Nothing without a party. */
    public static void tellOthersOfAChange(Player member) {
        final Party party = member.getParty();
        if (party != null) {
            party.broadcastToPartyMembers(member, changed(member));
        }
    }

    public static PartyMemberChanged changed(Player member) {
        return PartyMemberChanged.builder()
                .handle(member.getObjectId())
                .name(member.getName())
                .vitals(new CreatureVitals(member))
                .level(member.getLevel())
                .classId(member.getPlayerClass().getId())
                .vitalityPoints(Vitality.pointsOf(member))
                .build();
    }

    /** The whole window for one member, who has no row in it. */
    public static PartyShown shown(Party party, Player viewer) {
        return new PartyShown(
                party.getLeaderObjectId(),
                party.getDistributionType(),
                party.getMembers().stream()
                        .filter(member -> member != viewer)
                        .map(PartyWindows::member)
                        .toList());
    }

    public static PartyMemberJoined joined(Party party, Player member) {
        return new PartyMemberJoined(party.getLeaderObjectId(), party.getDistributionType(), member(member));
    }

    public static PartyPositionsShown positions(Party party) {
        return new PartyPositionsShown(party.getMembers().stream()
                .map(member -> new PartyPositionsShown.Place(member.getObjectId(), member.getLocation()))
                .toList());
    }

    public static PartySummonView summon(Summon summon) {
        return PartySummonView.builder()
                .handle(summon.getObjectId())
                .displayId(summon.getTemplate().getDisplayId())
                .summonType(summon.getSummonType())
                .ownerHandle(summon.getOwner().getObjectId())
                .name(summon.getName())
                .vitals(new CreatureVitals(summon))
                .level(summon.getLevel())
                .build();
    }

    /** About a summon, to the members other than its owner. Nothing without a party. */
    public static void tellOthersOfASummon(Summon summon, Function<PartySummonView, ViewEvent> event) {
        final Player owner = summon.getOwner();
        final Party party = owner.getParty();
        if (party != null) {
            party.broadcastToPartyMembers(owner, event.apply(summon(summon)));
        }
    }

    private static PartyMemberView member(Player member) {
        return PartyMemberView.builder()
                .handle(member.getObjectId())
                .name(member.getName())
                .vitals(new CreatureVitals(member))
                .level(member.getLevel())
                .classId(member.getPlayerClass().getId())
                .race(member.getRace())
                .vitalityPoints(Vitality.pointsOf(member))
                .premium(Premiums.isOn(member))
                .summon(member.hasSummon() ? summon(member.getSummon()) : null)
                .build();
    }
}
