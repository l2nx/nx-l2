/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.Source;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.MonitorInstruction;
import java.lang.reflect.AccessFlag;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The world loop waits for no other thread: whoever holds a lock may lose its processor for milliseconds, and the loop
 * would stand as long. What the loop has for another thread it puts into a queue. A class joins the list only when the
 * loop never takes its lock, or when nothing but memory of its own is touched under it.
 */
@AnalyzeClasses(packages = "app.l2nx", importOptions = ImportOption.DoNotIncludeTests.class)
class LockArchitectureTest {
    // With the classes nested in them.
    private static final Set<String> TAKE_A_LOCK = Set.of(
            // The start and the stop of the loops.
            "app.l2nx.engine.core.loop.LoopGroup",
            "app.l2nx.engine.core.loop.LoopWatchdog",
            "app.l2nx.engine.core.partition.PartitionRuntime",
            // Before the world runs: the migration of the database, and what gRPC generates for its first call.
            "app.l2nx.database.PostgresDatabase",
            "app.l2nx.gslink.v1.GsLinkGrpc",
            // A few instructions in memory: a number of an object, the count of sessions, the state of one session.
            "app.l2nx.engine.core.identity.WireHandleAllocator",
            "app.l2nx.engine.core.session.SessionFactory",
            "app.l2nx.engine.core.session.Session",
            // The same: which saves are open. The world loop asks only when the server stops.
            "app.l2nx.engine.core.persistence.aggregate.AggregateWriter",
            // A broadcast belongs to the thread that sends it.
            "app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket");

    @ArchTest
    static final ArchRule locks = classes()
            .that()
            .haveNameNotMatching(
                    TAKE_A_LOCK.stream().map(Pattern::quote).collect(Collectors.joining("|", "(", ")(\\$.*)?")))
            .should(takeNoLock())
            .as("only listed classes take a lock");

    private static ArchCondition<JavaClass> takeNoLock() {
        return new ArchCondition<>("take no lock") {
            @Override
            public void check(JavaClass checked, ConditionEvents events) {
                checked.getMethodCallsFromSelf().stream()
                        .filter(call -> call.getTargetOwner().getPackageName().equals("java.util.concurrent.locks"))
                        .filter(call -> !call.getTargetOwner().getSimpleName().equals("LockSupport"))
                        .forEach(call -> events.add(SimpleConditionEvent.violated(checked, call.getDescription())));
                // ArchUnit does not see a synchronized block.
                checked.getSource()
                        .map(LockArchitectureTest::read)
                        .ifPresent(bytes -> ClassFile.of().parse(bytes).methods().stream()
                                .filter(LockArchitectureTest::isSynchronized)
                                .forEach(method -> events.add(SimpleConditionEvent.violated(
                                        checked,
                                        checked.getName() + "."
                                                + method.methodName().stringValue() + " is synchronized"))));
            }
        };
    }

    private static boolean isSynchronized(MethodModel method) {
        return method.flags().has(AccessFlag.SYNCHRONIZED)
                || method.code()
                        .filter(code -> code.elementStream().anyMatch(MonitorInstruction.class::isInstance))
                        .isPresent();
    }

    private static byte[] read(Source source) {
        try (InputStream bytes = source.getUri().toURL().openStream()) {
            return bytes.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
