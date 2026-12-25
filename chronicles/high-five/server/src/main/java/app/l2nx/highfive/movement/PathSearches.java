/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Hands searches for a way to other threads and takes the answers back on the world loop, which never waits for one. A
 * thread gets two places and the terrain; doors and everything else of the world are asked about on the loop, once the
 * answer is back.
 */
@Slf4j
@RequiredArgsConstructor
public final class PathSearches {
    /** Counted here, so that beyond it nobody makes an exception for each click: the last one waits 0.26 s at most. */
    static final int MOST_WAITING = 256;

    private final Executor threads;
    private final Loop loop;

    /** Each thread has a memory of its own for its searches. */
    private final ThreadLocal<PathSearch> search = ThreadLocal.withInitial(Geo::newPathSearch);

    // World loop only, both.
    private final Deque<Request> answered = new ArrayDeque<>();
    private int waiting;

    /** What a click waits for. The request itself is what an answer is known by. */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    static final class Request {
        private final GeoPoint from;
        private final GeoPoint goal;
        private final Consumer<GeoPath> onAnswer;
        private volatile boolean givenUp;
        // Written before the message that brings it to the loop.
        private GeoPath path;
    }

    boolean hasRoom() {
        WorldPartition.assertOwner();
        return waiting < MOST_WAITING;
    }

    /**
     * @param onAnswer runs on the loop unless the request is given up, and takes away the order that waits for it; the turns
     *     lead from cell to cell
     */
    Request ask(GeoPoint from, GeoPoint goal, Consumer<GeoPath> onAnswer) {
        WorldPartition.assertOwner();
        final Request request = new Request(from, goal, onAnswer);
        waiting++;
        threads.execute(() -> run(request));
        return request;
    }

    /** Once, by whoever takes away the order that waits for it. */
    void giveUp(Request request) {
        WorldPartition.assertOwner();
        request.givenUp = true;
        waiting--;
    }

    private void run(Request request) {
        if (request.givenUp) {
            return;
        }
        request.path = find(request.from, request.goal);
        // A stopped loop takes it no more, and nobody is left to walk.
        loop.offer(_ -> takeAnswer(request));
    }

    // An Error is caught too: the order would wait for ever.
    private GeoPath find(GeoPoint from, GeoPoint goal) {
        try {
            return search.get().findPath(from.x(), from.y(), from.z(), goal.x(), goal.y(), goal.z());
        } catch (RuntimeException | Error e) {
            log.error("The search for a way from {} to {} failed", from, goal, e);
            // It may have stopped in the middle of its memory.
            search.remove();
            return GeoPath.NONE;
        }
    }

    // Messages have no bound of time in a pass, the pieces of mass work have one.
    private void takeAnswer(Request request) {
        answered.add(request);
        if (answered.size() == 1) {
            goOnAnswering();
        }
    }

    /** Before all monsters that wait for their search, and in the order the answers came. */
    private void goOnAnswering() {
        MassWork.runNext(Kind.WAY, null, this::answerNext);
    }

    private void answerNext() {
        final Request request = answered.element();
        try {
            if (!request.givenUp) {
                waiting--;
                request.onAnswer.accept(request.path);
            }
        } finally {
            answered.remove();
            if (!answered.isEmpty()) {
                goOnAnswering();
            }
        }
    }
}
