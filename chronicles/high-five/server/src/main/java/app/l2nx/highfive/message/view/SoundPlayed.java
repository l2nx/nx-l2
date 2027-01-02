/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;

/**
 * The client looks for the file where the kind of the sound sends it, and keeps silent when it is not there. The name alone tells the kind,
 * so whoever plays one need not know it.
 *
 * @param file the client's name of the sound: {@code ItemSound.quest_accept} out of a package, {@code BS02_A}, a file of its {@code music}
 *     folder, or {@code tutorial_voice_001a}, a voice
 */
public record SoundPlayed(String file) implements ViewEvent, CrowdEvent {
    private static final String VOICES = "tutorial_voice_";

    public static boolean isVoice(String file) {
        return file.startsWith(VOICES);
    }

    public static boolean isMusic(String file) {
        return !file.contains(".") && !isVoice(file);
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
