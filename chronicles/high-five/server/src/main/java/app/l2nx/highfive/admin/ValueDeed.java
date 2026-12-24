/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.function.Consumer;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One run of a game master's command that gives or takes values. It is always written down, whatever {@code GMAudit} says:
 * who, whom, the command, and what the receiver holds before and after it. A command that could not do its work leaves a
 * line as well.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class ValueDeed {
    private static final Logger VALUES_LOG = LoggerFactory.getLogger("gmvalues");

    // Of the command that runs now; the world loop runs one after the other.
    private static ValueDeed running;

    private final String master;
    private final String receiver;
    private final String command;
    private boolean told;

    public static void run(Player master, Player receiver, String command, Runnable work) {
        WorldPartition.assertOwner();
        final ValueDeed deed = new ValueDeed(nameOf(master), nameOf(receiver), command);
        final Holdings before = Holdings.of(receiver);
        running = deed;
        try {
            work.run();
        } catch (RuntimeException | Error e) {
            deed.tell("failed: " + e);
            throw e;
        } finally {
            running = null;
            final List<String> changes = before.changesTo(Holdings.of(receiver));
            if (!changes.isEmpty()) {
                deed.tell(String.join("; ", changes));
            } else if (!deed.told) {
                deed.tell("nothing changed");
            }
        }
    }

    public static void refused(Player master, String command) {
        new ValueDeed(nameOf(master), "-", command).tell("refused: no right to it");
    }

    /** For what the receiver's holdings do not show, such as a gift to everybody. Says nothing outside a marked command. */
    public static void add(String result) {
        WorldPartition.assertOwner();
        if (running != null) {
            running.tell(result);
        }
    }

    /** The receiver's holdings show who has the residence now, and not who has lost it. */
    public static void ownerBefore(String residence, int id, @Nullable Clan owner) {
        add(residence + " " + id + ", its owner before: "
                + (owner == null ? "none" : owner.getName() + " [" + owner.getId() + "]"));
    }

    /** For a command that is answered later: the line says so now, and the answer gets a line of its own. */
    public static Consumer<String> answerLater() {
        final ValueDeed deed = running;
        add("asked, the answer follows");
        return answer -> {
            if (deed != null) {
                deed.tell(answer);
            }
        };
    }

    private void tell(String result) {
        told = true;
        VALUES_LOG.info("{}>{}>{}>{}", master, receiver, command, result);
    }

    private static String nameOf(WorldObject object) {
        return object.getName() + " [" + object.getObjectId() + "]";
    }
}
