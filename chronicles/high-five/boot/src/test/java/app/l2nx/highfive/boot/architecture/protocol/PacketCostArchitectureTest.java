/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.FloodProtectors;
import com.tngtech.archunit.core.domain.AccessTarget;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.slf4j.Logger;

/**
 * One packet of a client may become thousands: everybody around gets what it shows. The network lets 40 packets a second
 * through, so a packet that shows something to others asks {@link FloodProtectors} first.
 */
@AnalyzeClasses(
        packages = "app.l2nx.highfive.network.protocol.p267.clientpackets",
        importOptions = ImportOption.DoNotIncludeTests.class)
class PacketCostArchitectureTest {
    /** The appearance of a player goes out at most ten times a second, however often it is marked. */
    private static final String SHOWS = "broadcast(?!UserInfo$).*|resend|sendToAll|forEachViewer(Port)?";

    /** Each needs what cannot be repeated at will: a scroll, an invitation, a party in the channel, a clan to leave. */
    private static final Set<String> BOUNDED = Set.of(
            "AnswerCoupleAction",
            "RequestAnswerJoinPledge",
            "RequestEnchantItem",
            "RequestExOustFromMPCC",
            "RequestWithdrawalPledge");

    /** TODO: a limit for each when the work on boats is done; the set only gets smaller. */
    private static final Set<String> NOT_YET =
            Set.of("RequestGetOffVehicle", "RequestGetOnVehicle", "RequestMoveToLocationInVehicle");

    @ArchTest
    static void everyPacketThatShowsSomethingToOthers_shouldHaveALimit(JavaClasses classes) {
        final Set<String> unlimited = classes.stream()
                .filter(packet -> packet.getCodeUnitAccessesFromSelf().stream()
                        .anyMatch(access -> showsToOthers(access.getTarget())))
                .filter(packet -> packet.getMethodCallsFromSelf().stream()
                        .noneMatch(call -> call.getTargetOwner().isEquivalentTo(FloodProtectors.class)))
                .map(JavaClass::getSimpleName)
                .collect(Collectors.toCollection(TreeSet::new));

        final Set<String> expected = new TreeSet<>(BOUNDED);
        expected.addAll(NOT_YET);
        assertThat(unlimited).isEqualTo(expected);
    }

    /** An event told to a player reaches one client, told to a group or a zone everybody in it. */
    private static boolean showsToOthers(AccessTarget target) {
        return target.getName().matches(SHOWS)
                || target.getOwner().isEquivalentTo(Replication.class)
                || (target.getName().equals("tell") && !target.getOwner().isAssignableTo(WorldObject.class));
    }

    @ArchTest
    static void everyPacket_shouldWarnThroughTheLimitOfItsClient(JavaClasses classes) {
        assertThat(classes.stream()
                        .filter(packet -> !packet.isEquivalentTo(ClientPacket.class))
                        .filter(packet -> packet.getMethodCallsFromSelf().stream()
                                .anyMatch(call -> call.getTargetOwner().isEquivalentTo(Logger.class)
                                        && call.getName().equals("warn")))
                        .map(JavaClass::getSimpleName))
                .as("ClientPacket.warn keeps one client from filling the log")
                .isEmpty();
    }
}
