/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message;

import lombok.Builder;

/** Typed message parameters: the adapter decides how its client renders each kind. */
public sealed interface MessageParam {
    record Text(String value) implements MessageParam {}

    /** Shown as a number; how wide it is on the wire is up to the adapter. */
    record Numeric(long value) implements MessageParam {}

    record PlayerName(String name) implements MessageParam {}

    record NpcTemplate(int templateId) implements MessageParam {}

    record ItemTemplate(int templateId) implements MessageParam {}

    @Builder(toBuilder = true)
    record Skill(int id, int level) implements MessageParam {}

    /** A castle, fortress, clan hall or territory, by its residence id. */
    record Residence(int id) implements MessageParam {}

    record Instance(int templateId) implements MessageParam {}

    /** The client names the area the place lies in. */
    @Builder(toBuilder = true)
    record Place(int x, int y, int z) implements MessageParam {}

    /** An element by its id: fire 0, water 1, wind 2, earth 3, holy 4, dark 5. */
    record Element(int id) implements MessageParam {}

    /** A name of the server's own in the language of the reader; only within a text of the server. */
    record OwnText(TextKey key) implements MessageParam {}

    /** A string of the client's own interface, by its id. */
    record ClientString(int id) implements MessageParam {}
}
