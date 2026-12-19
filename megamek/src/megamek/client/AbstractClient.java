/*
 * Copyright (C) 2024-2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version,
 * as published by the Free Software Foundation.
 *
 * MegaMek is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty
 * of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 *
 * NOTICE: The MegaMek organization is a non-profit group of volunteers
 * creating free software for the BattleTech community.
 *
 * MechWarrior, BattleMech, `Mech and AeroTech are registered trademarks
 * of The Topps Company, Inc. All Rights Reserved.
 *
 * Catalyst Game Labs and the Catalyst Game Labs logo are trademarks of
 * InMediaRes Productions, LLC.
 *
 * MechWarrior Copyright Microsoft Corporation. MegaMek was created under
 * Microsoft's "Game Content Usage Rules"
 * <https://www.xbox.com/en-US/developers/rules> and it is not endorsed by or
 * affiliated with Microsoft.
 */

package megamek.client;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Vector;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.SwingUtilities;

import jakarta.annotation.Nullable;
import megamek.MMConstants;
import megamek.SuiteConstants;
import megamek.Version;
import megamek.client.generator.RandomUnitGenerator;
import megamek.client.ui.Base64Image;
import megamek.client.ui.Messages;
import megamek.client.ui.util.RefusedConnectionNotifier;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.enums.GamePhase;
import megamek.common.event.GameScriptedMessageEvent;
import megamek.common.event.GameToastEvent;
import megamek.common.event.player.GamePlayerChangeEvent;
import megamek.common.event.player.GamePlayerChatEvent;
import megamek.common.event.player.GamePlayerDisconnectedEvent;
import megamek.common.event.player.GamePlayerPingEvent;
import megamek.common.force.Force;
import megamek.common.game.GameLog;
import megamek.common.game.InGameObject;
import megamek.common.loaders.MekFileParser;
import megamek.common.loaders.MekSummaryCache;
import megamek.common.net.AdminLoginProof;
import megamek.common.net.ScenarioListPacket;
import megamek.common.net.connections.AbstractConnection;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.enums.PlayerLeftChoice;
import megamek.common.net.events.DisconnectedEvent;
import megamek.common.net.events.PacketReceivedEvent;
import megamek.common.net.factories.ConnectionFactory;
import megamek.common.net.listeners.ConnectionListener;
import megamek.common.net.packets.InvalidPacketDataException;
import megamek.common.net.packets.Packet;
import megamek.common.preference.PreferenceManager;
import megamek.common.units.Entity;
import megamek.common.units.UnitNameTracker;
import megamek.logging.MMLogger;

/**
 * AbstractClient that handles basic client features.
 */
public abstract class AbstractClient implements IClient {
    private static final MMLogger logger = MMLogger.create(AbstractClient.class);

    /** {@code /admin} followed by the master password; it is handled here and never sent as chat. */
    private static final Pattern ADMIN_COMMAND = Pattern.compile("^\\s*/admin(?:\\s+(.*))?$",
          Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    /** The master password typed for a login under way, kept only until the server's challenge arrives. */
    private char[] pendingAdminPassword;
    private volatile boolean admin;
    private volatile boolean serverHasAdminLogin;
    private volatile boolean serverUsesDefaultAdminPassword;
    /** The current and new admin passwords typed for a change under way, kept only until the challenge arrives. */
    private char[] pendingCurrentPassword;
    private char[] pendingNewPassword;
    private final List<Runnable> adminStatusListeners = new CopyOnWriteArrayList<>();
    private final List<PlayerLeftListener> playerLeftListeners = new CopyOnWriteArrayList<>();

    /**
     * Hears the server ask this client (as Game Master or server admin) what happens to the force of a player who left
     * mid-game, and hears that question being settled.
     */
    public interface PlayerLeftListener {
        /**
         * @param playerId      the player who left
         * @param teammateIds   the connected human teammates who could take the force
         * @param behaviorNames the bot behaviors the server knows
         */
        void askedAboutPlayerLeft(int playerId, int[] teammateIds, String[] behaviorNames);

        /**
         * @param playerId the player whose question is settled: a choice was made or they came back
         */
        void playerLeftQuestionClosed(int playerId);
    }
    /** Waits for the server's scenario list; set by {@link #requestServerScenarios}, used once. */
    private volatile @Nullable Consumer<ScenarioListPacket.Contents> pendingScenarioList;

    // Server connection information
    protected AbstractConnection connection;
    protected Thread connThread;

    protected String name;
    protected boolean connected = false;
    protected boolean disconnectFlag = false;
    protected boolean awaitingSave = false;
    /** One-shot listener for the asynchronous local save; see {@link #setSaveCompletionCallback(Consumer)}. */
    private Consumer<File> saveCompletionCallback;
    protected final String host;
    protected final int port;
    private ConnectionHandler packetUpdate;
    private final Vector<CloseClientListener> closeClientListeners = new Vector<>();

    /** The ID of the local player (the player connected through this client) */
    protected int localPlayerNumber = -1;

    protected GameLog log;
    public String phaseReport;
    public String roundReport;

    protected final UnitNameTracker unitNameTracker = new UnitNameTracker();

    /**
     * The bots controlled by the local player; maps a bot's name String to a bot's client.
     */
    protected Map<String, AbstractClient> bots = new TreeMap<>(String::compareTo);

    // Image cache for storing unit icons in as base64 with the unit ID as key
    protected Map<Integer, String> iconCache = new HashMap<>();

    /**
     * Construct a client which will try to connect. If the connection fails, it will alert the player, free resources
     * and hide the frame.
     *
     * @param name the player name for this client
     * @param host the hostname
     * @param port the host port
     */
    public AbstractClient(String name, String host, int port) {
        this.name = name;
        this.host = host;
        this.port = port;
    }

    @Override
    public int getLocalPlayerNumber() {
        return localPlayerNumber;
    }

    @Override
    public void setLocalPlayerNumber(int localPlayerNumber) {
        this.localPlayerNumber = localPlayerNumber;
    }

    protected void updateConnection() {
        if (connection != null && !connection.isClosed()) {
            connection.update();
        }
    }

    /** Attempt to connect to the specified host */
    @Override
    public boolean connect() {
        connection = ConnectionFactory.getInstance().createClientConnection(host, port, 1);
        boolean result = connection.open();
        if (result) {
            connection.addConnectionListener(connectionListener);
            packetUpdate = new ConnectionHandler();
            connThread = new Thread(packetUpdate, "Client Connection, Player " + name);
            connThread.start();
        }
        return result;
    }

    public boolean isConnected() {
        return connected;
    }

    /** Shuts down threads and sockets */
    @Override
    public synchronized void die() {
        if (connected) {
            // Stop listening for in coming packets, this should be done before
            // sending the close connection command
            packetUpdate.signalStop();
            connThread.interrupt();
            send(new Packet(PacketCommand.CLOSE_CONNECTION));
            flushConn();
        }
        connected = false;

        if (connection != null) {
            connection.close();
        }

        for (int i = 0; i < closeClientListeners.size(); i++) {
            closeClientListeners.elementAt(i).clientClosed();
        }

        if (log != null) {
            try {
                log.appendRaw("</BODY></HTML>");
                log.close();
            } catch (Exception ex) {
                logger.error(ex, "Failed to close the client game log file.");
            }
        }

        logger.info("{} client shutdown complete.", getName());
    }

    /** The client has become disconnected from the server */
    protected void disconnected() {
        if (!disconnectFlag) {
            disconnectFlag = true;
            if (connected) {
                die();
            }

            if (!host.equals(MMConstants.LOCALHOST)) {
                getGame().fireGameEvent(new GamePlayerDisconnectedEvent(this, getLocalPlayer()));
            }
        }
    }

    protected void initGameLog() {
        log = new GameLog(PreferenceManager.getClientPreferences().getGameLogFilename());
        log.appendRaw("<HTML><HEAD><LINK rel=\"stylesheet\" type=\"text/css\" href=\"megamek-gamelog.css\"></HEAD><BODY>");
    }

    /**
     * Called to determine whether the game log should be kept. Default implementation delegates to
     * {@link PreferenceManager#getClientPreferences()}.
     *
     * @return True/False if the game log is to be kept.
     */
    protected boolean keepGameLog() {
        return PreferenceManager.getClientPreferences().keepGameLog();
    }

    /**
     * give the initiative to the next player on the team.
     */
    public void sendNextPlayer() {
        send(new Packet(PacketCommand.FORWARD_INITIATIVE));
    }

    /**
     * Sends the info associated with the local player.
     */
    public void sendPlayerInfo() {
        sendPlayerInfo(getGame().getPlayer(localPlayerNumber));
    }

    /**
     * Sends the info associated with a player, usually the local game's local player but sometimes the modified version
     * of that player.
     * @param player Player instance regarding which to send the update.
     */
    public void sendPlayerInfo(Player player) {
        send(new Packet(PacketCommand.PLAYER_UPDATE, player));
    }

    @Override
    public void sendChat(String message) {
        if (startsAdminLogin(message)) {
            return;
        }
        send(new Packet(PacketCommand.CHAT, message));
        flushConn();
    }

    /**
     * Broadcast a general chat message from the local player
     *
     * @param connId  Connection ID
     * @param message Message to send
     */
    public void sendServerChat(int connId, String message) {
        if (startsAdminLogin(message)) {
            return;
        }
        send(new Packet(PacketCommand.CHAT, message, connId));
        flushConn();
    }

    /**
     * @return {@code true} if the chat line is an admin login ({@code /admin ...}), which holds the master password; chat
     *       boxes leave such lines out of their history
     */
    public static boolean isAdminLogin(@Nullable String message) {
        return (message != null) && ADMIN_COMMAND.matcher(message).matches();
    }

    /**
     * Catches {@code /admin <master password>} before it is sent: the password must never cross the network, so it is
     * kept here and used to answer the server's login challenge instead (see {@link AdminLoginProof}).
     *
     * @return {@code true} if the message was an admin login and must not be sent as chat
     */
    private boolean startsAdminLogin(String message) {
        Matcher matcher = ADMIN_COMMAND.matcher(message);
        if (!matcher.matches()) {
            return false;
        }
        String password = (matcher.group(1) == null) ? "" : matcher.group(1).trim();
        if (password.isEmpty()) {
            showLocalMessage(Messages.getString("AdminLogin.usage"));
        } else {
            requestAdminLogin(password.toCharArray());
        }
        return true;
    }

    /**
     * Starts logging in as the server admin. The password is kept only until the server's challenge arrives and is
     * never sent; the result arrives as an {@link PacketCommand#ADMIN_STATUS} packet and a chat line.
     *
     * @param masterPassword the master password; this client keeps its own copy and clears it after use
     */
    public synchronized void requestAdminLogin(char[] masterPassword) {
        clearPendingAdminPassword();
        pendingAdminPassword = masterPassword.clone();
        send(new Packet(PacketCommand.ADMIN_CHALLENGE_REQUEST));
        flushConn();
    }

    /**
     * Changes the server admin password; this client must be the admin. Neither password is sent: the new password's
     * key travels sealed with a key made from the current one (see {@link AdminLoginProof#changeSealKey}). The result
     * arrives as an {@link PacketCommand#ADMIN_STATUS} packet and a chat line.
     *
     * @param currentPassword the current admin password; this client keeps its own copy and clears it
     * @param newPassword     the new admin password; this client keeps its own copy and clears it
     */
    public synchronized void requestAdminPasswordChange(char[] currentPassword, char[] newPassword) {
        clearPendingAdminChange();
        pendingCurrentPassword = currentPassword.clone();
        pendingNewPassword = newPassword.clone();
        send(new Packet(PacketCommand.ADMIN_PASSWORD_CHANGE_REQUEST));
        flushConn();
    }

    /**
     * @return {@code true} if the server said the admin password is still the default, so anyone who knows it can
     *       take control
     */
    public boolean serverUsesDefaultAdminPassword() {
        return serverUsesDefaultAdminPassword;
    }

    /**
     * @return {@code true} if this client logged in as the server admin
     */
    public boolean isAdmin() {
        return admin;
    }

    /**
     * @return {@code true} if the server said it has an admin login (only a dedicated server does)
     */
    public boolean serverHasAdminLogin() {
        return serverHasAdminLogin;
    }

    /**
     * @param listener called (on the network thread) whenever the server reports this client's admin status
     */
    public void addAdminStatusListener(Runnable listener) {
        adminStatusListeners.add(listener);
    }

    public void removeAdminStatusListener(Runnable listener) {
        adminStatusListeners.remove(listener);
    }

    /**
     * @param listener called (on the network thread) when the server asks about a player who left, or settles it
     */
    public void addPlayerLeftListener(PlayerLeftListener listener) {
        playerLeftListeners.add(listener);
    }

    public void removePlayerLeftListener(PlayerLeftListener listener) {
        playerLeftListeners.remove(listener);
    }

    /**
     * Asks the server to ask this client again what happens to the force of a player who left. Only the Game Master
     * or the server admin gets an answer.
     *
     * @param playerId the player who left
     */
    public void requestPlayerLeftPrompt(int playerId) {
        send(new Packet(PacketCommand.PLAYER_LEFT_PROMPT_REQUEST, playerId));
    }

    /**
     * Answers the server's question about the force of a player who left.
     *
     * @param playerId     the player who left
     * @param choice       what happens to the force
     * @param teammateId   the teammate who takes the force, or {@link Player#PLAYER_NONE}
     * @param botType      the bot type's name, or empty when no bot was chosen
     * @param behaviorName the bot behavior's name, or empty when no bot was chosen
     */
    public void sendPlayerLeftDecision(int playerId, PlayerLeftChoice choice, int teammateId, String botType,
          String behaviorName) {
        send(new Packet(PacketCommand.PLAYER_LEFT_DECISION, playerId, choice.name(), teammateId, botType,
              behaviorName));
    }

    private void receivePlayerLeftPrompt(Packet packet) throws InvalidPacketDataException {
        int playerId = packet.getIntValue(0);
        int[] teammateIds = (packet.getObject(1) instanceof int[] ids) ? ids : new int[0];
        String[] behaviorNames = (packet.getObject(2) instanceof String[] names) ? names : new String[0];
        for (PlayerLeftListener listener : playerLeftListeners) {
            listener.askedAboutPlayerLeft(playerId, teammateIds, behaviorNames);
        }
    }

    private void receivePlayerLeftClosed(Packet packet) throws InvalidPacketDataException {
        int playerId = packet.getIntValue(0);
        for (PlayerLeftListener listener : playerLeftListeners) {
            listener.playerLeftQuestionClosed(playerId);
        }
    }

    /**
     * Asks the server for the scenarios it can start, for the scenario chooser. A later request replaces an earlier
     * one that has had no answer yet.
     *
     * @param onReply called once (on the network thread) with the server's answer
     */
    public void requestServerScenarios(Consumer<ScenarioListPacket.Contents> onReply) {
        pendingScenarioList = onReply;
        send(new Packet(PacketCommand.SCENARIO_LIST_REQUEST));
    }

    private void receiveScenarioList(Packet packet) throws InvalidPacketDataException {
        Consumer<ScenarioListPacket.Contents> onReply = pendingScenarioList;
        pendingScenarioList = null;
        ScenarioListPacket.Contents contents = ScenarioListPacket.read(packet);
        logger.debug("[ScenarioList] the server offers {} scenarios", contents.scenarios().size());
        if (onReply != null) {
            onReply.accept(contents);
        }
    }

    private synchronized void answerAdminChallenge(Packet packet) throws InvalidPacketDataException {
        char[] password = pendingAdminPassword;
        pendingAdminPassword = null;
        if (password == null) {
            return;
        }
        try {
            byte[] salt = AdminLoginProof.decode(packet.getStringValue(0));
            int iterations = packet.getIntValue(1);
            byte[] challenge = AdminLoginProof.decode(packet.getStringValue(2));
            send(new Packet(PacketCommand.ADMIN_LOGIN,
                  AdminLoginProof.answerFromPassword(password, salt, iterations, challenge)));
            flushConn();
        } catch (IllegalArgumentException exception) {
            logger.warn("Refused an invalid admin login challenge from the server: {}", exception.getMessage());
        } finally {
            Arrays.fill(password, ' ');
        }
    }

    private synchronized void answerAdminChangeChallenge(Packet packet) throws InvalidPacketDataException {
        char[] currentPassword = pendingCurrentPassword;
        char[] newPassword = pendingNewPassword;
        pendingCurrentPassword = null;
        pendingNewPassword = null;
        if ((currentPassword == null) || (newPassword == null)) {
            return;
        }
        byte[] currentKey = null;
        byte[] sealKey = null;
        byte[] newKey = null;
        try {
            byte[] currentSalt = AdminLoginProof.decode(packet.getStringValue(0));
            int currentIterations = packet.getIntValue(1);
            byte[] newKeySalt = AdminLoginProof.decode(packet.getStringValue(2));
            int newIterations = packet.getIntValue(3);
            byte[] challenge = AdminLoginProof.decode(packet.getStringValue(4));
            currentKey = AdminLoginProof.deriveKey(currentPassword, currentSalt, currentIterations);
            sealKey = AdminLoginProof.changeSealKey(currentKey, challenge);
            newKey = AdminLoginProof.deriveKey(newPassword, newKeySalt, newIterations);
            send(new Packet(PacketCommand.ADMIN_PASSWORD_CHANGE, AdminLoginProof.seal(sealKey, challenge, newKey)));
            flushConn();
        } catch (IllegalArgumentException exception) {
            logger.warn("Refused an invalid admin password change challenge from the server: {}",
                  exception.getMessage());
        } finally {
            Arrays.fill(currentPassword, ' ');
            Arrays.fill(newPassword, ' ');
            clearBytes(currentKey);
            clearBytes(sealKey);
            clearBytes(newKey);
        }
    }

    private static void clearBytes(@Nullable byte[] bytes) {
        if (bytes != null) {
            Arrays.fill(bytes, (byte) 0);
        }
    }

    private void receiveAdminStatus(Packet packet) throws InvalidPacketDataException {
        admin = packet.getBooleanValue(0);
        serverHasAdminLogin = packet.getBooleanValue(1);
        serverUsesDefaultAdminPassword = packet.getBooleanValue(2);
        synchronized (this) {
            clearPendingAdminPassword();
            clearPendingAdminChange();
        }
        for (Runnable listener : adminStatusListeners) {
            listener.run();
        }
    }

    private synchronized void clearPendingAdminChange() {
        if (pendingCurrentPassword != null) {
            Arrays.fill(pendingCurrentPassword, ' ');
            pendingCurrentPassword = null;
        }
        if (pendingNewPassword != null) {
            Arrays.fill(pendingNewPassword, ' ');
            pendingNewPassword = null;
        }
    }

    private synchronized void clearPendingAdminPassword() {
        if (pendingAdminPassword != null) {
            Arrays.fill(pendingAdminPassword, ' ');
            pendingAdminPassword = null;
        }
    }

    /** Shows a line in this player's own chat only. */
    private void showLocalMessage(String message) {
        getGame().fireGameEvent(new GamePlayerChatEvent(this, null, message));
    }

    @Override
    public synchronized void sendDone(boolean done) {
        send(new Packet(PacketCommand.PLAYER_READY, done));
        flushConn();
    }

    @Override
    public void sendPause() {
        send(new Packet(PacketCommand.PAUSE));
        flushConn();
    }

    public void sendUnpause() {
        send(new Packet(PacketCommand.UNPAUSE));
        flushConn();
    }

    /**
     * Sends this player's "reveal all artillery rounds" testing preference to the server. When {@code true}, the server
     * includes enemy artillery attacks in this player's artillery packet so the Rounds in the Air view can show both
     * sides; when {@code false}, only this player's team's rounds are sent (normal double-blind behavior).
     *
     * @param revealAll Whether to reveal all in-flight artillery to this player
     */
    public void sendArtilleryRevealPreference(boolean revealAll) {
        send(new Packet(PacketCommand.CLIENT_ARTILLERY_REVEAL, revealAll));
        flushConn();
    }

    /**
     * Receives player information from the message packet.
     *
     * @param packet The packet we received.
     */
    protected void receivePlayerInfo(Packet packet) throws InvalidPacketDataException {
        int packetIndex = packet.getIntValue(0);

        Player newPlayer = (Player) packet.getObject(1);
        if (!playerExists(newPlayer.getId())) {
            getGame().addPlayer(packetIndex, newPlayer);
        } else {
            getGame().setPlayer(packetIndex, newPlayer);
        }
    }

    /**
     * Sends the packet to the server, if this client is connected. Otherwise, does nothing.
     *
     * @param packet Packet to send over the connection.
     */
    protected void send(Packet packet) {
        if (connection != null) {
            connection.send(packet);
        }
    }

    /**
     * send all buffered packets on their way this should be called after everything which causes us to wait for a
     * reply. For example "done" button presses etc. to make stuff more efficient, this should only be called after a
     * batch of packets is sent, not separately for each packet
     */
    protected void flushConn() {
        if (connection != null) {
            connection.flush();
        }
    }

    /**
     * Perform a dump of the current memory usage. This method is useful in tracking performance issues on various
     * player's systems. You can activate it by changing the "memorydumpon" setting to "true" in the clientsettings.xml
     * file.
     *
     * @param where A String indicating which part of the game is making this call.
     */
    protected void memDump(String where) {
        if (PreferenceManager.getClientPreferences().memoryDumpOn()) {
            final long total = Runtime.getRuntime().totalMemory();
            final long free = Runtime.getRuntime().freeMemory();
            final long used = total - free;
            logger.error("Memory dump {}{} : used({}) + free({}) = {}",
                  where,
                  " ".repeat(Math.max(0, 25 - where.length())),
                  used,
                  free,
                  total);
        }
    }

    @Override
    public String getName() {
        return name;
    }

    protected boolean isBot() {
        return false;
    }

    /**
     * Whether this client puts up dialogs for notices about other players, such as someone being refused for running
     * a different version. Only a person at a screen should see those, so bots never do.
     *
     * @return {@code true} if this client shows player notice dialogs, otherwise {@code false}
     *
     * @author Illiani
     * @since 0.51.01
     */
    protected boolean showsPlayerNoticeDialogs() {
        return !isBot();
    }

    @Override
    public int getPort() {
        return port;
    }

    @Override
    public String getHost() {
        return host;
    }

    protected void correctName(Packet inP) throws InvalidPacketDataException {
        setName((String) (inP.getObject(0)));
    }

    protected void setName(String newName) {
        name = newName;
    }

    /**
     * Before we officially "add" this unit to the game, check and see if this client (player) already has a unit in the
     * game with the same name. If so, add an identifier to the units name.
     *
     * @param entity The entity to check if it is duplicated.
     */
    protected synchronized void checkDuplicateNamesDuringAdd(Entity entity) {
        if (entity != null) {
            unitNameTracker.add(entity);
        }
    }

    protected void receiveUnitReplace(Packet packet) throws InvalidPacketDataException {
        List<Force> forces = packet.getForceList(1);
        forces.forEach(force -> getGame().getForces().replace(force.getId(), force));

        List<InGameObject> units = packet.getInGameObjectList(0);
        getGame().replaceUnits(units);
    }

    /**
     * Adds the specified close client listener to receive close client events. This is used by external programs
     * running megamek
     *
     * @param l the game listener.
     */
    public void addCloseClientListener(CloseClientListener l) {
        closeClientListeners.addElement(l);
    }

    /**
     * This method is the starting point that handles all received Packets. This method should only be overridden in
     * very special cases such as in Princess to call Precognition.
     *
     * @param packet The packet to handle
     */
    protected void handlePacket(Packet packet) {
        if (packet == null) {
            logger.error("Client: Received null packet!");
            return;
        }
        try {
            if (packet.command() == PacketCommand.MULTI_PACKET) {
                // TODO gather any fired events and fire them only at the end of the packets,
                // possibly only for SBF
                @SuppressWarnings("unchecked") var includedPackets = (List<Packet>) packet.getObject(0);
                for (Packet includedPacket : includedPackets) {
                    handlePacket(includedPacket);
                }
            } else {
                boolean isHandled = handleGameIndependentPacket(packet);
                isHandled |= handleGameSpecificPacket(packet);
                if (!isHandled) {
                    String message = String.format("Unknown PacketCommand of %s", packet.command().name());
                    logger.error(message);
                }
            }
        } catch (InvalidPacketDataException e) {
            logger.error("Invalid packet data:", e);
        } catch (Exception ex) {
            String message = String.format("Failed to parse Packet command of %s", packet.command());
            logger.error(ex, message);
        }
    }

    /**
     * Handles any Packets that are specific to the game type (TW, AS...). When implementing this, make sure that this
     * doesn't do duplicate actions with {@link #handleGameIndependentPacket(Packet)} - but packets may be handled in
     * both methods (all packets traverse both methods).
     * <p>
     * When making changes, do not forget to update Precognition which is a Client clone but unfortunately not a
     * subclass.
     *
     * @param packet The packet to handle
     *
     * @return True when the packet has been handled
     *
     * @throws Exception If some error occurred.
     */
    protected abstract boolean handleGameSpecificPacket(Packet packet) throws Exception;

    /**
     * Handles any Packets that are independent of the game type (TW, AS...).
     *
     * @param packet The packet to handle
     *
     * @return True when the packet has been handled
     */
    @SuppressWarnings("unchecked")
    protected boolean handleGameIndependentPacket(Packet packet) {
        try {
            switch (packet.command()) {
                case SERVER_GREETING:
                    connected = true;
                    send(new Packet(PacketCommand.CLIENT_NAME, name, isBot()));
                    break;
                case SERVER_CORRECT_NAME:
                    correctName(packet);
                    break;
                case CLOSE_CONNECTION:
                    disconnected();
                    break;
                case SERVER_VERSION_CHECK:
                    // The name rides along so that, if the server refuses us, the host can be told who it was. Servers
                    // older than 0.51.01 read only the version and ignore it.
                    send(new Packet(PacketCommand.CLIENT_VERSIONS, SuiteConstants.VERSION, getName()));
                    break;
                case ILLEGAL_CLIENT_VERSION:
                    final Version serverVersion = (Version) packet.getObject(0);
                    logger.errorDialog(Messages.getString("AbstractClient.versionRefused.title"),
                          Messages.getString("AbstractClient.versionRefused.message",
                                getHost(),
                                serverVersion,
                                SuiteConstants.VERSION));
                    disconnected();
                    break;
                case PLAYER_REFUSED_DIFFERENT_VERSION:
                    if (showsPlayerNoticeDialogs()) {
                        RefusedConnectionNotifier.showPlayerDialog(packet.getObject(0),
                              (Version) packet.getObject(1),
                              (Version) packet.getObject(2));
                    }
                    break;
                case LOCAL_PN:
                    localPlayerNumber = packet.getIntValue(0);
                    break;
                case ADMIN_CHALLENGE:
                    answerAdminChallenge(packet);
                    break;
                case ADMIN_STATUS:
                    receiveAdminStatus(packet);
                    break;
                case ADMIN_PASSWORD_CHANGE_CHALLENGE:
                    answerAdminChangeChallenge(packet);
                    break;
                case PLAYER_LEFT_PROMPT:
                    receivePlayerLeftPrompt(packet);
                    break;
                case PLAYER_LEFT_CLOSED:
                    receivePlayerLeftClosed(packet);
                    break;
                case SCENARIO_LIST:
                    receiveScenarioList(packet);
                    break;
                case PLAYER_UPDATE:
                case PLAYER_ADD:
                    receivePlayerInfo(packet);
                    break;
                case PLAYER_READY:
                    Player player = getPlayer(packet.getIntValue(0));
                    if (player != null) {
                        player.setDone(packet.getBooleanValue(1));
                        getGame().fireGameEvent(new GamePlayerChangeEvent(player, player));
                    }
                    break;
                case PLAYER_REMOVE:
                    bots.values()
                          .removeIf(bot -> {
                              try {
                                  return bot.localPlayerNumber == packet.getIntValue(0);
                              } catch (InvalidPacketDataException e) {
                                  throw new RuntimeException(e);
                              }
                          });
                    getGame().removePlayer(packet.getIntValue(0));
                    break;
                case CHAT:
                    possiblyWriteToLog((String) packet.getObject(0));
                    getGame().fireGameEvent(new GamePlayerChatEvent(this, null, (String) packet.getObject(0)));
                    break;
                case ENTITY_ADD:
                    receiveUnitReplace(packet);
                    break;
                case SENDING_BOARD:
                    getGame().receiveBoards((Map<Integer, Board>) packet.getObject(0));
                    break;
                case ROUND_UPDATE:
                    getGame().setCurrentRound(packet.getIntValue(0));
                    break;
                case PHASE_CHANGE:
                    changePhase((GamePhase) packet.getObject(0));
                    break;
                case SCRIPTED_MESSAGE:
                    getGame().fireGameEvent(new GameScriptedMessageEvent(this,
                          (String) packet.getObject(0),
                          (String) packet.getObject(1),
                          (Base64Image) packet.getObject(2)));
                    break;
                case SEND_TOAST:
                    getGame().fireGameEvent(new GameToastEvent(this,
                          (GameToastEvent.Level) packet.getObject(0),
                          (String) packet.getObject(1),
                          packet.getIntValue(2)));
                    break;
                case PLAYER_PING:
                    getGame().fireGameEvent(new GamePlayerPingEvent(this,
                          packet.getIntValue(0),
                          packet.getBooleanValue(1)));
                    break;
                default:
                    return false;
            }
            return true;
        } catch (InvalidPacketDataException e) {
            logger.error("Invalid packet data:", e);
            return false;
        }
    }

    protected void possiblyWriteToLog(String message) {
        if (keepGameLog()) {
            if (log == null) {
                initGameLog();
            }
            if (log != null) {
                log.append(message);
            }
        }
    }

    /**
     * Changes the game phase, and the displays that go along with it.
     *
     * @param phase the phase switching from.
     */
    public void changePhase(GamePhase phase) {
        getGame().receivePhase(phase);
        switch (phase) {
            case STARTING_SCENARIO:
            case EXCHANGE:
                sendDone(true);
                break;
            case DEPLOYMENT:
                // free some memory that's only needed in lounge
                MekFileParser.dispose();
                // We must do this last, as the name and unit generators can create
                // a new instance if they are running
                MekSummaryCache.dispose();
                break;
            case LOUNGE:
                iconCache.clear();
                MekSummaryCache.getInstance().addListener(RandomUnitGenerator::getInstance);
                if (MekSummaryCache.getInstance().isInitialized()) {
                    RandomUnitGenerator.getInstance();
                }
                synchronized (unitNameTracker) {
                    unitNameTracker.clear();
                }
                break;
            default:
                break;
        }
    }

    @Override
    public Map<String, AbstractClient> getBots() {
        return bots;
    }

    public void setAwaitingSave(boolean awaitingSave) {
        this.awaitingSave = awaitingSave;
    }

    public boolean isAwaitingSave() {
        return awaitingSave;
    }

    /**
     * Registers a one-shot callback to be run once a requested local save has actually landed on disk.
     *
     * <p>Saving is asynchronous in MegaMek: the request goes to the server as a chat command, the server serializes
     * the game, and the resulting file is streamed back to this client, which then writes it out. A caller that needs
     * the finished file - the bug report packager, for instance - therefore cannot simply read it after asking for
     * the save, because at that moment it does not yet exist.</p>
     *
     * <p>The callback is cleared as it fires, so it runs at most once per registration. Registering a new callback
     * replaces any previous one.</p>
     *
     * @param saveCompletionCallback invoked with the saved file, or with {@code null} if the save could not be
     *                               written; pass {@code null} to cancel a pending registration
     */
    public void setSaveCompletionCallback(@Nullable Consumer<File> saveCompletionCallback) {
        this.saveCompletionCallback = saveCompletionCallback;
    }

    /**
     * Runs and clears any registered save-completion callback. Safe to call when none is registered, and safe to call
     * more than once for a single save.
     *
     * @param savedFile the file that was written, or {@code null} if the save failed
     */
    protected void fireSaveCompleted(@Nullable File savedFile) {
        Consumer<File> callback = saveCompletionCallback;
        saveCompletionCallback = null;
        if (callback != null) {
            callback.accept(savedFile);
        }
    }

    /**
     * Custom connection Listener for AbstractClient
     *
     * @see ConnectionListener
     */
    protected ConnectionListener connectionListener = new ConnectionListener() {

        @Override
        public void disconnected(DisconnectedEvent event) {
            // ALWAYS handle events on the event dispatch thread to be effectively
            // single-threaded and avoid threading issues.
            SwingUtilities.invokeLater(AbstractClient.this::disconnected);
        }

        @Override
        public void packetReceived(final PacketReceivedEvent event) {
            // ALWAYS handle packets on the event dispatch thread to be effectively
            // single-threaded and avoid threading issues.
            SwingUtilities.invokeLater(() -> handlePacket(event.getPacket()));
        }
    };

    /**
     * Custom ConnectionHandler for use with {@link AbstractClient}.
     */
    protected class ConnectionHandler implements Runnable {

        boolean shouldStop = false;

        public void signalStop() {
            shouldStop = true;
        }

        @Override
        public void run() {
            while (!shouldStop) {
                // Write any queued packets
                flushConn();
                // Wait for new input
                updateConnection();
                if ((connection == null) || connection.isClosed()) {
                    shouldStop = true;
                }
            }
        }
    }
}
