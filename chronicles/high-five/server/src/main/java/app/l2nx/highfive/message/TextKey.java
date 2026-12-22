/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message;

/**
 * A text of the server's own, which no client has. Its words are in the language files {@code data/lang} of its bundle,
 * under its name.
 */
public interface TextKey {
    String name();

    /** The files without their language, {@code server} for {@code server_en.properties}. */
    String bundle();
}
