/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jdk.jfr.Event;
import jdk.jfr.Name;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordingFile;

/** Temporary: what the JVM did in the longest pass of each wave. */
final class ColdPasses {
    @Name("l2nx.Pass")
    static final class Pass extends Event {
        int wave;
        int number;
    }

    private final Recording recording = new Recording();

    ColdPasses() {
        recording.enable(Pass.class).withThreshold(Duration.ZERO);
        recording.enable("jdk.ClassLoad").withThreshold(Duration.ZERO).withoutStackTrace();
        recording.enable("jdk.Compilation").withThreshold(Duration.ZERO).withoutStackTrace();
        recording.enable("jdk.Deoptimization").withoutStackTrace();
        recording.enable("jdk.CPUTimeSample").with("throttle", "1ms");
        recording.enable("jdk.GarbageCollection").withThreshold(Duration.ZERO);
        recording.enable("jdk.SafepointBegin").withThreshold(Duration.ZERO);
        recording.start();
    }

    private record Span(int wave, int number, Instant from, Instant to) {
        boolean has(RecordedEvent event) {
            return !event.getStartTime().isBefore(from) && !event.getStartTime().isAfter(to);
        }

        long micros() {
            return Duration.between(from, to).toNanos() / 1_000;
        }
    }

    private static final class Seen {
        int classes;
        long classMicros;
        int deoptimizations;
        int samples;
        int interpreted;
        int compilations;
        int collections;
        final Map<String, Integer> top = new HashMap<>();
        final Map<String, Integer> ways = new HashMap<>();
    }

    void print(String tag) throws IOException {
        recording.stop();
        final Path file = Files.createTempFile("cold", ".jfr");
        recording.dump(file);
        final String loop = Thread.currentThread().getName();
        final List<Span> passes = new ArrayList<>();
        final List<RecordedEvent> events = new ArrayList<>();
        try (RecordingFile recorded = new RecordingFile(file)) {
            while (recorded.hasMoreEvents()) {
                final RecordedEvent event = recorded.readEvent();
                if (event.getEventType().getName().equals("l2nx.Pass")) {
                    passes.add(new Span(event.getInt("wave"), event.getInt("number"), event.getStartTime(), event.getEndTime()));
                } else {
                    events.add(event);
                }
            }
        }
        final int waves = passes.stream().mapToInt(Span::wave).max().orElse(0);
        for (int wave = 1; wave <= waves; wave++) {
            final int of = wave;
            final List<Span> own = passes.stream()
                    .filter(pass -> pass.wave == of)
                    .sorted(Comparator.comparingLong(Span::micros).reversed())
                    .toList();
            for (Span pass : own.subList(0, Math.min(3, own.size()))) {
                System.out.println("COLD " + tag + " wave " + wave + " pass no " + pass.number + " us " + pass.micros() + describe(loop, List.of(pass), events));
            }
            System.out.println("COLD " + tag + " wave " + wave + " all " + own.size() + " passes us "
                    + own.stream().mapToLong(Span::micros).sum() + describe(loop, own, events));
        }
    }

    private static String describe(String loop, List<Span> passes, List<RecordedEvent> events) {
        final Seen seen = new Seen();
        for (RecordedEvent event : events) {
            if (passes.stream().noneMatch(pass -> pass.has(event))) {
                continue;
            }
            final String name = event.getEventType().getName();
            final var thread = name.equals("jdk.CPUTimeSample") ? event.getThread("eventThread") : event.getThread();
            final boolean own = thread != null && loop.equals(thread.getJavaName());
            switch (name) {
                case "jdk.ClassLoad" -> {
                    if (own) {
                        seen.classes++;
                        seen.classMicros += event.getDuration().toNanos() / 1_000;
                    }
                }
                case "jdk.Deoptimization" -> seen.deoptimizations += own ? 1 : 0;
                case "jdk.Compilation" -> seen.compilations++;
                case "jdk.GarbageCollection" -> seen.collections++;
                case "jdk.CPUTimeSample" -> {
                    if (own && event.getStackTrace() != null && !event.getStackTrace().getFrames().isEmpty()) {
                        seen.samples++;
                        final RecordedFrame first = event.getStackTrace().getFrames().getFirst();
                        if ("Interpreted".equals(first.getType())) {
                            seen.interpreted++;
                        }
                        // Who has asked for it: the frames of ours, from the leaf up.
                        seen.ways.merge(
                                event.getStackTrace().getFrames().stream()
                                        .map(frame -> frame.getMethod().getType().getName().replaceAll(".*\\.", "") + "." + frame.getMethod().getName())
                                        .filter(frame -> !frame.contains("OpenHash") && !frame.startsWith("0x"))
                                        .limit(14)
                                        .collect(java.util.stream.Collectors.joining(" < ")),
                                1,
                                Integer::sum);
                        seen.top.merge(first.getMethod().getType().getName().replaceAll(".*\\.", "") + "." + first.getMethod().getName(), 1, Integer::sum);
                    }
                }
                default -> {}
            }
        }
        final StringBuilder text = new StringBuilder(" | classes loaded " + seen.classes + " in us " + seen.classMicros
                + " | deoptimizations " + seen.deoptimizations + " | compilations begun " + seen.compilations
                + " | collections " + seen.collections + " | cpu samples " + seen.samples + ", interpreted " + seen.interpreted);
        seen.top.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(14)
                .forEach(entry -> text.append(" | ").append(entry.getKey()).append(' ').append(entry.getValue()));
        if (passes.size() > 3) {
            seen.ways.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .limit(30)
                    .forEach(entry -> text.append("\nCOLD   way ").append(entry.getValue()).append(": ").append(entry.getKey()));
        }
        return text.toString();
    }
}
