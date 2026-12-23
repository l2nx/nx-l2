/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.PlayedClasses;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Changes its class, adds a subclass and replaces one by another, again and again, and does nothing else. In each class it
 * puts down a shortcut that names the class, so what is stored for a class tells which one it was stored for.
 */
final class SubclassClient extends TownClient {
    static final String NAME = "crashclasses";
    /** In Giran, within reach of {@link #MASTER}. */
    static final String PLACE = "x = 85600, y = 146471, z = -3399";

    /** Teaches the fighters among humans and elves. */
    private static final int MASTER = 30109;

    private static final int MOST_SUBCLASSES = 3;

    private static final int PLACE_SHORTCUT = 0x3D;
    private static final int ACTION = 3;
    private static final int PAGE = 0x19;
    private static final int SYSTEM_MESSAGE = 0x62;
    private static final int SUBCLASS_ADDED = 1269;
    private static final int CLASS_CHANGED = 1270;

    private static final Pattern LINK = Pattern.compile("bypass (?:-h )?(npc_\\d+_(Subclass [\\d ]+))\"");

    private static final int PAUSE_MS = 200;
    /** The server takes one change in 2 seconds. */
    private static final int SHORTEST_REST_MS = 2_500;

    private static final int LONGEST_REST_MS = 6_000;

    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final EventLoop loop;
    private final SplittableRandom random;
    /** The state it began with and the one after each deed. */
    private final List<Told> told = new ArrayList<>();

    private PlayedClasses classes;
    private Deed deed;
    private Deque<String> path = new ArrayDeque<>();
    private String link;
    private String page;
    private boolean done;
    private long askedAt;

    SubclassClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME, null, 0);
        this.loop = loop;
        this.random = random;
    }

    /** Called on the event loop. */
    void play(PlayedClasses classes) {
        this.classes = classes;
        told.add(new Told(null, classes, System.nanoTime()));
        turnLater(PAUSE_MS);
    }

    /** Called on the event loop. */
    List<Told> told() {
        return List.copyOf(told);
    }

    /** Called on the event loop: what may be stored already although the server did not say so any more. */
    Optional<PlayedClasses> asked() {
        return deed != null && path.isEmpty() ? Optional.of(outcome()) : Optional.empty();
    }

    private void turnLater(int pauseMs) {
        // A scheduled task keeps its exception to itself.
        loop.schedule(this::turn, pauseMs, TimeUnit.MILLISECONDS).addListener(turn -> {
            if (!turn.isSuccess()) {
                failed(turn.cause());
            }
        });
    }

    private void turn() {
        if (stopped().isDone()) {
            return;
        }
        int pauseMs = PAUSE_MS;
        if (deed == null) {
            begin();
        } else if (!path.isEmpty()) {
            followNext();
        } else if (done) {
            finish();
            pauseMs = random.nextInt(SHORTEST_REST_MS, LONGEST_REST_MS);
        } else {
            assertPatience("the end of " + deed + " by " + link);
        }
        turnLater(pauseMs);
    }

    private void begin() {
        deed = next();
        path = new ArrayDeque<>(deed.path);
        page = null;
        done = false;
        askedAt = System.nanoTime();
        // The first click selects the NPC, the second one talks to it.
        clickNpc(MASTER);
        clickNpc(MASTER);
    }

    /** What happens once in a run comes first: the subclass it has room for, and the end of the cardinal. */
    private Deed next() {
        if (classes.subclasses().size() < MOST_SUBCLASSES) {
            return Deed.ADD;
        }
        if (classes.subclasses().containsValue(SubclassLaws.CARDINAL)) {
            return Deed.REPLACE;
        }
        return random.nextInt(3) == 0 ? Deed.REPLACE : Deed.CHANGE;
    }

    /** One link of those the page offers: the server refuses any other. */
    private void followNext() {
        final List<String> offered = page == null ? List.of() : offered(path.getFirst());
        if (offered.isEmpty()) {
            assertPatience("a link " + path.getFirst() + " for " + deed + ", but the page " + page);
            return;
        }
        path.removeFirst();
        page = null;
        askedAt = System.nanoTime();
        link = offered.get(random.nextInt(offered.size()));
        followScript(link);
    }

    private List<String> offered(String wanted) {
        final List<String> links = new ArrayList<>();
        final Matcher matcher = LINK.matcher(page);
        while (matcher.find()) {
            if (matcher.group(2).startsWith(wanted) && isUseful(matcher.group(2))) {
                links.add(matcher.group(1));
            }
        }
        return links;
    }

    /** To choose the class it plays changes nothing. The cardinal goes first: nobody here teaches one. */
    private boolean isUseful(String choice) {
        final Map<Integer, Integer> subclasses = classes.subclasses();
        if (choice.startsWith("Subclass 6 ") && subclasses.containsValue(SubclassLaws.CARDINAL)) {
            return subclasses.get(Integer.parseInt(choice.substring(11))) == SubclassLaws.CARDINAL;
        }
        return !choice.equals("Subclass 5 " + classes.playing());
    }

    /** What the last link leads to. */
    private PlayedClasses outcome() {
        final String[] numbers = link.substring(link.indexOf(' ') + 1).split(" ");
        return switch (deed) {
            case ADD -> classes.with(classes.subclasses().size() + 1, Integer.parseInt(numbers[1]));
            case CHANGE -> classes.playing(Integer.parseInt(numbers[1]));
            case REPLACE -> classes.with(Integer.parseInt(numbers[1]), Integer.parseInt(numbers[2]));
        };
    }

    private void finish() {
        classes = outcome();
        told.add(new Told(deed, classes, System.nanoTime()));
        deed = null;
        write(out -> out.writeByte(PLACE_SHORTCUT)
                .writeIntLE(ACTION)
                .writeIntLE(classes.classId()) // a place of its own: another class there would hide what was left
                .writeIntLE(classes.classId())
                .writeIntLE(-1) // no level
                .writeIntLE(1)); // of the character, not of its servitor
    }

    private void assertPatience(String awaited) {
        if (System.nanoTime() - askedAt > PATIENCE_NANOS) {
            throw new IllegalStateException(NAME + " did not get " + awaited + " after " + told.size() + " states");
        }
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        switch (opcode) {
            case PAGE -> {
                own.skipBytes(Integer.BYTES); // the NPC
                page = Wire.readString(own);
            }
            case SYSTEM_MESSAGE -> {
                final int message = own.readIntLE();
                done |= message == SUBCLASS_ADDED || message == CLASS_CHANGED;
            }
            default -> {}
        }
    }

    /**
     * @param deed {@code null} for the state it began with
     * @param at nanoseconds of {@link System#nanoTime()}
     */
    record Told(Deed deed, PlayedClasses classes, long at) {}

    enum Deed {
        ADD("Subclass 0", "Subclass 1", "Subclass 4 "),
        CHANGE("Subclass 0", "Subclass 2", "Subclass 5 "),
        REPLACE("Subclass 0", "Subclass 3", "Subclass 6 ", "Subclass 7 ");

        /** How the links begin that lead to it, page by page. */
        private final List<String> path;

        Deed(String... path) {
            this.path = List.of(path);
        }
    }
}
