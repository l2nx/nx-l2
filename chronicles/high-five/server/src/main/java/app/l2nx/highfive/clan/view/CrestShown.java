/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.clan.enums.CrestType;

/**
 * @param clanHandle as the client has named the clan
 * @param picture {@code null} when there is no such crest any more
 */
public record CrestShown(CrestType type, int crestId, int clanHandle, byte[] picture) implements ViewEvent {}
