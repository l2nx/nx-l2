/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.event.DomainEvent;

/**
 * A change of the whole world that scripts live by, such as the next stage of a seed, or what has happened to one player. They hear of it with
 * {@code ScriptRegistration.happened}.
 */
public interface WorldFact extends DomainEvent {}
