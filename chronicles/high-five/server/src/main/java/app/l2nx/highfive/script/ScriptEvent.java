/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

/**
 * What an NPC lets the others around it know, see {@link ScriptEvents}. A record of the script that sends it; whoever hears it names the
 * type. It holds handles and numbers, no objects of the world: they may be gone when it is heard.
 */
public interface ScriptEvent {}
