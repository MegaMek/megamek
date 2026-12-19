/*
 * Copyright (C) 2022-2026 The MegaMek Team. All Rights Reserved.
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

package megamek.common.net.enums;

public enum PacketCommand {
    //region Enum Declarations
    CLOSE_CONNECTION,
    SERVER_VERSION_CHECK,
    SERVER_GREETING,
    ILLEGAL_CLIENT_VERSION,
    CLIENT_NAME,
    CLIENT_VERSIONS,
    LOCAL_PN,
    PLAYER_ADD,
    PLAYER_REMOVE,
    PLAYER_UPDATE,
    PLAYER_TEAM_CHANGE,

    /**
     * A packet replacing a Client's knowledge of all bot settings (S -> C) or updating the Server on a single bot's
     * settings (C -> S). Does not invoke any actual changes to bots.
     */
    PRINCESS_SETTINGS,

    /** A Server to Client packet instructing a Princess Client to replace its settings. */
    CHANGE_PRINCESS_SETTINGS,

    /**
     * A Princess Client reporting to the Server which players it currently considers dishonored (C -> S), or the Server
     * relaying one bot's dishonored-players list to all Clients (S -> C). Lets Clients warn a human before an action
     * that would newly dishonor them, without guessing at a remote bot's honor state.
     */
    PRINCESS_DISHONORED,

    /** A packet setting a Client's ready status (S -> C) or updating the Server on the Client's status (C -> S). */
    PLAYER_READY,

    /** A packet telling the server to pause / unpause packet handling (to interrupt a Princess-only game) */
    PAUSE,
    UNPAUSE,

    CHAT,
    ENTITY_ADD,
    ENTITY_REMOVE,
    ENTITY_MOVE,
    ENTITY_DEPLOY,
    ENTITY_DEPLOY_UNLOAD,

    /**
     * A packet informing the receiver of one or more actions of units (both directions; using different packet
     * builds).
     */
    ENTITY_ATTACK,

    ENTITY_PREPHASE,
    ENTITY_GHOST_TARGET,
    ENTITY_GTA_HEX_SELECT,

    /** A packet informing the receiver of an unspecified change to a unit. */
    ENTITY_UPDATE,

    /**
     * A packet carrying a gamemaster's damage editor edits as a {@link megamek.common.units.DamageEditSpec}, for
     * the server to apply to its own copy of the unit.
     */
    ENTITY_DAMAGE_EDIT,

    /** A packet instructing the Client to forget the unit of the given id as it is / has become invisible (SBF). */
    UNIT_INVISIBLE,

    ENTITY_MULTI_UPDATE,
    ENTITY_WORDER_UPDATE,
    ENTITY_ASSIGN,
    ENTITY_MODE_CHANGE,
    ENTITY_CHARGE_CHANGE,
    ENTITY_AMMO_CHANGE,
    ENTITY_SENSOR_CHANGE,
    ENTITY_SINKS_CHANGE,
    ENTITY_ACTIVATE_HIDDEN,
    ENTITY_DEPLOY_BRIDGE,
    ENTITY_SYSTEM_MODE_CHANGE,
    FORCE_UPDATE,
    FORCE_ADD,
    FORCE_DELETE,
    FORCE_PARENT,
    FORCE_ADD_ENTITY,
    FORCE_ASSIGN_FULL,
    ENTITY_VISIBILITY_INDICATOR,
    ADD_SMOKE_CLOUD,
    CHANGE_HEX,
    CHANGE_HEXES,
    BLDG_ADD,
    BLDG_REMOVE,
    BLDG_UPDATE,
    BLDG_COLLAPSE,
    BLDG_EXPLODE,

    /** A Server to Client packet instructing the Client to change the game's phase. */
    PHASE_CHANGE,

    /** A Server to Client packet instructing the Client to update the current player turn index. */
    TURN,

    /** A Server to Client packet instructing the Client to change the game's current round. */
    ROUND_UPDATE,

    /** A Server to Client packet instructing the Client to replace all boards with the newly sent ones. */
    SENDING_BOARD,

    SENDING_ILLUMINATED_HEXES,
    CLEAR_ILLUMINATED_HEXES,
    SENDING_ENTITIES,
    SENDING_PLAYERS,

    /** A Server to Client packet instructing the Client to update the list of player turns. */
    SENDING_TURNS,

    SENDING_REPORTS,
    SENDING_REPORTS_SPECIAL,
    SENDING_REPORTS_TACTICAL_GENIUS,

    /** A packet transmitting the entire game's accumulated reports to the Client, possibly obscured. */
    SENDING_REPORTS_ALL,

    /** A packet having an options to share with other Clients (C -> S) or implement on the receiving Client (S -> C). */
    SENDING_GAME_SETTINGS,

    SENDING_MAP_DIMENSIONS,
    SENDING_MAP_SETTINGS,
    END_OF_GAME,
    DEPLOY_MINEFIELDS,

    REVEAL_MINEFIELD,
    REMOVE_MINEFIELD,
    SENDING_MINEFIELDS,
    UPDATE_MINEFIELDS,
    UPDATE_GROUND_OBJECTS,
    REROLL_INITIATIVE,
    UNLOAD_STRANDED,
    SET_ARTILLERY_AUTO_HIT_HEXES,
    SENDING_ARTILLERY_ATTACKS,
    SENDING_FLARES,
    SERVER_CORRECT_NAME,
    SEND_SAVEGAME,
    LOAD_SAVEGAME,
    LOAD_GAME,

    /** A Server to Client packet transmitting SpecialHexDisplays for a board (filtered for visibility) */
    SENDING_SPECIAL_HEX_DISPLAY,

    /** A Client to Server packet adding a new SpecialHexDisplay */
    SPECIAL_HEX_DISPLAY_APPEND,

    /** A Client to Server packet removing a SpecialHexDisplay */
    SPECIAL_HEX_DISPLAY_DELETE,
    CUSTOM_INITIATIVE,
    FORWARD_INITIATIVE,
    SENDING_PLANETARY_CONDITIONS,
    SQUADRON_ADD,
    ENTITY_CALLED_SHOT_CHANGE,
    ENTITY_MOUNTED_FACING_CHANGE,
    SENDING_AVAILABLE_MAP_SIZES,
    ENTITY_LOAD,
    ENTITY_TOW,
    ENTITY_NOVA_NETWORK_CHANGE,
    ENTITY_VARIABLE_RANGE_MODE_CHANGE,
    ENTITY_ABANDON_ANNOUNCE,
    RESET_ROUND_DEPLOYMENT,
    SENDING_TAG_INFO,
    RESET_TAG_INFO,
    CLIENT_FEEDBACK_REQUEST,
    CFR_DOMINO_EFFECT,
    CFR_AMS_ASSIGN,
    CFR_APDS_ASSIGN,
    CFR_HIDDEN_PBS,
    CFR_TELEGUIDED_TARGET,
    CFR_TAG_TARGET,
    GAME_VICTORY_EVENT,

    /** A Server to Client packet instructing the Client to show a message (e.g. story message) to the player. */
    SCRIPTED_MESSAGE,

    /** An SBF packet instructing the Client to replace the pending actions with the sent actions (possibly none). */
    ACTIONS,

    /** A packet containing other packets to be processed in the order they are stored. */
    MULTI_PACKET,

    /** A packet adding a temporary ECM field (e.g., from EMP mines). */
    ADD_TEMPORARY_ECM_FIELD,

    /** A packet syncing all temporary ECM fields to clients (replaces existing list). */
    SYNC_TEMPORARY_ECM_FIELDS,

    /** A packet updating hex locations being cleared by saws (for board view rendering). */
    UPDATE_CUT_HEXES,

    // NOTE: Packet marshalling uses PacketCommand.ordinal() as the wire identifier
    // (see NativeSerializationMarshaller), so new commands MUST be appended here at the
    // end to keep existing ordinals stable. Never insert new constants mid-enum.

    /** A Client to Server packet carrying the hex coordinates a player is placing as fortified hexes. */
    DEPLOY_FORTIFICATIONS,

    /**
     * A Server to Client packet instructing the Client to show a transient toast notification on the board view, with a
     * severity level, message text and an optional acting unit (for its icon).
     */
    SEND_TOAST,

    /**
     * A Client to Server packet carrying a player's "reveal all artillery rounds" testing preference (a boolean). When
     * set, the server includes enemy artillery attacks in that player's artillery packet so the Rounds in the Air view
     * can show both sides. Bots never send it, so their filtered view - and their decisions - are unchanged.
     */
    CLIENT_ARTILLERY_REVEAL,

    /**
     * A Server to Client packet carrying the running vote among the players - a gamemaster request - as a
     * {@link megamek.common.voting.Poll}, sent whenever the vote is called, receives a ballot, or resolves.
     */
    GAME_MASTER_POLL,

    /**
     * A Server to Client packet carrying the current state of all player-controlled industrial elevators
     * (platform levels, call queues) so clients can render platforms and validate elevator moves.
     */
    UPDATE_INDUSTRIAL_ELEVATORS,

    /**
     * A Client to Server packet requesting that the server build the game board from the current map settings
     * during the lobby and broadcast it to all clients, so that everyone sees the battlefield that will actually
     * be played before the game starts.
     */
    LOBBY_GENERATE_BOARD,

    /**
     * A Client to Server packet connecting a tractor and an ordered list of trailers into a train in one operation.
     * Carries the tractor id and the trailer ids, ordered front to back. The server validates the whole chain and
     * applies it in full or not at all, so a rejected request leaves every unit unattached.
     */
    ENTITY_BUILD_TRAIN,

    /**
     * A Client to Server packet carrying a Game Master's edit of one or more hexes: the hexes to change and the
     * terrain they should end up holding. Sent instead of a chat command because an edit of a whole hex, across
     * several hexes, is more than a command line can carry. The server accepts it only from a Game Master, and
     * validates every hex before changing any of them.
     */
    HEX_EDIT,

    /**
     * A Client to Server packet carrying a Game Master's edit of the building in one hex: what should be standing
     * there when the edit is done. The same packet puts a building where there was none, changes the one that is
     * there and takes it away; the server works out which by looking at the hex. Accepted only from a Game Master.
     */
    BUILDING_EDIT,

    /**
     * A Client to Server packet turning one unit's automatic ejection on or off after the lobby has closed. Carries
     * only that one setting, so the server's copy of the unit keeps every piece of state the sender does not own.
     * Accepted only from the unit's owner.
     */
    ENTITY_EJECTION_SETTING_CHANGE,
    /** A player's declaration for an infantry action in a building, in the Pre-End Declarations phase. */
    INFANTRY_ACTION_DECLARATION,
    /** A unit's order to scan a hex or unit in the End Phase (Objectives series); carries a {@code ScanAction}. */
    ENTITY_SCAN_ORDER,
    /**
     * A game master's edit of the objective at a hex, at any time in the game: the hex and the marker to put there,
     * or {@code null} to remove it (Objectives series).
     */
    OBJECTIVE_EDIT,
    /**
     * A game master's marking of an enemy unit as one the mission wants scanned, or the removal of that marking:
     * the unit's id and whether it is wanted (Objectives series).
     */
    SCAN_DESIGNATION,
    /** A unit's withdrawal of the scan it ordered this turn, before the End Phase resolves it; carries its id. */
    ENTITY_SCAN_WITHDRAW,
    /**
     * A Server to Client packet carrying every team's initiative roll, as a map from player id to the roll of that
     * player's team. Team rolls decide who wins initiative but are not part of a player update, so without this a
     * client only knows each player's roll for ordering within their own team.
     */
    TEAM_INITIATIVE,
    /**
     * A Server to Client packet telling a player that someone pinged them: the sender's player id and whether the
     * ping went to everyone. The client plays its ping sound and shows who pinged it.
     */
    PLAYER_PING,
    /**
     * A Server to Client packet telling every player already in the game that someone was refused for running a
     * different version: the refused player's name (or {@code null} when their client is too old to send one), their
     * version, and the server's version. Each human client shows a dialog.
     *
     * <p>Packet commands travel as their position in this list, so new commands must always be added at the end;
     * inserting one earlier would shift the handshake commands and break the version check against older builds.</p>
     */
    PLAYER_REFUSED_DIFFERENT_VERSION,
    /**
     * A Client to Server packet asking to log in as the server admin. It carries nothing; the server answers with
     * {@link #ADMIN_CHALLENGE}, or with {@link #ADMIN_STATUS} when it has no admin login or the address is locked out.
     */
    ADMIN_CHALLENGE_REQUEST,
    /**
     * A Server to Client packet with a one-time admin login challenge: the master password key's salt (Base64), its
     * round count, and the challenge (Base64). See {@link megamek.common.net.AdminLoginProof}.
     */
    ADMIN_CHALLENGE,
    /**
     * A Client to Server packet answering {@link #ADMIN_CHALLENGE}: the answer (Base64). The master password itself
     * is never sent.
     */
    ADMIN_LOGIN,
    /**
     * A Server to Client packet telling one client whether it is the server admin now, whether the server has an admin
     * login at all (only a dedicated server does), and whether the admin password is still the default.
     */
    ADMIN_STATUS,
    /**
     * A Client to Server packet from the admin asking to change the admin password. It carries nothing; the server
     * answers with {@link #ADMIN_PASSWORD_CHANGE_CHALLENGE}, or with {@link #ADMIN_STATUS} and a chat line when the
     * sender is not the admin.
     */
    ADMIN_PASSWORD_CHANGE_REQUEST,
    /**
     * A Server to Client packet with a one-time change challenge: the current key's salt (Base64) and round count, the
     * new key's salt (Base64) and round count, and the challenge (Base64).
     */
    ADMIN_PASSWORD_CHANGE_CHALLENGE,
    /**
     * A Client to Server packet answering {@link #ADMIN_PASSWORD_CHANGE_CHALLENGE}: the new master password key sealed
     * with a key made from the current one (Base64). Neither password is sent.
     */
    ADMIN_PASSWORD_CHANGE,
    /**
     * A Client to Server packet from the Game Master or the server admin asking to be asked again what happens to a
     * player who left mid-game: the player's id. The server answers with {@link #PLAYER_LEFT_PROMPT}.
     */
    PLAYER_LEFT_PROMPT_REQUEST,
    /**
     * A Server to Client packet asking the Game Master, or the server admin when there is none, what happens to the
     * force of a player who left mid-game: the player's id, the ids of the teammates who can take the force
     * ({@code int[]}) and the names of the bot behaviors this server knows ({@code String[]}).
     */
    PLAYER_LEFT_PROMPT,
    /**
     * A Client to Server packet answering {@link #PLAYER_LEFT_PROMPT}: the player's id, the choice (the name of a
     * {@link PlayerLeftChoice}), the teammate's id (or {@link megamek.common.Player#PLAYER_NONE}), the bot type and the
     * bot behavior name (both empty when no bot was chosen).
     */
    PLAYER_LEFT_DECISION,
    /**
     * A Server to Client packet saying the question about a player who left is settled, because a choice was made or
     * the player came back: the player's id. Clients close any open prompt for that player.
     */
    PLAYER_LEFT_CLOSED,
    /**
     * A Client to Server packet asking for the scenarios the server can start, for the scenario chooser. It carries
     * nothing; the server answers with {@link #SCENARIO_LIST}.
     */
    SCENARIO_LIST_REQUEST,
    /**
     * A Server to Client packet answering {@link #SCENARIO_LIST_REQUEST}: the scenarios' paths below the server's
     * scenarios folder, their titles and their descriptions (three {@code String[]} of the same length), and whether
     * this player must give the server password to start one ({@code boolean}).
     */
    SCENARIO_LIST;
    //endregion Enum Declarations

    //region Boolean Comparison Methods

    public boolean isSendingReportsTacticalGenius() {
        return this == SENDING_REPORTS_TACTICAL_GENIUS;
    }

    public boolean isCFRDominoEffect() {
        return this == CFR_DOMINO_EFFECT;
    }

    public boolean isCFRAMSAssign() {
        return this == CFR_AMS_ASSIGN;
    }

    public boolean isCFRAPDSAssign() {
        return this == CFR_APDS_ASSIGN;
    }

    public boolean isCFRHiddenPBS() {
        return this == CFR_HIDDEN_PBS;
    }

    public boolean isCFRTeleguidedTarget() {
        return this == CFR_TELEGUIDED_TARGET;
    }

    public boolean isCFRTagTarget() {
        return this == CFR_TAG_TARGET;
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public boolean isGameVictoryEvent() {
        return this == GAME_VICTORY_EVENT;
    }

    public boolean isCFR() {
        return isCFRDominoEffect() || isCFRAMSAssign() || isCFRAPDSAssign() || isCFRHiddenPBS()
              || isCFRTeleguidedTarget() || isCFRTagTarget();
    }
    //endregion Boolean Comparison Methods
}
