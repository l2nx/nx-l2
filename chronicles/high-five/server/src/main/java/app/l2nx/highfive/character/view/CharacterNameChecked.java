/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.CreateFailure;

/** @param refusal {@code null} when the name can be taken */
public record CharacterNameChecked(CreateFailure refusal) implements ViewEvent {}
