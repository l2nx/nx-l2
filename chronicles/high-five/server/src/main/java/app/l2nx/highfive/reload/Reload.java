/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reload;

/** Data an operator changes on a running server. */
public interface Reload<T> {
    /**
     * Reads and checks the files, off the world loop: it touches nothing the world writes.
     *
     * @throws Exception when any of it is bad; its message is shown to the game master and names the file
     */
    T read() throws Exception;

    /** On the world loop, in one pass: puts the finished data in place. When it throws, the old data is still there. */
    void swap(T data);
}
