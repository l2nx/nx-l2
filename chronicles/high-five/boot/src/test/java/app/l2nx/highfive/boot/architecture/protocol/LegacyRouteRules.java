/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleName;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.nameMatching;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import app.l2nx.highfive.boot.architecture.layout.SliceLayoutRules;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Collection;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class LegacyRouteRules {
    static final LegacyRouteRules CHRONICLE =
            new LegacyRouteRules(SliceLayoutRules.CHRONICLE_ROOT, "app.l2nx.protocol.game");

    private static final List<String> PROTOCOLS = List.of("p267", "p557");
    private static final String PROTOCOL = ".network.protocol.";
    private static final String ADAPTER = PROTOCOL + "p267";
    private static final String SERVER_SIDE_RECORDS = ADAPTER + ".wire";

    /** The packages of old packets and of records; in those that hold both directions the server's begin with an S. */
    private static final DescribedPredicate<JavaClass> IS_A_SERVER_PACKET = DescribedPredicate.describe(
            "a packet of the server",
            type -> type.getPackageName().matches(".*\\.p\\d+\\.serverpackets(\\..*)?")
                    || (type.getPackageName().matches(".*\\.p\\d+\\.wire")
                            && topLevel(type).getSimpleName().matches("S[A-Z].*")));

    private final String root;
    private final String wire;

    /**
     * A packet put together anywhere else reaches the clients of one protocol only. The adapters write the frames there is
     * no event for: the answer to the version, the ping, the goodbye of a server that stops.
     */
    ArchRule serverPackets() {
        final String[] mappers = PROTOCOLS.stream()
                .map(protocol -> root + PROTOCOL + protocol + ".mapper..")
                .toArray(String[]::new);
        return classes()
                .that()
                .resideInAPackage(root + "..")
                .and()
                .resideOutsideOfPackages(mappers)
                .and(not(IS_A_SERVER_PACKET))
                .and(not(nameMatching(".*\\.P\\d+Adapter(\\$.*)?")))
                .should(notReferenceAServerPacket())
                .as("only the mappers of a protocol put together what the server sends");
    }

    // The server draws the frame cipher's keys before a protocol is known, so their factory is open to it.
    ArchRule wireRecordReferences() {
        return CompositeArchRule.of(
                        PROTOCOLS.stream().map(this::recordsStayInTheirAdapter).toList())
                .as("only the adapter of a protocol references its wire records");
    }

    private ArchRule recordsStayInTheirAdapter(String protocol) {
        final String adapter = root + ".network.protocol." + protocol;
        return noClasses()
                .that()
                .resideInAPackage(root + "..")
                .and()
                .resideOutsideOfPackage(adapter + "..")
                .should()
                .dependOnClassesThat(resideInAnyPackage(wire + "." + protocol + "..", adapter + ".wire..")
                        .and(not(simpleName("GameXorKeys"))))
                .allowEmptyShould(true);
    }

    ArchRule serverSideRecords() {
        return classes()
                .that()
                .resideInAPackage(root + SERVER_SIDE_RECORDS + "..")
                .should()
                .onlyDependOnClassesThat()
                .resideInAnyPackage(
                        root + SERVER_SIDE_RECORDS + "..",
                        "app.l2nx.protocol.codec..",
                        "app.l2nx.protocol..",
                        "io.netty.buffer..",
                        "java..",
                        "lombok..")
                .as("a wire record kept in the server depends on the codec and the protocol modules only")
                .allowEmptyShould(true);
    }

    private ArchCondition<JavaClass> notReferenceAServerPacket() {
        return new ArchCondition<>("not reference a server packet") {
            // One line per (top-level origin, top-level packet): nested and anonymous classes renumber on edits.
            private final SortedMap<String, JavaClass> references = new TreeMap<>();

            @Override
            public void init(Collection<JavaClass> allObjectsToTest) {
                references.clear();
            }

            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                origin.getDirectDependenciesFromSelf().stream()
                        .map(Dependency::getTargetClass)
                        .map(JavaClass::getBaseComponentType)
                        .filter(IS_A_SERVER_PACKET)
                        .forEach(target -> references.putIfAbsent(
                                topLevel(origin).getName() + " references "
                                        + topLevel(target).getName(),
                                origin));
            }

            @Override
            public void finish(ConditionEvents events) {
                references.forEach((message, origin) -> events.add(SimpleConditionEvent.violated(origin, message)));
            }
        };
    }

    private static JavaClass topLevel(JavaClass type) {
        JavaClass current = type;
        while (current.getEnclosingClass().isPresent()) {
            current = current.getEnclosingClass().get();
        }
        return current;
    }
}
