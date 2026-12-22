/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.event;

/**
 * Something that has happened in the world. Listeners run in the pass that published it, in no particular order; none of
 * them can undo it, and one that fails does not stop the others.
 */
public interface DomainEvent {}
