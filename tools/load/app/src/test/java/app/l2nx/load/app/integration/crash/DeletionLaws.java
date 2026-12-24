/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A character that is deleted goes in one commit with all that it owns, wherever that lies, and nothing of it goes before.
 * What others have sent it is on its way back by then, and what it has sent to others stays theirs to take.
 */
final class DeletionLaws {
    /** In the bag, in the warehouse and in the freight. */
    static final List<Integer> OWNED = List.of(1_876, 1_877, 1_878);
    /** Sent to the character, and not taken yet. */
    static final int GIFT = 1_879;
    /** Sent by the character, and not taken yet. */
    static final int PARCEL = 1_880;

    private static final String CHARACTERS = "game.characters";
    private static final String ITEMS = "game.items";
    private static final String MAILS = "game.mails";

    private final Set<String> names;
    /** By id: the name. */
    private final Map<String, String> doomed = new HashMap<>();

    private final Map<String, Thing> things = new HashMap<>();
    /** By id: who may take what is in the mail, {@code null} once that one is deleted. */
    private final Map<String, String> receivers = new HashMap<>();

    private int deleted;
    private String violation;

    private record Thing(int templateId, String owner, String mail) {}

    DeletionLaws(List<String> names) {
        this.names = Set.copyOf(names);
    }

    /** @return the commit without their items and mails, for the laws of all others */
    Commit accept(Commit commit) {
        final Map<String, Thing> before = Map.copyOf(things);
        final Map<String, String> receiversBefore = new HashMap<>(receivers);
        final Set<String> gone = new HashSet<>();
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change, gone)) {
                ofOthers.add(change);
            }
        }
        for (String id : gone) {
            deleted++;
            final String name = doomed.get(id);
            things.values().stream()
                    .filter(thing -> id.equals(thing.owner()))
                    .findFirst()
                    .ifPresent(left -> broken(commit, "%s is deleted and leaves %s".formatted(name, left)));
            before.values().stream()
                    .filter(thing -> thing.templateId() == GIFT && id.equals(receiversBefore.get(thing.mail())))
                    .findFirst()
                    .ifPresent(gift -> broken(commit, "%s is deleted with %s not sent back".formatted(name, gift)));
        }
        before.forEach((id, thing) -> {
            if (things.containsKey(id)) {
                return;
            }
            if (thing.templateId() == GIFT || thing.templateId() == PARCEL) {
                broken(commit, "%s is gone, and it belongs to somebody who stays".formatted(thing));
            } else if (!gone.contains(thing.owner())) {
                broken(commit, "%s is gone, and %s is not".formatted(thing, doomed.get(thing.owner())));
            }
        });
        return commit.toBuilder().changes(ofOthers).build();
    }

    /** How many of them. */
    int deleted() {
        return deleted;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private void broken(Commit commit, String law) {
        if (violation == null) {
            violation = "Commit %d (transaction %d): %s%n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            law,
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
    }

    /** @return whether it is about an item or a mail of theirs */
    private boolean apply(RowChange change, Set<String> goneCharacters) {
        final Map<String, String> row = change.columns();
        final String id = row.get("id");
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (gone && doomed.containsKey(id)) {
                    goneCharacters.add(id);
                } else if (!gone && names.contains(row.get("name"))) {
                    doomed.put(id, row.get("name"));
                }
            }
            case ITEMS -> {
                if (gone) {
                    return things.remove(id) != null;
                } else {
                    final int templateId = Integer.parseInt(row.get("item_template_id"));
                    if (OWNED.contains(templateId) || templateId == GIFT || templateId == PARCEL) {
                        things.put(id, new Thing(templateId, row.get("owner_id"), row.get("mail_id")));
                        return true;
                    }
                }
            }
            case MAILS -> {
                if (!gone && (names.contains(row.get("sender_name")) || names.contains(row.get("receiver_name")))) {
                    receivers.put(id, row.get("receiver_id"));
                }
                return receivers.containsKey(id);
            }
            default -> {}
        }
        return false;
    }
}
