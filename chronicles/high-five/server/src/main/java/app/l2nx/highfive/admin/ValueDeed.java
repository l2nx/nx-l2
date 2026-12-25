/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One run of a game master's command that gives or takes values. It is always written down, whatever {@code
 * l2nx.audit.game-masters} says: who, whom, the command and what has changed, with a tab between them. One line for each
 * player the command names, and one for whatever it tells besides. A command that could not do its work leaves a line as
 * well.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class ValueDeed {
    private static final Logger VALUES_LOG = LoggerFactory.getLogger("gmvalues");

    private static final String NOBODY = "-";
    private static final String NOTHING = "nothing changed";

    // Of the command that runs now; the world loop runs one after the other.
    private static ValueDeed running;

    private final String master;
    private final String command;
    private final Map<Player, Holdings> before = new LinkedHashMap<>();
    private boolean told;
    private boolean settlesLater;

    public static void run(Player master, String command, Runnable work) {
        WorldPartition.assertOwner();
        final ValueDeed deed = new ValueDeed(nameOf(master), command.replace('\t', ' '));
        running = deed;
        try {
            work.run();
        } catch (RuntimeException | Error e) {
            deed.tell(NOBODY, "failed: " + e);
            throw e;
        } finally {
            running = null;
            if (deed.settlesLater) {
                WorldPartition.loop().execute(deed::compare);
            } else {
                deed.compare();
            }
        }
    }

    /** Whoever is named and has not changed is told of only when there is nothing else to tell. */
    private void compare() {
        before.forEach((player, held) -> {
            final List<String> changes = held.changesTo(Holdings.of(player));
            if (!changes.isEmpty()) {
                tell(
                        nameOf(player),
                        (settlesLater ? "compared a pass later, with all that happened by then: " : "")
                                + String.join("; ", changes));
            }
        });
        if (!told) {
            if (before.isEmpty()) {
                tell(NOBODY, NOTHING);
            }
            before.keySet().forEach(player -> tell(nameOf(player), NOTHING));
        }
    }

    /**
     * Said by the command where it changes a player, before it does: what they hold then is compared with what they hold
     * when the command is over. Says nothing outside a marked command.
     */
    public static void changes(Player player) {
        WorldPartition.assertOwner();
        if (running != null) {
            running.before.computeIfAbsent(player, Holdings::of);
        }
    }

    public static void refused(Player master, String command) {
        new ValueDeed(nameOf(master), command.replace('\t', ' ')).tell(NOBODY, "refused: no right to it");
    }

    /** For what no single player holds, such as a gift to everybody. Says nothing outside a marked command. */
    public static void add(String result) {
        WorldPartition.assertOwner();
        if (running != null) {
            running.tell(NOBODY, result);
        }
    }

    /**
     * For a command whose work the next pass does: the comparison waits for it. Not for any other, or a second command of the
     * same pass would be counted to the first.
     */
    public static void settlesLater() {
        WorldPartition.assertOwner();
        if (running != null) {
            running.settlesLater = true;
        }
    }

    /** What the new owner holds does not show who has lost it. */
    public static void ownerBefore(String residence, int id, @Nullable Clan owner) {
        add(residence + " " + id + ", its owner before: "
                + (owner == null ? "none" : owner.getName() + " [" + owner.getId() + "]"));
    }

    /** For a command that is answered later: the line says so now, and the answer gets a line of its own. */
    public static Consumer<String> answerLater() {
        final ValueDeed deed = running;
        add("asked, a line with the answer follows if it is done");
        return answer -> {
            if (deed != null) {
                deed.tell(NOBODY, answer);
            }
        };
    }

    private void tell(String receiver, String result) {
        told = true;
        VALUES_LOG.info("{}\t{}\t{}\t{}", master, receiver, command, result);
    }

    private static String nameOf(WorldObject object) {
        return object.getName() + " [" + object.getObjectId() + "]";
    }
}
