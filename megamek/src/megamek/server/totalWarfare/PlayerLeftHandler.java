/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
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
package megamek.server.totalWarfare;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Vector;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.annotation.Nullable;
import megamek.client.bot.AIType;
import megamek.client.bot.BotClient;
import megamek.client.bot.BotFactory;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.client.bot.princess.BehaviorSettingsFactory;
import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.Report;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.enums.PlayerLeftChoice;
import megamek.common.net.packets.Packet;
import megamek.common.units.Entity;
import megamek.logging.MMLogger;
import megamek.server.Server;

/**
 * Decides what happens to the force of a player who left mid-game. The Game Master is asked, or the server admin when
 * there is no Game Master; with neither, the force waits as before and whoever becomes Game Master or logs in as admin
 * later is asked. The choices are a bot in the player's place, a teammate taking the force at the end of the round,
 * every unit destroyed where it stands, or waiting. A player who comes back before a choice takes the force back.
 *
 * <p>Every check logs under {@code [PlayerLeft]}, on the allowed branches as well as the refused ones.</p>
 */
class PlayerLeftHandler extends AbstractTWRuleHandler {
    private static final MMLogger LOGGER = MMLogger.create(PlayerLeftHandler.class);

    /** Report: "&lt;teammate&gt; takes command of the force of &lt;player&gt;." */
    static final int REPORT_TAKES_COMMAND = 7310;

    /** What this handler needs from the server; replaced in tests. */
    interface ServerLink {
        /**
         * @return {@code true} when the connection is logged in as the server admin
         */
        boolean isAdmin(int connId);

        void sendServerChat(String message);

        void sendServerChat(int connId, String message);

        /**
         * Starts a bot inside the server that connects under the player's name and so takes over their force.
         *
         * @return {@code true} when the bot connected
         */
        boolean connectBot(AIType aiType, BehaviorSettings behavior, Player player);

        /**
         * @return the link to the running {@link Server}
         */
        static ServerLink live() {
            return new LiveServerLink();
        }
    }

    /**
     * Players who left with a force that is still undecided or waiting, by player id. Concurrent: an admin login is
     * handled on the network thread, the rest on the game thread.
     */
    private final Set<Integer> undecided = ConcurrentHashMap.newKeySet();

    /** Forces to hand over at the end of the round: the id of the player who left, to the teammate's id. */
    private final Map<Integer, Integer> pendingHandovers = new ConcurrentHashMap<>();

    private final ServerLink server;

    PlayerLeftHandler(TWGameManager gameManager, ServerLink server) {
        super(gameManager);
        this.server = server;
    }

    /**
     * A player became a ghost mid-game. Asks the Game Master, or the server admin, what happens to their force.
     */
    void playerLeft(Player player) {
        if (!hasForce(player)) {
            LOGGER.debug("[PlayerLeft] {} left with no units in play; nothing to ask", player.getName());
            return;
        }
        undecided.add(player.getId());
        List<Player> deciders = decisionMakers();
        if (deciders.isEmpty()) {
            LOGGER.info("[PlayerLeft] {} left; no Game Master or server admin is connected, so the force waits",
                  player.getName());
            server.sendServerChat(Messages.getString("PlayerLeft.leftNobodyToAsk", player.getName()));
            return;
        }
        LOGGER.info("[PlayerLeft] {} left; asking {}", player.getName(), names(deciders));
        server.sendServerChat(Messages.getString("PlayerLeft.left", player.getName()));
        for (Player decider : deciders) {
            sendPrompt(decider.getId(), player);
        }
    }

    /**
     * Someone just became Game Master or logged in as the server admin: asks them about every force still waiting,
     * when they are the ones to decide (an admin is not asked while a Game Master is connected).
     */
    void newDecisionMaker(int connId) {
        if (undecided.isEmpty()) {
            LOGGER.debug("[PlayerLeft] Connection {} can decide now, but no force is waiting", connId);
            return;
        }
        boolean isAsked = false;
        for (Player decider : decisionMakers()) {
            if (decider.getId() == connId) {
                isAsked = true;
                break;
            }
        }
        if (!isAsked) {
            LOGGER.debug("[PlayerLeft] Connection {} is not the one to ask (a Game Master decides)", connId);
            return;
        }
        int asked = 0;
        for (Player player : waitingPlayers()) {
            sendPrompt(connId, player);
            asked++;
        }
        LOGGER.info("[PlayerLeft] Asked connection {} about {} waiting force(s)", connId, asked);
    }

    /**
     * The Game Master or admin asked to decide about a player again, from File > Server Admin.
     */
    void promptRequested(int connId, int playerId) {
        if (!canDecide(connId)) {
            server.sendServerChat(connId, Messages.getString("PlayerLeft.notAllowed"));
            return;
        }
        Player player = getGame().getPlayer(playerId);
        if (!isGoneWithForce(player)) {
            LOGGER.info("[PlayerLeft] Connection {} asked about player {}, who is not a player who left with a force",
                  connId, playerId);
            server.sendServerChat(connId, Messages.getString("PlayerLeft.notGone"));
            return;
        }
        undecided.add(playerId);
        LOGGER.info("[PlayerLeft] Asking connection {} again about {}", connId, player.getName());
        sendPrompt(connId, player);
    }

    /**
     * A player who left came back (or a bot took their place under their name). Closes any open question and cancels a
     * handover that has not happened yet.
     */
    void playerReturned(Player player) {
        boolean wasUndecided = undecided.remove(player.getId());
        Integer teammateId = pendingHandovers.remove(player.getId());
        if (teammateId != null) {
            LOGGER.info("[PlayerLeft] {} came back before the end of the round; the handover is cancelled",
                  player.getName());
            server.sendServerChat(Messages.getString("PlayerLeft.handoverCancelled", player.getName()));
        } else if (wasUndecided) {
            LOGGER.info("[PlayerLeft] {} came back and takes their force back", player.getName());
            server.sendServerChat(Messages.getString("PlayerLeft.returned", player.getName()));
        }
        if (wasUndecided || (teammateId != null)) {
            closeQuestion(player);
        }
    }

    /**
     * The Game Master's or admin's answer.
     */
    void decide(int connId, int playerId, @Nullable String choiceName, int teammateId, @Nullable String botType,
          @Nullable String behaviorName) {
        if (!canDecide(connId)) {
            server.sendServerChat(connId, Messages.getString("PlayerLeft.notAllowed"));
            return;
        }
        Player player = getGame().getPlayer(playerId);
        if ((player == null) || !player.isGhost()) {
            LOGGER.info("[PlayerLeft] Answer from connection {} about player {} refused: that player is not gone",
                  connId, playerId);
            server.sendServerChat(connId, Messages.getString("PlayerLeft.notGone"));
            gameManager.send(connId, new Packet(PacketCommand.PLAYER_LEFT_CLOSED, playerId));
            return;
        }
        PlayerLeftChoice choice = PlayerLeftChoice.fromName(choiceName);
        if (choice == null) {
            LOGGER.warn("[PlayerLeft] Answer from connection {} about {} refused: unknown choice {}", connId,
                  player.getName(), choiceName);
            return;
        }
        String deciderName = getGame().getPlayer(connId).getName();
        switch (choice) {
            case WAIT -> waitFor(connId, player);
            case REPLACE_WITH_BOT -> replaceWithBot(connId, deciderName, player, botType, behaviorName);
            case GIVE_TO_TEAMMATE -> giveToTeammate(connId, deciderName, player, teammateId);
            case KILL_IN_PLACE -> killInPlace(deciderName, player);
        }
    }

    /**
     * End phase: hands every force given to a teammate this round to that teammate.
     *
     * @return the reports for the hand-overs, empty when there were none
     */
    Vector<Report> resolveHandovers() {
        Vector<Report> reports = new Vector<>();
        if (pendingHandovers.isEmpty()) {
            return reports;
        }
        List<String> done = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (Map.Entry<Integer, Integer> handover : pendingHandovers.entrySet()) {
            Player player = getGame().getPlayer(handover.getKey());
            Player teammate = getGame().getPlayer(handover.getValue());
            boolean isStillGone = (player != null) && player.isGhost();
            if (!isStillGone || !isEligibleTeammate(player, teammate)) {
                skipped.add(handover.getKey() + " to " + handover.getValue());
                continue;
            }
            moveInitialCounts(player, teammate);
            gameManager.transferAllEntitiesOwnedBy(player, teammate);
            Report report = new Report(REPORT_TAKES_COMMAND, Report.PUBLIC);
            report.add(teammate.getName());
            report.add(player.getName());
            reports.add(report);
            done.add(player.getName() + " to " + teammate.getName());
        }
        pendingHandovers.clear();
        LOGGER.info("[PlayerLeft] End of round hand-overs done: {}; skipped (player back, or teammate gone): {}",
              done, skipped);
        return reports;
    }

    /**
     * @return the ids of the players who left whose force is still undecided or waiting
     */
    Set<Integer> undecidedPlayerIds() {
        return Set.copyOf(undecided);
    }

    /**
     * @return the hand-overs waiting for the end of the round: the id of the player who left, to the teammate's id
     */
    Map<Integer, Integer> pendingHandovers() {
        return Map.copyOf(pendingHandovers);
    }

    private void waitFor(int connId, Player player) {
        undecided.add(player.getId());
        LOGGER.info("[PlayerLeft] Connection {} chose to wait for {}", connId, player.getName());
        server.sendServerChat(connId, Messages.getString("PlayerLeft.waiting", player.getName()));
    }

    private void replaceWithBot(int connId, String deciderName, Player player, @Nullable String botType,
          @Nullable String behaviorName) {
        AIType aiType = AIType.fromString(botType);
        if (aiType == null) {
            LOGGER.info("[PlayerLeft] Unknown bot type {}; using Princess", botType);
            aiType = AIType.PRINCESS;
        }
        BehaviorSettings behavior = (behaviorName == null)
              ? null
              : BehaviorSettingsFactory.getInstance().getBehavior(behaviorName);
        if (behavior == null) {
            LOGGER.info("[PlayerLeft] Unknown bot behavior {}; using DEFAULT", behaviorName);
            behavior = BehaviorSettingsFactory.getInstance().DEFAULT_BEHAVIOR;
        }
        // settled before the bot connects: its connection under the player's name counts as the player coming back
        undecided.remove(player.getId());
        pendingHandovers.remove(player.getId());
        closeQuestion(player);
        if (!server.connectBot(aiType, behavior, player)) {
            undecided.add(player.getId());
            LOGGER.warn("[PlayerLeft] The {} bot for {} could not connect; the force waits", aiType, player.getName());
            server.sendServerChat(connId, Messages.getString("PlayerLeft.botFailed", player.getName()));
            return;
        }
        LOGGER.info("[PlayerLeft] {} replaced {} with {} ({})", deciderName, player.getName(), aiType,
              behavior.getDescription());
        server.sendServerChat(Messages.getString("PlayerLeft.replaced", deciderName, player.getName(),
              Messages.getString("PlayerLeft.bot." + aiType.name()), behavior.getDescription()));
    }

    private void giveToTeammate(int connId, String deciderName, Player player, int teammateId) {
        Player teammate = getGame().getPlayer(teammateId);
        if (!isEligibleTeammate(player, teammate)) {
            LOGGER.info("[PlayerLeft] {} cannot take {}'s force: not a connected human teammate",
                  (teammate == null) ? ("player " + teammateId) : teammate.getName(), player.getName());
            server.sendServerChat(connId, Messages.getString("PlayerLeft.badTeammate", player.getName()));
            return;
        }
        undecided.remove(player.getId());
        pendingHandovers.put(player.getId(), teammateId);
        closeQuestion(player);
        LOGGER.info("[PlayerLeft] {} gave {}'s force to {}; it changes hands at the end of the round", deciderName,
              player.getName(), teammate.getName());
        server.sendServerChat(Messages.getString("PlayerLeft.given", deciderName, player.getName(),
              teammate.getName()));
    }

    private void killInPlace(String deciderName, Player player) {
        undecided.remove(player.getId());
        pendingHandovers.remove(player.getId());
        closeQuestion(player);
        List<Entity> force = forceOf(player);
        String reason = Messages.getString("PlayerLeft.killReason");
        for (Entity entity : force) {
            gameManager.destroyEntity(entity, reason, false, false);
            // a unit that held the current turn would otherwise keep it and stall the game
            gameManager.settleTurnsAfterGamemasterAct(entity);
        }
        LOGGER.info("[PlayerLeft] {} destroyed {}'s force in place: {} unit(s)", deciderName, player.getName(),
              force.size());
        server.sendServerChat(Messages.getString("PlayerLeft.killed", deciderName, player.getName(), force.size()));
    }

    private void sendPrompt(int connId, Player player) {
        List<Integer> teammates = teammatesOf(player);
        int[] teammateIds = new int[teammates.size()];
        for (int index = 0; index < teammateIds.length; index++) {
            teammateIds[index] = teammates.get(index);
        }
        String[] behaviorNames = BehaviorSettingsFactory.getInstance().getBehaviorNames();
        LOGGER.debug("[PlayerLeft] Asking connection {} about {}; {} teammate(s) can take the force", connId,
              player.getName(), teammateIds.length);
        gameManager.send(connId, new Packet(PacketCommand.PLAYER_LEFT_PROMPT, player.getId(), teammateIds,
              behaviorNames));
    }

    private void closeQuestion(Player player) {
        gameManager.send(new Packet(PacketCommand.PLAYER_LEFT_CLOSED, player.getId()));
    }

    /**
     * @return the connected Game Masters, or the connected server admins when there is no Game Master
     */
    private List<Player> decisionMakers() {
        List<Player> gameMasters = new ArrayList<>();
        List<Player> admins = new ArrayList<>();
        for (Player candidate : getGame().getPlayersList()) {
            if (candidate.isGhost() || candidate.isBot()) {
                continue;
            }
            if (candidate.isGameMaster()) {
                gameMasters.add(candidate);
            } else if (server.isAdmin(candidate.getId())) {
                admins.add(candidate);
            }
        }
        return gameMasters.isEmpty() ? admins : gameMasters;
    }

    private boolean canDecide(int connId) {
        Player sender = getGame().getPlayer(connId);
        if ((sender == null) || sender.isGhost()) {
            LOGGER.info("[PlayerLeft] Connection {} refused: no connected player", connId);
            return false;
        }
        if (sender.isGameMaster()) {
            LOGGER.debug("[PlayerLeft] {} may decide: Game Master", sender.getName());
            return true;
        }
        if (server.isAdmin(connId)) {
            LOGGER.debug("[PlayerLeft] {} may decide: server admin", sender.getName());
            return true;
        }
        LOGGER.info("[PlayerLeft] {} refused: neither the Game Master nor the server admin", sender.getName());
        return false;
    }

    private List<Player> waitingPlayers() {
        List<Player> waiting = new ArrayList<>();
        for (Integer playerId : List.copyOf(undecided)) {
            Player player = getGame().getPlayer(playerId);
            if (isGoneWithForce(player)) {
                waiting.add(player);
            } else {
                undecided.remove(playerId);
            }
        }
        return waiting;
    }

    /**
     * @return {@code true} when the player left (is a ghost) and still has units in play
     */
    private boolean isGoneWithForce(@Nullable Player player) {
        if ((player == null) || !player.isGhost()) {
            return false;
        }
        return hasForce(player);
    }

    private boolean hasForce(Player player) {
        return !forceOf(player).isEmpty();
    }

    /**
     * @return the player's units that are still in the game, deployed or not
     */
    private List<Entity> forceOf(Player player) {
        List<Entity> force = new ArrayList<>();
        for (Entity entity : getGame().getEntitiesVector()) {
            if ((entity.getOwnerId() == player.getId()) && !entity.isDestroyed() && !entity.isDoomed()) {
                force.add(entity);
            }
        }
        return force;
    }

    /**
     * @return the ids of the connected human players on the same team who could take the player's force
     */
    List<Integer> teammatesOf(Player player) {
        List<Integer> teammates = new ArrayList<>();
        for (Player candidate : getGame().getPlayersList()) {
            if (isEligibleTeammate(player, candidate)) {
                teammates.add(candidate.getId());
            }
        }
        return teammates;
    }

    private static boolean isEligibleTeammate(Player player, @Nullable Player candidate) {
        if ((candidate == null) || (candidate.getId() == player.getId())) {
            return false;
        }
        boolean isConnectedHuman = !candidate.isGhost() && !candidate.isBot() && !candidate.isObserver();
        boolean isOnARealTeam = (player.getTeam() != Player.TEAM_NONE)
              && (player.getTeam() != Player.TEAM_UNASSIGNED);
        return isConnectedHuman && isOnARealTeam && (candidate.getTeam() == player.getTeam());
    }

    private void moveInitialCounts(Player player, Player teammate) {
        for (Entity entity : forceOf(player)) {
            int battleValue = entity.calculateBattleValue();
            teammate.changeInitialEntityCount(1);
            teammate.changeInitialBV(battleValue);
            player.changeInitialEntityCount(-1);
            player.changeInitialBV(-battleValue);
        }
    }

    private static String names(List<Player> players) {
        List<String> names = new ArrayList<>();
        for (Player player : players) {
            names.add(player.getName());
        }
        return String.join(", ", names);
    }

    /** The {@link ServerLink} for the running {@link Server}. */
    private static final class LiveServerLink implements ServerLink {
        @Override
        public boolean isAdmin(int connId) {
            return Server.getServerInstance().isAdmin(connId);
        }

        @Override
        public void sendServerChat(String message) {
            Server.getServerInstance().sendServerChat(message);
        }

        @Override
        public void sendServerChat(int connId, String message) {
            Server.getServerInstance().sendServerChat(connId, message);
        }

        @Override
        public boolean connectBot(AIType aiType, BehaviorSettings behavior, Player player) {
            Server server = Server.getServerInstance();
            BotClient bot = BotFactory.createBot(aiType, player.getName(), server.getHost(), server.getPort());
            bot.setBehaviorSettings(behavior);
            boolean connected;
            try {
                connected = bot.connect();
            } catch (Exception exception) {
                LOGGER.error(exception, "[PlayerLeft] The bot for {} failed to connect", player.getName());
                connected = false;
            }
            if (!connected) {
                bot.die();
                return false;
            }
            bot.setLocalPlayerNumber(player.getId());
            return true;
        }
    }
}
