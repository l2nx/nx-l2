/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clan.BloodAlliances;
import app.l2nx.highfive.clan.ClanDissolution;
import app.l2nx.highfive.clan.ClanFounding;
import app.l2nx.highfive.clan.ClanGrowth;
import app.l2nx.highfive.clan.ClanLeadership;
import app.l2nx.highfive.clan.ClanRanks;
import app.l2nx.highfive.clan.ClanReputation;
import app.l2nx.highfive.clan.ClanSkillGrants;
import app.l2nx.highfive.clan.ClanSkillTeaching;
import app.l2nx.highfive.clan.ClanSkills;
import app.l2nx.highfive.clan.ClanSubunit;
import app.l2nx.highfive.clan.ClanSubunits;
import app.l2nx.highfive.clan.ClanWars;
import app.l2nx.highfive.clan.CrestTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.groups.AbstractPlayerGroup;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.matching.ChannelRooms;
import app.l2nx.highfive.matching.MatchingRooms;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A packet that changes a clan, an alliance, a party, a command channel or a matching room asks whether the player may.
 * That it also refuses is checked one by one in {@code CommandChannelHandlersTest} and {@code PartyRoomHandlersTest} of the server
 * module: a new packet gets a line there. A change made through {@code Player} is not seen here.
 */
@AnalyzeClasses(
        packages = {
            "app.l2nx.highfive.network.protocol.p267.clientpackets",
            "app.l2nx.highfive.clan",
            "app.l2nx.highfive.matching.command",
            "app.l2nx.highfive.party.command"
        },
        importOptions = ImportOption.DoNotIncludeTests.class)
class ClanRightsArchitectureTest {
    private static final Set<Class<?>> GROUPS = Set.of(AbstractPlayerGroup.class, Party.class, CommandChannel.class);
    private static final Set<Class<?>> ROOMS = Set.of(MatchingRooms.class, ChannelRooms.class);
    private static final Set<Class<?>> CLANS = Set.of(
            Clan.class,
            ClanMember.class,
            ClanTable.class,
            CrestTable.class,
            ClanWars.class,
            ClanFounding.class,
            ClanDissolution.class,
            ClanGrowth.class,
            ClanLeadership.class,
            ClanRanks.class,
            ClanReputation.class,
            BloodAlliances.class,
            ClanSkills.class,
            ClanSkillGrants.class,
            ClanSkillTeaching.class,
            ClanSubunit.class,
            ClanSubunits.class);

    /** Whatever is not named like a question counts as a change. */
    private static final String QUESTION =
            "(get|is|has|check|find|collect|contains|for|broadcast|send)[A-Z].*|get|size|equals|find|page|roomOf|refusal|firstFor";

    private static final Set<String> RIGHTS = Set.of("hasAccess", "isClanLeader", "mayInvite", "refusalToExpel");
    private static final Set<String> GROUP_RIGHTS = Set.of("isLeader", "getLeader");

    private static final Set<String> ROOM_RIGHTS = Set.of("ownedBy", "ledBy", "mayOpen");

    /** The player answers an invitation, enters or leaves: everybody decides that for themselves. */
    private static final Set<String> OWN_DECISIONS = Set.of(
            "AnswerPartyDistributionHandler",
            "LeavePartyHandler",
            "EnterPartyRoomHandler",
            "EnterAnyPartyRoomHandler",
            "EnterChannelRoomHandler",
            "LeaveChannelRoomHandler",
            "LeavePartyRoomHandler");

    @ArchTest
    static void everyPacketThatChangesAClanOrAGroup_shouldAskForTheRight(JavaClasses classes) {
        final Set<String> unasked = classes.stream()
                // Whoever calls these asks.
                .filter(packet -> CLANS.stream().noneMatch(packet::isEquivalentTo))
                .filter(packet -> calls(packet).anyMatch(ClanRightsArchitectureTest::changes))
                .filter(packet -> calls(packet).noneMatch(ClanRightsArchitectureTest::asksForARight))
                .map(JavaClass::getSimpleName)
                .collect(Collectors.toSet());

        assertThat(unasked).isEqualTo(OWN_DECISIONS);
    }

    private static Stream<JavaMethodCall> calls(JavaClass packet) {
        return packet.getMethodCallsFromSelf().stream();
    }

    private static boolean changes(JavaMethodCall call) {
        return (on(call, CLANS) || on(call, GROUPS) || on(call, ROOMS))
                && !call.getName().matches(QUESTION);
    }

    private static boolean asksForARight(JavaMethodCall call) {
        return RIGHTS.contains(call.getName())
                || (on(call, GROUPS) && GROUP_RIGHTS.contains(call.getName()))
                || (on(call, ROOMS) && ROOM_RIGHTS.contains(call.getName()));
    }

    private static boolean on(JavaMethodCall call, Set<Class<?>> owners) {
        return owners.stream().anyMatch(call.getTargetOwner()::isEquivalentTo);
    }
}
