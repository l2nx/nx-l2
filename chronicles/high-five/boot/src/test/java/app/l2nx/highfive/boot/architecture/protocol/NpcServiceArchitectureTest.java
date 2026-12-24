/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;

/**
 * A window an NPC opens is answered by packets that name no NPC. What answers it asks for the service the NPC opened
 * ({@link NpcServices}).
 */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class NpcServiceArchitectureTest {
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
