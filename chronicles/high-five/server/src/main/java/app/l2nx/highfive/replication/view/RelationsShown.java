/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** Many answers for one viewer at once: a siege begins, and everybody is a friend or an enemy now. */
public record RelationsShown(List<RelationShown> relations) implements ViewEvent {}
