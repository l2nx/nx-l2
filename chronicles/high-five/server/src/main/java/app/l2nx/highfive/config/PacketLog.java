/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import app.l2nx.highfive.config.DevelopmentSettings.Packets;
import java.util.function.Predicate;

/** Which packets go to the log: as the settings say, until a game master switches it for all kinds. */
public final class PacketLog {
    // Asked by the network threads. Null until a game master has switched it.
    private static volatile Boolean switched;

    private PacketLog() {}

    public static boolean showsClient(String packet) {
        return shows(Packets::logClient, packet);
    }

    public static boolean showsExtendedClient(String packet) {
        return shows(Packets::logExtendedClient, packet);
    }

    public static boolean showsServer(String packet) {
        return shows(Packets::logServer, packet);
    }

    public static boolean showsUnknown() {
        return isOn(Packets::logUnknown);
    }

    public static boolean isOn() {
        return isOn(Packets::logClient);
    }

    /** Until the server stops: a reload of the settings does not take it back. */
    public static void turn(boolean on) {
        switched = on;
    }

    private static boolean shows(Predicate<Packets> kind, String packet) {
        return isOn(kind) && !settings().notLogged().contains(packet);
    }

    private static boolean isOn(Predicate<Packets> kind) {
        final Boolean byTheMaster = switched;
        return byTheMaster == null ? kind.test(settings()) : byTheMaster;
    }

    private static Packets settings() {
        return GameSettings.DEVELOPMENT.get().packets();
    }
}
