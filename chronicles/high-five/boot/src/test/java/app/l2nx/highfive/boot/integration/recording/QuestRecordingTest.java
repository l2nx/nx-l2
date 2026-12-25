/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.ServerExit;
import app.l2nx.boot.integration.BootSmokeTest;
import app.l2nx.highfive.WorldLoader;
import app.l2nx.highfive.boot.integration.recording.QuestRecorder.QuestRecord;
import app.l2nx.highfive.config.GeoSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.gracia.GraciaSeeds;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.network.LoginWarmUp;
import app.l2nx.highfive.network.protocol.text.TextFiles;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.period.ServerPeriods;
import app.l2nx.highfive.script.ScriptLoader;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.highfive.script.ServerValues;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.TestSocketUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * A tool, not a check: {@code ./gradlew :chronicles:high-five:boot:recordQuests} writes the quest answers to
 * {@code build/quest-records}. {@code -Pquest.names=<regex>} picks quests, {@code -Pquest.plans=<folder>} replays
 * the cases of an older run.
 */
@Tag("quest-record")
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
            "l2nx.gslink.secret=quest-recording-integration-test-secret",
            "spring.grpc.client.channel.login.target=static://127.0.0.1:1"
        })
class QuestRecordingTest extends BootSmokeTest {
    private static final Path RECORDS = Path.of(System.getProperty("quest.records", "quest-records"));
    private static final String SUMMARY = "summary.txt";
    private static final String PLAN = ".json";
    private static final String QUESTS = System.getProperty("quest.names", ".*");
    // The plans of an older run, to play the same cases again.
    private static final String PLANS = System.getProperty("quest.plans");
    private static final Pattern ITEM_MOVED = Pattern.compile("(?:item \\d+|adena) [+-]\\d");
    private static final JsonMapper JSON = JsonMapper.builder().build();
    // More than the recorder allows a quest: only a script that never returns gets here.
    private static final long QUEST_TIMEOUT_MINUTES = 65;

    @MockitoBean
    ServerExit serverExit;

    @Autowired
    Scripts scripts;

    @Autowired
    MeterRegistry meters;

    @Test
    void record_shouldWriteTheAnswersOfEveryQuest() throws Exception {
        clearRecords();
        final long start = System.nanoTime();
        final QuestRecorder recorder = new QuestRecorder(Path.of(System.getProperty("quest.sources")), scripts, meters);
        final List<String> withoutCase = new ArrayList<>();
        final List<String> notes = new ArrayList<>();
        final List<String> notReached = new ArrayList<>();
        final List<String> broken = new ArrayList<>();
        long cases = 0;
        long events = 0;
        long eventsNotReached = 0;
        final List<Quest> quests = onWorldLoop(recorder::start).stream()
                .filter(quest -> quest.getName().matches(QUESTS))
                .toList();
        for (Quest quest : quests) {
            final String name = quest.getName();
            final QuestPlan plan;
            final QuestRecord recorded;
            try {
                plan = PLANS == null
                        ? onWorldLoop(() -> recorder.plan(quest))
                        : JSON.readValue(Path.of(PLANS).resolve(name + PLAN).toFile(), QuestPlan.class);
                JSON.writeValue(RECORDS.resolve(name + PLAN).toFile(), plan);
                recorded = onWorldLoop(() -> recorder.record(quest, plan));
            } catch (ExecutionException e) {
                // One broken quest must not cost the records of the others; the test still fails at the end.
                broken.add(name + ": " + e.getCause() + " at " + e.getCause().getStackTrace()[0]);
                continue;
            } catch (TimeoutException e) {
                System.err.println("The script of " + name + " never returns, the world loop is lost");
                Runtime.getRuntime().halt(1);
                throw e;
            } catch (JacksonException e) {
                broken.add(name + ": its plan cannot be read, " + e.getOriginalMessage());
                continue;
            }
            if (recorded.lines().isEmpty()) {
                withoutCase.add(name);
            }
            if (recorder.hidesParty(quest)) {
                broken.add(name + ": its script names a party in a way QuestSources does not know");
            }
            if (recorder.shouldMoveItems(quest, plan)
                    && recorded.lines().stream()
                            .noneMatch(line -> ITEM_MOVED.matcher(line).find())) {
                broken.add(name + ": no case gives or takes an item, though the quest does");
            }
            recorded.notes().forEach(note -> notes.add(name + ": " + note));
            if (!recorded.notReached().isEmpty()) {
                notReached.add(name + ": " + String.join(", ", recorded.notReached()));
            }
            cases += recorded.lines().size();
            events += plan.events().size();
            eventsNotReached += recorded.notReached().size();
            Files.write(RECORDS.resolve(name + ".txt"), recorded.lines());
        }
        final Set<String> asked = quests.stream().map(Quest::getName).collect(Collectors.toCollection(TreeSet::new));
        // A quest the old version had and this one does not load.
        asked.addAll(namesIn(PLANS, PLAN));
        final Set<String> missing = new TreeSet<>(asked);
        missing.removeAll(namesIn(RECORDS.toString(), ".txt"));

        final List<String> summary = new ArrayList<>();
        summary.add("quests: " + asked.size() + ", recorded: " + (asked.size() - missing.size()));
        summary.add("cases: " + cases);
        summary.add("links and timers in the sources: " + events + ", not reached: " + eventsNotReached);
        summary.add("time: " + Duration.ofNanos(System.nanoTime() - start).toSeconds() + " s");
        addSection(summary, "quests not recorded", broken);
        addSection(summary, "quests without a case", withoutCase);
        addSection(summary, "exceptions and cases cut short", notes);
        addSection(summary, "links and timers not reached", notReached);
        Files.write(RECORDS.resolve(SUMMARY), summary);
        assertThat(cases).isPositive();
        assertThat(broken).as("quests not recorded").isEmpty();
        assertThat(missing).as("quests asked for and without a record").isEmpty();
    }

    /** Of the quests asked for. */
    private static List<String> namesIn(String folder, String suffix) throws IOException {
        if (folder == null) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(Path.of(folder))) {
            return files.map(file -> file.getFileName().toString())
                    .filter(file -> file.endsWith(suffix))
                    .map(file -> file.substring(0, file.length() - suffix.length()))
                    .filter(name -> name.matches(QUESTS))
                    .toList();
        }
    }

    private static void addSection(List<String> summary, String title, List<String> lines) {
        summary.add(title + ": " + lines.size());
        lines.forEach(line -> summary.add("  " + line));
    }

    // A quest that no longer exists must not leave its old record behind.
    private static void clearRecords() throws IOException {
        Files.createDirectories(RECORDS);
        try (Stream<Path> old = Files.list(RECORDS)) {
            for (Path file : old.toList()) {
                Files.delete(file);
            }
        }
    }

    // As startup work, which the watchdog does not hold to the length of a pass.
    private static <T> T onWorldLoop(Supplier<T> work) throws Exception {
        final CompletableFuture<T> done = new CompletableFuture<>();
        final boolean accepted = WorldPartition.loop().offerStartup(_ -> {
            try {
                done.complete(work.get());
            } catch (RuntimeException | Error e) {
                done.completeExceptionally(e);
            }
        });
        assertThat(accepted).as("the world loop runs").isTrue();
        return done.get(QUEST_TIMEOUT_MINUTES, TimeUnit.MINUTES);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FreePort {
        @Bean
        @Primary
        WorldLoader portChoosingWorldLoader(
                ServerExit serverExit,
                MeterRegistry meterRegistry,
                ScriptLoader scripts,
                ServerValues serverValues,
                ServerPeriods serverPeriods,
                GraciaSeeds graciaSeeds,
                SeedOfInfinity seedOfInfinity,
                TextFiles texts,
                LoginWarmUp loginWarmUp,
                GeoSettings geoSettings) {
            return new WorldLoader(
                    serverExit,
                    meterRegistry,
                    scripts,
                    serverValues,
                    serverPeriods,
                    graciaSeeds,
                    seedOfInfinity,
                    texts,
                    loginWarmUp,
                    geoSettings) {
                @Override
                public void load() {
                    super.load();
                    // The port opens after the world loads; 7777 may be taken by another server on this machine.
                    ServerConfig.PORT_GAME = TestSocketUtils.findAvailableTcpPort();
                }
            };
        }
    }
}
