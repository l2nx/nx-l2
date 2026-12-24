/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network;

import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SecondaryAuthData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.network.holders.ClientHardwareInfoHolder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import app.l2nx.highfive.session.SessionKey;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.network.channel.Connections;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Legacy facade of one game connection. The session drain, the login link and every sending thread reach it, so the
 * fields they share are volatile.
 *
 * @author KenM
 */
@Slf4j
public class GameClient {

    private static final Logger ACCOUNTING_LOG = LoggerFactory.getLogger("accounting");

    private final GameConnection connection;

    @Getter
    private final FloodProtectors floodProtectors = new FloodProtectors(this);

    private final RateLimitedLog packetReports = RateLimitedLog.everyTenSeconds();

    @Getter
    private final String ip;

    @Getter
    private volatile String accountName;

    // Null until the login server accepts the session.
    @Getter
    private volatile UUID accountId;

    @Getter
    @Setter
    private volatile SessionKey sessionId;

    @Getter
    @Setter
    private volatile Player player;

    @Getter
    private volatile SecondaryPasswordAuth secondaryAuth;

    @Getter
    private volatile ClientHardwareInfoHolder hardwareInfo;

    /** The key of punishments by hardware; {@code null} while neither the client nor its account named one. */
    @Getter
    private volatile String macAddress;

    /** Whether the hardware came from this client itself, on this connection. */
    @Getter
    private volatile boolean hardwareReported;

    private volatile List<CharacterSummary> charSlotMapping;

    @Getter
    @Setter
    private volatile boolean detached = false;

    @Getter
    private volatile boolean authedGG;

    @Getter
    private volatile int[][] trace;

    /** The one its player reads, the server's default while there is no player. */
    public String language() {
        final Player reader = player;
        final String chosen = (reader == null) ? null : reader.getLang();
        return (chosen != null) && languages().contains(chosen) ? chosen : MultilingualSupportConfig.MULTILANG_DEFAULT;
    }

    /** Those the server allows for the protocol of this client. */
    public List<String> languages() {
        return MultilingualSupportConfig.MULTILANG_ALLOWED.getOrDefault(
                connection.adapter().id(), List.of());
    }

    public GameClient(GameConnection connection) {
        this.connection = connection;
        ip = Connections.remoteIp(connection.channel());
        ACCOUNTING_LOG.trace("Client connected: {}", ip);
    }

    public static GameClient of(Session session) {
        return session.attachment(GameClient.class);
    }

    /** Only the first report counts: a second one would slip out of a punishment by the first. */
    public void reportHardware(ClientHardwareInfoHolder reported) {
        if (!hardwareReported) {
            rememberHardware(reported);
            hardwareReported = true;
        }
    }

    /** What the client reported on an earlier connection of its account. */
    public void rememberHardware(ClientHardwareInfoHolder ofTheAccount) {
        hardwareInfo = ofTheAccount;
        macAddress = ofTheAccount.getMacAddress();
    }

    public boolean isPunishedByHardware(PunishmentType type) {
        return (macAddress != null)
                && PunishmentManager.getInstance().hasPunishment(macAddress, PunishmentAffect.HWID, type);
    }

    /** The hardware another client on the same route reported: it counts for the limits, but nobody is punished for it. */
    public void assumeHardwareInfo(ClientHardwareInfoHolder ofTheRoute) {
        hardwareInfo = ofTheRoute;
    }

    public GameConnection connection() {
        return connection;
    }

    public Session session() {
        return connection.session();
    }

    public ClientPort port() {
        return connection.session().port();
    }

    /**
     * Runs once from the session drain; a detached client's character stays in the world until the owner's next
     * selection ({@link #load}) saves it.
     */
    public void onDisconnection() {
        ACCOUNTING_LOG.trace("Client disconnected: {}", this);
        LoginService.getInstance().cancelRequests(this);
        LoginService.getInstance().logout(this);
        if (player == null || !WorldPartition.loop().inLoop()) {
            Disconnection.of(this).onDisconnection();
        } else if (!player.isInOfflineMode()) {
            // Until its turn it stands there without a client. A new login of the account may have taken it out by
            // then.
            MassWork.run(Kind.PLAYER, () -> Disconnection.of(this).onDisconnection());
        }
    }

    public void closeNow() {
        // A pending close-on-write closes after its last frame; closing now would drop that message.
        if (connection.outbound().isClosing()) {
            return;
        }
        connection.outbound().closeBehind(GameClientAdapter.handoff());
    }

    public void disconnect() {
        closeNow();
    }

    public void close(ServerPacket packet) {
        if (packet == null) {
            closeNow();
            return;
        }
        port().legacyAndClose(packet);
    }

    public SessionState getConnectionState() {
        return connection.session().state();
    }

    public void authenticated() {
        connection.session().setState(SessionState.AUTHED);
    }

    public int getProtocolVersion() {
        return connection.protocolVersion();
    }

    public boolean isProtocolOk() {
        return connection.adapter() != null;
    }

    public void setGameGuardOk(boolean value) {
        authedGG = value;
    }

    public void setAccountName(String accountName) {
        this.accountName = accountName;
    }

    public void setAccountId(UUID accountId) {
        this.accountId = accountId;
        if (SecondaryAuthData.getInstance().isEnabled()) {
            secondaryAuth = new SecondaryPasswordAuth(this);
        }
    }

    public void sendPacket(ServerPacket packet) {
        if (packet == null) {
            log.warn("Null packet sent to {}", this, new IllegalArgumentException("packet"));
            return;
        }
        port().legacy(packet);
    }

    /**
     * Holds the session until the deletion time is written, so the list shown after the answer and the next command
     * see it.
     *
     * @param answered on the world loop, the deletion answer:
     *         <li>-1: Error: No char was found for such charslot, the time was not written, etc...
     *         <li>0: character is not member of any clan, proceed with deletion
     *         <li>1: character is member of a clan, but not clan leader
     *         <li>2: character is clan leader
     *         <li>3: character is loaded, such as an offline trader of the account, and stays
     */
    public void markToDeleteChar(int characterSlot, Consumer<Byte> answered) {
        final CharacterSummary character = selection(characterSlot, "delete");
        if (character == null) {
            answered.accept((byte) -1);
            return;
        }
        final int objectId = character.objectId();
        // A character in memory, such as an offline trader of the account, would save its row over the mark.
        if (OfflineRows.isLoaded(objectId)) {
            log.info("Character {} of {} is not deleted: it is loaded", objectId, this);
            answered.accept((byte) 3);
            return;
        }
        final byte clanAnswer = clanAnswer(objectId, character.clanId());
        if (clanAnswer != 0) {
            answered.accept(clanAnswer);
            return;
        }

        final Instant deleteAt = ClockBridge.wallClock().instant().plus(Duration.ofDays(PlayerConfig.DELETE_DAYS));
        session().hold();
        PlayerPersistenceManager.getInstance().updateDeleteTime(objectId, deleteAt, written -> {
            // Released before the answer: the list it shows holds the session again.
            session().release();
            if (!written) {
                answered.accept((byte) -1);
                return;
            }
            if (PlayerConfig.DELETE_DAYS == 0) {
                // Due at once: a deletion the mail refuses is retried when the character list is shown next.
                deleteCharByObjId(objectId);
            }
            ACCOUNTING_LOG.info("Delete, {}, {}", objectId, this);
            answered.accept((byte) 0);
        });
    }

    // The clan of a character that is not loaded is in its selection row; the clan in memory tells whether it still is.
    private static byte clanAnswer(int objectId, int clanId) {
        final Clan clan = (clanId == 0) ? null : ClanTable.getInstance().getClan(clanId);
        if ((clan == null) || !clan.isMember(objectId)) {
            return 0;
        }
        return (byte) ((clan.getLeaderId() == objectId) ? 2 : 1);
    }

    /**
     * Holds the session until the deletion time is cleared, like {@link #markToDeleteChar}.
     */
    public void restore(int characterSlot, Runnable done) {
        final CharacterSummary character = selection(characterSlot, "restore");
        if (character == null) {
            done.run();
            return;
        }
        final int objectId = character.objectId();
        // The protocol has no restore failure: the list shown next still counts the character down to deletion.
        if (OfflineRows.isLoaded(objectId)) {
            log.info("Character {} of {} is not restored: it is loaded", objectId, this);
            done.run();
            return;
        }

        session().hold();
        PlayerPersistenceManager.getInstance().updateDeleteTime(objectId, null, written -> {
            session().release();
            if (written) {
                ACCOUNTING_LOG.info("Restore, {}, {}", objectId, this);
            }
            done.run();
        });
    }

    public static void deleteCharByObjId(int objectId) {
        if (objectId < 0) {
            return;
        }

        PlayerPersistenceManager.getInstance().deleteCharacter(objectId, deleted -> {
            if (deleted) {
                CharInfoTable.getInstance().removeName(objectId);
            }
        });
    }

    public void setCharSelection(List<CharacterSummary> characters) {
        charSlotMapping = characters;
    }

    public CharacterSummary getCharSelection(int slot) {
        final List<CharacterSummary> slots = charSlotMapping;
        return ((slots == null) || (slot < 0) || (slot >= slots.size())) ? null : slots.get(slot);
    }

    private CharacterSummary selection(int characterSlot, String action) {
        final CharacterSummary character = getCharSelection(characterSlot);
        if ((character == null) && mayReport(action)) {
            log.warn("{} tried to {} the character in slot {}, but the slot is empty", this, action, characterSlot);
        }
        return character;
    }

    public void setClientTracert(int[][] tracert) {
        trace = tracert;
    }

    @Override
    public String toString() {
        try {
            final String ip = getIp();
            final SessionState state = getConnectionState();
            switch (state) {
                case CLOSING:
                case DISCONNECTED: {
                    if (accountName != null) {
                        return "[Account: " + accountName + " - IP: " + (ip == null ? "disconnected" : ip) + "]";
                    }

                    return "[IP: " + (ip == null ? "disconnected" : ip) + "]";
                }
                case CONNECTED: {
                    return "[IP: " + (ip == null ? "disconnected" : ip) + "]";
                }
                case AUTHED: {
                    if (player != null) {
                        // The player's toString, since logging calls this from any thread and its getters are checked.
                        return "[Character: " + player + " - Account: " + accountName + " - IP: "
                                + (ip == null ? "disconnected" : ip) + "]";
                    }
                    return "[Account: " + accountName + " - IP: " + (ip == null ? "disconnected" : ip) + "]";
                }
                default: {
                    throw new IllegalStateException("Missing state on switch.");
                }
            }
        } catch (NullPointerException e) {
            return "[Character read failed due to disconnect]";
        }
    }

    /** @param kind of packet; each has a limit of its own */
    public boolean mayReport(String kind) {
        return packetReports.tryAcquire(kind);
    }
}
