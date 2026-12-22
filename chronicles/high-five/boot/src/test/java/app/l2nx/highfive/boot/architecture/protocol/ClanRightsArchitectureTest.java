/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.groups.AbstractPlayerGroup;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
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
 * A packet that changes a clan, an alliance, a party or a command channel asks whether the player may. That it also refuses
 * is checked packet by packet in {@code ClanRightsTest} of the server module: a new packet gets a line there.
 */
@AnalyzeClasses(
        packages = "app.l2nx.highfive.network.protocol.p267.clientpackets",
        importOptions = ImportOption.DoNotIncludeTests.class)
class ClanRightsArchitectureTest {
    private static final Set<Class<?>> GROUPS = Set.of(AbstractPlayerGroup.class, Party.class, CommandChannel.class);
    private static final Set<Class<?>> CLANS = Set.of(Clan.class, ClanMember.class, ClanTable.class);

    /** Whatever is not named like a question counts as a change. */
    private static final String QUESTION =
            "(get|is|has|check|find|collect|contains|for|broadcast|send)[A-Z].*|size|equals";

    private static final Set<String> RIGHTS =
            Set.of("hasAccess", "isClanLeader", "checkClanJoinCondition", "checkAllyJoinCondition");
    private static final Set<String> GROUP_RIGHTS = Set.of("isLeader", "getLeader");

    /** The player answers an invitation or a vote, or leaves: everybody decides that for themselves. */
    private static final Set<String> OWN_DECISIONS = Set.of(
            "AnswerPartyLootModification",
            "RequestAnswerJoinParty",
            "RequestExAcceptJoinMPCC",
            "RequestWithDrawalParty");

    @ArchTest
    static void everyPacketThatChangesAClanOrAGroup_shouldAskForTheRight(JavaClasses classes) {
        final Set<String> unasked = classes.stream()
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
        return (on(call, CLANS) || on(call, GROUPS)) && !call.getName().matches(QUESTION);
    }

    private static boolean asksForARight(JavaMethodCall call) {
        return RIGHTS.contains(call.getName()) || (on(call, GROUPS) && GROUP_RIGHTS.contains(call.getName()));
    }

    private static boolean on(JavaMethodCall call, Set<Class<?>> owners) {
        return owners.stream().anyMatch(call.getTargetOwner()::isEquivalentTo);
    }
}
