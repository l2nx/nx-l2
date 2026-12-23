/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.party.PartyAnswer;
import app.l2nx.highfive.party.view.ChannelClosed;
import app.l2nx.highfive.party.view.ChannelInvited;
import app.l2nx.highfive.party.view.ChannelOpened;
import app.l2nx.highfive.party.view.ChannelPartyChanged;
import app.l2nx.highfive.party.view.ChannelPartyShown;
import app.l2nx.highfive.party.view.ChannelPartyView;
import app.l2nx.highfive.party.view.ChannelShown;
import app.l2nx.highfive.party.view.PartyClosed;
import app.l2nx.highfive.party.view.PartyDistributionAsked;
import app.l2nx.highfive.party.view.PartyDistributionDecided;
import app.l2nx.highfive.party.view.PartyInvitationAnswered;
import app.l2nx.highfive.party.view.PartyInvited;
import app.l2nx.highfive.party.view.PartyMemberChanged;
import app.l2nx.highfive.party.view.PartyMemberJoined;
import app.l2nx.highfive.party.view.PartyMemberLeft;
import app.l2nx.highfive.party.view.PartyMemberView;
import app.l2nx.highfive.party.view.PartyPositionsShown;
import app.l2nx.highfive.party.view.PartyShown;
import app.l2nx.highfive.party.view.PartySummonChanged;
import app.l2nx.highfive.party.view.PartySummonLeft;
import app.l2nx.highfive.party.view.PartySummonShown;
import app.l2nx.highfive.party.view.PartySummonView;
import app.l2nx.highfive.skill.view.PartyMemberAbnormalsShown;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.protocol.game.p557.wire.ChannelParty;
import app.l2nx.protocol.game.p557.wire.PartyMember;
import app.l2nx.protocol.game.p557.wire.PartySummon;
import app.l2nx.protocol.game.p557.wire.SAskJoinParty;
import app.l2nx.protocol.game.p557.wire.SExAskJoinMpcc;
import app.l2nx.protocol.game.p557.wire.SExAskModifyPartyLooting;
import app.l2nx.protocol.game.p557.wire.SExCloseMpcc;
import app.l2nx.protocol.game.p557.wire.SExMpccPartyInfoUpdate;
import app.l2nx.protocol.game.p557.wire.SExMpccShowPartyMemberInfo;
import app.l2nx.protocol.game.p557.wire.SExMultiPartyCommandChannelInfo;
import app.l2nx.protocol.game.p557.wire.SExOpenMpcc;
import app.l2nx.protocol.game.p557.wire.SExPartyPetWindow;
import app.l2nx.protocol.game.p557.wire.SExPartyPetWindowDelete;
import app.l2nx.protocol.game.p557.wire.SExSetPartyLooting;
import app.l2nx.protocol.game.p557.wire.SJoinParty;
import app.l2nx.protocol.game.p557.wire.SPartyMemberPosition;
import app.l2nx.protocol.game.p557.wire.SPartySmallWindowAdd;
import app.l2nx.protocol.game.p557.wire.SPartySmallWindowAll;
import app.l2nx.protocol.game.p557.wire.SPartySmallWindowDelete;
import app.l2nx.protocol.game.p557.wire.SPartySmallWindowDeleteAll;
import app.l2nx.protocol.game.p557.wire.SPartySmallWindowUpdate;
import app.l2nx.protocol.game.p557.wire.SPartySpelledInfo;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class PartyMappers implements P557Table {
    private static final int NPC_ID_OFFSET = 1_000_000;

    private final SkillData skills;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        PartyInvited.class,
                        event -> new SAskJoinParty(
                                event.inviterName(), event.distribution().getId())),
                shared(
                        PartyInvitationAnswered.class,
                        event -> new SJoinParty(
                                numberOf(event.answer()),
                                event.distribution() == null
                                        ? 0
                                        : event.distribution().getId())),
                shared(PartyMemberChanged.class, PartyMappers::changed),
                shared(
                                PartyShown.class,
                                event -> new SPartySmallWindowAll(
                                        event.leaderHandle(),
                                        event.distribution().getId(),
                                        event.others().stream()
                                                .map(PartyMappers::member)
                                                .toList()))
                        .sizeHint(1_024),
                shared(PartyClosed.class, _ -> new SPartySmallWindowDeleteAll()),
                shared(
                        PartyMemberJoined.class,
                        event -> new SPartySmallWindowAdd(
                                event.leaderHandle(), event.distribution().getId(), member(event.member()))),
                shared(PartyMemberLeft.class, event -> new SPartySmallWindowDelete(event.handle(), event.name())),
                shared(PartyMemberAbnormalsShown.class, this::effects).sizeHint(512),
                shared(PartySummonShown.class, event -> new SExPartyPetWindow(true, summon(event.summon()))),
                shared(PartySummonChanged.class, event -> new SExPartyPetWindow(false, summon(event.summon()))),
                shared(PartySummonLeft.class, event -> left(event.summon())),
                shared(PartyPositionsShown.class, PartyMappers::positions).sizeHint(160),
                shared(
                        PartyDistributionAsked.class,
                        event -> new SExAskModifyPartyLooting(
                                event.leaderName(), event.distribution().getId())),
                shared(
                        PartyDistributionDecided.class,
                        event -> new SExSetPartyLooting(
                                event.changed(), event.distribution().getId())),
                shared(ChannelOpened.class, _ -> new SExOpenMpcc()),
                shared(ChannelClosed.class, _ -> new SExCloseMpcc()),
                shared(ChannelInvited.class, event -> new SExAskJoinMpcc(event.inviterName())),
                shared(
                        ChannelPartyChanged.class,
                        event -> new SExMpccPartyInfoUpdate(party(event.party()), event.joined())),
                shared(
                        ChannelShown.class,
                        event -> new SExMultiPartyCommandChannelInfo(
                                event.leaderName(),
                                event.members(),
                                event.parties().stream()
                                        .map(PartyMappers::party)
                                        .toList())),
                shared(
                        ChannelPartyShown.class,
                        event -> new SExMpccShowPartyMemberInfo(event.members().stream()
                                .map(member -> new SExMpccShowPartyMemberInfo.Member(
                                        member.name(), member.handle(), member.classId()))
                                .toList())));
    }

    private static ChannelParty party(ChannelPartyView party) {
        return new ChannelParty(party.leaderName(), party.leaderHandle(), party.members());
    }

    private static SPartySmallWindowUpdate changed(PartyMemberChanged event) {
        final VitalsView vitals = event.vitals();
        return SPartySmallWindowUpdate.builder()
                .objectId(event.handle())
                .cp((int) vitals.cp())
                .maxCp(vitals.maxCp())
                .hp((int) vitals.hp())
                .maxHp(vitals.maxHp())
                .mp((int) vitals.mp())
                .maxMp(vitals.maxMp())
                .level(event.level())
                .classId(event.classId())
                .vitality(event.vitalityPoints())
                .build();
    }

    private static PartyMember member(PartyMemberView member) {
        final VitalsView vitals = member.vitals();
        return PartyMember.builder()
                .objectId(member.handle())
                .name(member.name())
                .premium(member.premium())
                .cp((int) vitals.cp())
                .maxCp(vitals.maxCp())
                .hp((int) vitals.hp())
                .maxHp(vitals.maxHp())
                .mp((int) vitals.mp())
                .maxMp(vitals.maxMp())
                .vitality(member.vitalityPoints())
                .level(member.level())
                .classId(member.classId())
                .race(member.race().ordinal())
                .summon(member.summon() == null ? null : summon(member.summon()))
                .build();
    }

    private static PartySummon summon(PartySummonView summon) {
        final VitalsView vitals = summon.vitals();
        return PartySummon.builder()
                .objectId(summon.handle())
                .npcId(summon.displayId() + NPC_ID_OFFSET)
                .summonType(summon.summonType())
                .ownerId(summon.ownerHandle())
                .name(summon.name())
                .hp((int) vitals.hp())
                .maxHp(vitals.maxHp())
                .mp((int) vitals.mp())
                .maxMp(vitals.maxMp())
                .level(summon.level())
                .build();
    }

    private static SExPartyPetWindowDelete left(PartySummonView summon) {
        return SExPartyPetWindowDelete.builder()
                .objectId(summon.handle())
                .summonType(summon.summonType())
                .ownerId(summon.ownerHandle())
                .build();
    }

    private static SPartyMemberPosition positions(PartyPositionsShown event) {
        return new SPartyMemberPosition(event.places().stream()
                .map(place -> SPartyMemberPosition.Place.builder()
                        .objectId(place.handle())
                        .x(place.location().getX())
                        .y(place.location().getY())
                        .z(place.location().getZ())
                        .build())
                .toList());
    }

    private SPartySpelledInfo effects(PartyMemberAbnormalsShown event) {
        return new SPartySpelledInfo(event.kind().ordinal(), event.handle(), EffectIcons.of(event.icons(), skills));
    }

    private static int numberOf(PartyAnswer answer) {
        return switch (answer) {
            case ACCEPTED -> 1;
            case DECLINED -> 0;
            case REFUSES_ALL -> -1;
        };
    }
}
