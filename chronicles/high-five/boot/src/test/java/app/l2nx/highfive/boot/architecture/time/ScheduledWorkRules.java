/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.time;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaConstructor;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.lang.ArchRule;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URL;
import java.net.http.HttpClient;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinTask;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.BaseStream;
import java.util.stream.StreamSupport;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.Schedules;

final class ScheduledWorkRules {
    static final String GAME_PACKAGE = "app.l2nx.highfive..";

    // Reads the datapack before the world runs.
    private static final String PARSE_POOL = "app.l2nx.highfive.data.xml.IXmlReader.parseInParallel";
    // Writes to the login server on a thread of its own, which touches no game state: the world loop would wait for the
    // stream. Its start and shutdown wait on the Spring lifecycle thread, never on the world loop.
    private static final String GS_LINK = "app.l2nx.highfive.network.gslink.LoginServerLink.";
    // Two threads search ways over the terrain beside the loop; they get places and no game state (spec 003 §7).
    private static final String PATH_SEARCH = "app.l2nx.highfive.partition.PathSearchThreads.";
    private static final String WORLD_LIFECYCLE = "app.l2nx.highfive.partition.WorldLifecycle.";

    /** By method, so that a new one of the same class is held to the rule. */
    private static final Set<String> MAY_RUN_THREADS =
            Set.of(PARSE_POOL, GS_LINK + "<init>", GS_LINK + "start", GS_LINK + "shutdown", PATH_SEARCH + "<init>");

    private static final Set<String> MAY_BLOCK = Set.of(
            PARSE_POOL,
            GS_LINK + "start",
            GS_LINK + "isEnded",
            WORLD_LIFECYCLE + "start",
            WORLD_LIFECYCLE + "await",
            // At the start of the server and in the background part of a reload.
            "app.l2nx.highfive.config.ServerConfig.externalAddress",
            "app.l2nx.highfive.config.custom.DualboxCheckConfig.readWhitelist");

    private static final List<List<String>> OBJECT_WAIT_PARAMETERS =
            List.of(List.of(), List.of("long"), List.of("long", "int"));

    static final ArchRule SCHEDULED_WORK_GOES_THROUGH_THE_LOOP = noClasses()
            .that()
            .resideInAPackage(GAME_PACKAGE)
            .should()
            .dependOnClassesThat()
            .belongToAnyOf(Timer.class, TimerTask.class, Scheduled.class, Schedules.class, Async.class)
            .because("scheduled game work goes through the world loop, which meters it and reports task failures;"
                    + " a java.util.Timer thread dies silently on the first exception, and a task of Spring is a second"
                    + " writer of game state");

    private static final DescribedPredicate<JavaAccess<?>> OWN_THREADS = DescribedPredicate.or(List.of(
            constructorOf(Thread.class),
            anyMethod(Thread.class, "ofPlatform"),
            anyMethod(Thread.class, "ofVirtual"),
            anyMethod(Thread.class, "startVirtualThread"),
            anyMethodOf(Executors.class),
            constructorOf(ExecutorService.class),
            DescribedPredicate.describe(
                    "CompletableFuture.*Async(..)",
                    access -> access.getTargetOwner().isEquivalentTo(CompletableFuture.class)
                            && access.getTarget().getName().endsWith("Async")),
            anyMethod(ForkJoinPool.class, "commonPool"),
            anyMethod(ForkJoinTask.class, "fork"),
            anyMethodStartingWith(Arrays.class, "parallel"),
            // Its last argument may make the stream parallel.
            anyMethodOf(StreamSupport.class),
            anyMethod(Collection.class, "parallelStream"),
            anyMethod(BaseStream.class, "parallel")));

    static final ArchRule NO_THREADS_OR_EXECUTORS = noClasses()
            .that()
            .resideInAPackage(GAME_PACKAGE)
            .should()
            .beAssignableTo(Thread.class)
            .orShould()
            .accessTargetWhere(outside(MAY_RUN_THREADS).and(OWN_THREADS))
            .allowEmptyShould(true)
            .because("the world loop is the only thread of game code: any other thread is a second writer of game"
                    + " state; work without game state goes to BackgroundTasks");

    static final ArchRule NO_EXECUTOR_FIELDS = noFields()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage(GAME_PACKAGE)
            .and()
            .doNotHaveFullName(GS_LINK + "sender")
            .and()
            .doNotHaveFullName(PATH_SEARCH + "threads")
            .should()
            .haveRawType(assignableTo(ExecutorService.class))
            .allowEmptyShould(true)
            .because("an executor held by game code runs game work off the world loop");

    private static final DescribedPredicate<JavaAccess<?>> BLOCKING_CALLS = DescribedPredicate.or(List.of(
            anyMethod(Thread.class, "sleep"),
            anyMethod(TimeUnit.class, "sleep"),
            anyMethod(Thread.class, "join"),
            objectWait(),
            anyMethodStartingWith(LockSupport.class, "park"),
            anyMethodStartingWith(Condition.class, "await"),
            anyMethod(CountDownLatch.class, "await"),
            anyMethod(CyclicBarrier.class, "await"),
            anyMethod(BlockingQueue.class, "take"),
            anyMethod(BlockingQueue.class, "put"),
            anyMethod(ExecutorService.class, "awaitTermination"),
            anyMethod(Process.class, "waitFor"),
            anyMethodStartingWith(Semaphore.class, "acquire"),
            anyMethod(Future.class, "get"),
            anyMethod(CompletableFuture.class, "join"),
            anyMethod(ForkJoinTask.class, "join"),
            anyMethodStartingWith(ForkJoinTask.class, "invoke"),
            anyMethodStartingWith(ForkJoinPool.class, "invoke"),
            networkCall()));

    static final ArchRule NO_BLOCKING_CALLS = noClasses()
            .that()
            .resideInAPackage(GAME_PACKAGE)
            .should()
            .accessTargetWhere(outside(MAY_BLOCK).and(BLOCKING_CALLS))
            .allowEmptyShould(true)
            .because("game code runs on the world loop, so a call that blocks its thread freezes the whole world;"
                    + " a wait becomes a loop timer that runs the next step");

    private ScheduledWorkRules() {}

    /** A lambda counts with the method it is written in. */
    private static DescribedPredicate<JavaAccess<?>> outside(Set<String> methods) {
        return DescribedPredicate.describe(
                "outside of " + methods,
                access -> !methods.contains(access.getOriginOwner().getName() + "."
                        + access.getOrigin().getName()));
    }

    private static DescribedPredicate<JavaAccess<?>> networkCall() {
        return DescribedPredicate.or(List.of(
                // An address written in digits is no lookup: InetAddress.ofLiteral.
                anyMethod(InetAddress.class, "getByName"),
                anyMethod(InetAddress.class, "getAllByName"),
                anyMethod(InetAddress.class, "getLocalHost"),
                anyMethod(InetAddress.class, "getHostName"),
                anyMethod(InetAddress.class, "getCanonicalHostName"),
                anyMethod(InetAddress.class, "isReachable"),
                anyMethodStartingWith(URL.class, "open"),
                constructorOf(Socket.class),
                anyMethod(Socket.class, "connect"),
                anyMethod(HttpClient.class, "send")));
    }

    private static DescribedPredicate<JavaAccess<?>> constructorOf(Class<?> type) {
        return DescribedPredicate.describe(
                "new " + type.getSimpleName() + "(..)",
                access -> access.getTargetOwner().isAssignableTo(type)
                        && access.getTarget().getName().equals(JavaConstructor.CONSTRUCTOR_NAME));
    }

    private static DescribedPredicate<JavaAccess<?>> anyMethod(Class<?> owner, String name) {
        return DescribedPredicate.describe(
                owner.getSimpleName() + "." + name + "(..)",
                access -> access.getTargetOwner().isAssignableTo(owner)
                        && access.getTarget().getName().equals(name));
    }

    private static DescribedPredicate<JavaAccess<?>> anyMethodOf(Class<?> owner) {
        return DescribedPredicate.describe(
                owner.getSimpleName() + ".*(..)",
                access -> access.getTargetOwner().isEquivalentTo(owner));
    }

    private static DescribedPredicate<JavaAccess<?>> anyMethodStartingWith(Class<?> owner, String prefix) {
        return DescribedPredicate.describe(
                owner.getSimpleName() + "." + prefix + "*(..)",
                access -> access.getTargetOwner().isAssignableTo(owner)
                        && access.getTarget().getName().startsWith(prefix));
    }

    // Object.wait is final, so a call to wait(), wait(long) or wait(long, int) on any type is the monitor wait.
    private static DescribedPredicate<JavaAccess<?>> objectWait() {
        return DescribedPredicate.describe(
                "Object.wait(..)",
                access -> access instanceof JavaMethodCall call
                        && call.getName().equals("wait")
                        && OBJECT_WAIT_PARAMETERS.contains(call.getTarget().getRawParameterTypes().stream()
                                .map(JavaClass::getName)
                                .toList()));
    }
}
