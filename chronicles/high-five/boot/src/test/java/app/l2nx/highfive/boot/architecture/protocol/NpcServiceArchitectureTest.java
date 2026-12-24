/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the NPCs and the handlers of their links send. A new packet named anywhere else is refused by {@link
 * LegacyRouteRules}.
 *
 * <p>A window an NPC opens is answered by packets that name no NPC. What answers it asks for the service the NPC opened
 * ({@link NpcServices}); the old packets left are listed here with what guards them instead.
 */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class NpcServiceArchitectureTest {
    private static final String PACKETS = "app.l2nx.highfive.network.protocol.p267.serverpackets";

    /** Their answers check the NPC by themselves; the set only gets smaller. */
    private static final Set<String> NOT_YET_SERVICES = Set.of("SortedWareHouseWithdrawalList");

    /** They only show something, or what answers them belongs to no NPC. */
    private static final Set<String> NO_SERVICES = Set.of(
            "AbstractMessagePacket",
            "ActionFailed",
            "ExChangeNpcState",
            "ExCubeGameChangePoints",
            "ExCubeGameExtendedChangePoints",
            "ExPVPMatchCCRetire",
            "ExShowQuestInfo",
            "InventoryUpdate",
            "ServerPacket",
            "SocialAction",
            "StatusUpdate",
            "StopMove",
            "SystemMessage");

    @ArchTest
    static void everyPacketAnNpcSends_shouldBeListed(JavaClasses classes) {
        final Set<String> sent = npcSide(classes)
                .flatMap(type -> type.getDirectDependenciesFromSelf().stream())
                .map(dependency -> dependency.getTargetClass())
                .filter(target -> target.getPackageName().equals(PACKETS))
                .map(target -> target.getSimpleName())
                .collect(Collectors.toCollection(TreeSet::new));

        final Set<String> listed = new TreeSet<>(NOT_YET_SERVICES);
        listed.addAll(NO_SERVICES);
        assertThat(sent)
                .as("a new window of an NPC is a view event, and what answers it needs an NpcService")
                .isSubsetOf(listed);
    }

    @ArchTest
    static void everyService_shouldBeOpenedByAnNpcAndAskedForByAPacket(JavaClasses classes) {
        for (NpcService service : NpcService.values()) {
            assertThat(classes.stream().filter(type -> names(type, service) && calls(type, "open")))
                    .as("the NPCs that open %s", service)
                    .isNotEmpty();
            assertThat(classes.stream()
                            .filter(type -> names(type, service) && (calls(type, "admits") || calls(type, "serves"))))
                    .as("the packets that ask for %s", service)
                    .isNotEmpty();
        }
    }

    // By name: the scripts are only on the runtime classpath of this module.
    private static Stream<JavaClass> npcSide(JavaClasses classes) {
        return classes.stream()
                .filter(type -> type.getPackageName().startsWith("app.l2nx.highfive.scripts.handlers.bypass.npc")
                        || type.getPackageName().startsWith("app.l2nx.highfive.scripts.ai.others.SymbolMaker")
                        || type.isAssignableTo(Npc.class));
    }

    private static boolean names(JavaClass type, NpcService service) {
        return type.getFieldAccessesFromSelf().stream()
                .anyMatch(access -> access.getTargetOwner().isEquivalentTo(NpcService.class)
                        && access.getTarget().getName().equals(service.name()));
    }

    private static boolean calls(JavaClass type, String method) {
        return type.getMethodCallsFromSelf().stream()
                .anyMatch(call -> call.getTargetOwner().isEquivalentTo(NpcServices.class)
                        && call.getTarget().getName().equals(method));
    }
}
