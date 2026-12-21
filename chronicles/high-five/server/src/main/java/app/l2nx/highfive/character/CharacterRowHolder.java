/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

/**
 * A world manager whose memory holds rows naming characters. A deleted character's rows leave that memory before its
 * handle is released: its next save would write rows the deletion removed, and the handle may name another character
 * later.
 */
public interface CharacterRowHolder {
    void forgetCharacter(int handle);
}
