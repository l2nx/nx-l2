/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.observation;

/**
 * @param doorId of the datapack, the same in every run, unlike the object id
 * @param standing closed and not broken; the server calls a broken door closed as well
 */
public record DoorSeen(int doorId, int objectId, boolean standing) implements Observation {}
