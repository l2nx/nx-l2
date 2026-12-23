/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.skill.view.EffectIcon;
import app.l2nx.highfive.skill.view.PartyMemberAbnormalsShown;
import app.l2nx.highfive.skill.view.PartyMemberAbnormalsShown.Kind;
import app.l2nx.highfive.world.view.TestVitals;
import java.util.List;

/** One event of each kind for the tests of the mappers: every number in them is another one. */
public final class PartyEvents {
    public static final PartySummonView SUMMON = PartySummonView.builder()
            .handle(0x21)
            .displayId(12_077)
            .summonType(2)
            .ownerHandle(0x11)
            .name("W")
            .vitals(new TestVitals(31.9, 32, 33.9, 34, 0, 0))
            .level(35)
            .build();
    private static final PartyMemberView MEMBER = PartyMemberView.builder()
            .handle(0x11)
            .name("A")
            .vitals(new TestVitals(3.9, 4, 5.9, 6, 1.9, 2))
            .level(85)
            .classId(88)
            .race(Race.ORC)
            .vitalityPoints(9)
            .premium(true)
            .summon(SUMMON)
            .build();
    public static final PartyMemberChanged CHANGED = PartyMemberChanged.builder()
            .handle(0x11)
            .name("A")
            .vitals(MEMBER.vitals())
            .level(85)
            .classId(88)
            .vitalityPoints(9)
            .build();
    public static final PartyShown SHOWN = new PartyShown(
            0x11,
            PartyDistributionType.BY_TURN,
            List.of(
                    MEMBER,
                    MEMBER.toBuilder().handle(0x12).premium(false).summon(null).build()));
    public static final PartyMemberJoined JOINED = new PartyMemberJoined(
            0x11, PartyDistributionType.BY_TURN, SHOWN.others().get(1));
    public static final PartyPositionsShown POSITIONS =
            new PartyPositionsShown(List.of(new PartyPositionsShown.Place(0x11, new Location(1, 2, -3))));
    private static final ChannelPartyView CHANNEL_PARTY = new ChannelPartyView("A", 0x11, 9);
    public static final ChannelPartyChanged CHANNEL_CHANGED = new ChannelPartyChanged(CHANNEL_PARTY, true);
    public static final ChannelShown CHANNEL = new ChannelShown("A", 18, List.of(CHANNEL_PARTY));
    public static final ChannelPartyShown CHANNEL_MEMBERS =
            new ChannelPartyShown(List.of(new ChannelPartyShown.Member("A", 0x11, 88)));
    public static final PartyMemberAbnormalsShown EFFECTS = new PartyMemberAbnormalsShown(
            0x11, Kind.SERVITOR, List.of(new EffectIcon(1_204, 102, 1_200), new EffectIcon(5, 1, null)));

    private PartyEvents() {}
}
