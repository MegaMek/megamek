/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.commander;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import jakarta.annotation.Nullable;
import megamek.MMConstants;
import megamek.client.AbstractClient;
import megamek.client.Client;
import megamek.client.bot.princess.Princess;
import megamek.client.ui.Messages;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.client.ui.util.MegaMekController;
import megamek.client.ui.util.UIUtil;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.event.GameListenerAdapter;
import megamek.common.event.GamePhaseChangeEvent;
import megamek.common.event.entity.GameEntityChangeEvent;
import megamek.common.event.entity.GameEntityNewEvent;
import megamek.common.event.entity.GameEntityRemoveEvent;
import megamek.common.event.player.GamePlayerChatEvent;
import megamek.common.game.Game;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;

/**
 * Puts together the Commander window's real-time strategy controls for one map: who may be ordered, the selection and
 * groups, the order sender and its log, the mouse and the keys, the map layer that draws them, and the unit list. Each
 * of those is its own class; this one only connects them and keeps them in step with the game.
 */
public final class CommanderInterface {

    /** How often the map repaints while a click mark fades or an order waits on the server, in milliseconds. */
    private static final int ANIMATION_MILLIS = 40;
    private static final int LOG_ROWS = 4;

    private final Client client;
    private final BoardViewLessMinimapPanel map;
    private final CommanderSide side;
    private final UnitSelection selection = new UnitSelection();
    private final UnitGroups groups = new UnitGroups();
    private final CommanderLog log = new CommanderLog();
    private final ClusterReachability reachability = new ClusterReachability();
    private final CommanderOrderSender orders;
    private final CommanderMapInput mouse;
    private final CommanderKeyBinds keys;
    private final KeyActions keyActions;
    private final CommanderUnitList unitList;
    private final CommanderUnitList enemyList;
    private final CommanderSelectionPanel selectionPanel;
    private final JTextArea logArea = new JTextArea(LOG_ROWS, 40);
    private final JPanel logPanel = new JPanel(new BorderLayout());
    private final Timer animation;
    private final RoutePathPlanner paths;
    private final MoveAnimator walks;
    private CommanderTacticalDisplay tactical;
    private final ReadoutFocus readoutFocus;
    private Supplier<List<String>> unitReadoutLines = List::of;
    // where the map was last put in the middle of the board, to tell whether the player has moved it since
    private double centredOffsetX = Double.NaN;
    private double centredOffsetY = Double.NaN;
    private boolean centred;
    private final CommanderMapBar mapBar;
    private final CommanderFormationMenu formationMenu;
    private final CommanderCommandCard commandCard;
    private final OverlayOptions overlay = new OverlayOptions();
    private final CommanderPalette palette = new CommanderPalette();
    private final CommanderType type = new CommanderType();
    private final MeasureTool measure = new MeasureTool();
    private Supplier<Coords> hoveredHex = () -> null;
    private final TrackStore tracks;
    private final CommanderEvents events = new CommanderEvents(System::currentTimeMillis);
    private EventClassifier classifier;
    private CommanderAlertList alertList;
    private CommanderToasts toasts;
    private AlertMarkers markers;
    private volatile Integer highlightedAlertUnit;
    private volatile Runnable pauser = () -> {};
    private Integer lastAlertJumped;
    private final OrderStatus orderStatus = new OrderStatus();
    private final DisplayFilter filter = new DisplayFilter();
    private final CommanderIntent intent = new CommanderIntent();
    private final ControlMeasures measures = new ControlMeasures();
    private CommanderIntentRow intentRow;
    private CommanderSyncStrip syncStrip;
    private CommanderBehaviorDrawer behaviorDrawer;
    private OverviewInset overview;

    /** Shows or hides the behaviour drawer, read from the bot when it opens. */
    public void toggleBehaviorDrawer() {
        behaviorDrawer.refresh();
        behaviorDrawer.setVisible(!behaviorDrawer.isVisible());
        map.revalidate();
        map.repaint();
    }

    /** @return the overview inset */
    public OverviewInset getOverview() {
        return overview;
    }
    private megamek.common.OffBoardDirection homeEdge;
    private final DeviationTracker deviations = new DeviationTracker();
    private volatile List<String> whyLines = List.of();
    private final java.util.Set<String> overridesRaised = new java.util.HashSet<>();
    private EnemyThreat enemyThreat;
    private final TeamReadoutOptions teamOptions = new TeamReadoutOptions();
    // the bots this program runs, by name, so the team readout can read the plan of the one playing the side
    private volatile Supplier<Map<String, ? extends AbstractClient>> bots = Map::of;
    private volatile Supplier<List<String>> messages = List::of;
    // the team readout is read from the bot at most this often, not on every paint
    private static final long TEAM_REFRESH_MILLIS = 500;
    private List<TeamReadout.Section> teamSections = List.of();
    private Supplier<List<TeamReadout.Section>> teamSectionsNow = List::of;
    private long teamReadAt = Long.MIN_VALUE / 2;

    /**
     * @param client         the window's client
     * @param map            the map to control
     * @param isWindowActive {@code true} while the Commander window is the active window, for the keys
     */
    public CommanderInterface(Client client, BoardViewLessMinimapPanel map, BooleanSupplier isWindowActive) {
        this.client = client;
        this.map = map;
        this.side = new CommanderSide(client::getGame, client::getLocalPlayer);
        this.orders = new CommanderOrderSender(client::sendChat, client::getGame, client::getLocalPlayer, side, log,
              reachability, System::currentTimeMillis);
        this.mouse = new CommanderMapInput(map, client::getGame, side, selection, orders);
        this.keyActions = new KeyActions();
        this.keys = new CommanderKeyBinds(keyActions, isWindowActive, System::currentTimeMillis);
        // the roster in two lists: the player's side, and the enemies it can see (under double blind only those); a
        // contact known by sensors alone is drawn on the map as an unknown, and never named in the list
        this.unitList = new CommanderUnitList(client::getGame, side, selection, groups, unit -> !side.isEnemy(unit));
        this.enemyList = new CommanderUnitList(client::getGame, side, selection, groups, unit -> side.isEnemy(unit)
              && CommanderUnitList.isListedEnemy(client.getLocalPlayer(), client.getGame(), unit));
        this.selectionPanel = new CommanderSelectionPanel(selection, new SelectionSummary(
              unitId -> client.getGame().getEntity(unitId), orders::effectiveOrders));

        this.paths = new RoutePathPlanner(client::getGame, map::repaint);
        this.walks = new MoveAnimator(client::getGame, client::getLocalPlayer, System::currentTimeMillis);
        this.readoutFocus = new ReadoutFocus(client::getGame, client::getLocalPlayer);
        this.mapBar = new CommanderMapBar(overlay);
        // what the side knows of each enemy, from its own view of the game only
        this.tracks = new TrackStore(client::getGame, client::getLocalPlayer, side, this::spotterOf,
              this::isWatched, () -> TrackStore.DEFAULT_DROP_ROUNDS);
        mapBar.setDrawerOpener(this::toggleBehaviorDrawer);
        unitList.setPalette(palette);
        unitList.setStatusText(unit -> statusOf(unit).text());
        enemyList.setPalette(palette);
        selectionPanel.setPalette(palette);
        this.formationMenu = new CommanderFormationMenu(selection, orders);
        this.commandCard = new CommanderCommandCard(this::command);
        CommanderContextMenu contextMenu = new CommanderContextMenu(selection, formationMenu,
              new CommanderContextMenu.Actions() {
                  @Override
                  public void moveHere(Coords hex, boolean addWaypoint) {
                      orders.mark(hex, false);
                      orders.move(List.copyOf(selection.getIds()), hex, addWaypoint);
                      map.repaint();
                  }

                  @Override
                  public void attack(Entity enemy, boolean onMove) {
                      orders.mark(enemy.getPosition(), true);
                      if (onMove) {
                          orders.fireOnTheMove(List.copyOf(selection.getIds()), enemy);
                      } else {
                          orders.attack(List.copyOf(selection.getIds()), enemy, false);
                      }
                      map.repaint();
                  }

                  @Override
                  public void command(CardCommand command) {
                      CommanderInterface.this.command(command);
                  }

                  @Override
                  public void why() {
                      explainSelected();
                  }

                  @Override
                  public void toMeasure(ControlMeasures.Measure measure) {
                      sendToMeasure(List.copyOf(selection.getIds()), measure);
                  }
              });
        contextMenu.setMeasures(measures::measures);
        mouse.setContextMenu((event, enemy) -> contextMenu.build(map.coordsAt(event.getX(), event.getY()), enemy)
              .show(map, event.getX(), event.getY()));
        // units walk their moves hex by hex, an enemy under double blind only from where the side could see it
        map.setMoveFilter(walks::unitMoved);
        map.setUnitPoses(walks::poseOf);

        map.setFocusable(true);
        // Tab steps the unit readout through a hex, rather than moving the keyboard focus
        map.setFocusTraversalKeysEnabled(false);
        // one reach for the range bands, the threat and the readout, so each unit's is worked out once
        WeaponReach reach = new WeaponReach();
        MapHover hover = new MapHover(map, new UnitHoverText(client::getGame, client::getLocalPlayer),
              new HexHoverText(client));
        hover.install();
        this.hoveredHex = hover::hoveredHex;
        // the command-and-control look: edge scale marks, a scale bar, the mission clock and the hex readout, drawn
        // before the orders so the routes and marks lie over its grid
        HexReadout hexReadout = new HexReadout(client::getGame, client::getLocalPlayer, side, reach);
        hexReadout.setTracks(tracks);
        CommanderTacticalDisplay tactical = new CommanderTacticalDisplay(client::getGame, overlay, hover::hoveredHex,
              selection, hexReadout,
              new UnitReadout(client::getGame, client::getLocalPlayer, orders::effectiveOrders),
              System::currentTimeMillis, palette, type, measure);
        map.addMapLayer(tactical);
        // the tactical look writes the levels itself, at a size that does not change with the zoom
        map.setHeightsShown(() -> !tactical.writesLevels());
        // one hue for the player's force and one for the enemy, in the tactical palettes
        map.setUnitColour(palette.getPreset().isTactical() ? this::unitColour : null);
        map.setMarkColours(palette.colour(CommanderPalette.Role.OWN_LINE), palette.colour(CommanderPalette.Role.OWN_LINE));
        palette.addListener(() -> SwingUtilities.invokeLater(() -> {
            map.setUnitColour(palette.getPreset().isTactical() ? this::unitColour : null);
            map.setMarkColours(palette.colour(CommanderPalette.Role.OWN_LINE),
                  palette.colour(CommanderPalette.Role.OWN_LINE));
            unitList.repaint();
            enemyList.repaint();
            selectionPanel.repaint();
            map.repaint();
        }));
        this.tactical = tactical;
        // the unit readout follows the unit under the mouse, then the enemy clicked, then the selection; Tab steps
        // through a hex holding several units
        UnitReadout unitReadout = new UnitReadout(client::getGame, client::getLocalPlayer, orders::effectiveOrders);
        // worked out again only when its unit changes, or every quarter second: it reads the unit's whole state
        Object[] unitReadoutKey = { null };
        long[] unitReadoutAt = { Long.MIN_VALUE / 2 };
        List<List<String>> unitReadoutKept = new java.util.ArrayList<>(List.of(List.of()));
        this.unitReadoutLines = () -> {
            ReadoutFocus.Subject subject = readoutFocus.subject(hover.hoveredHex(), hover.hoveredUnitId(),
                  selection.getIds());
            long now = System.currentTimeMillis();
            if (!java.util.Objects.equals(subject, unitReadoutKey[0])
                  || ((now - unitReadoutAt[0]) >= CommanderTacticalDisplay.READOUT_REFRESH_MILLIS)) {
                unitReadoutKept.set(0, (subject == null) ? List.of() : withIntent(subject.unitId(),
                      unitReadout.lines(subject)));
                unitReadoutKey[0] = subject;
                unitReadoutAt[0] = now;
            }
            return unitReadoutKept.get(0);
        };
        tactical.setUnitLines(unitReadoutLines);
        TeamReadout team = new TeamReadout(client::getGame, this::commandedBot, orders::effectiveOrders,
              this::ownUnitIds, this::commandedBotMessages);
        this.teamSectionsNow = () -> teamSections(team);
        tactical.setTeamSections(teamSectionsNow);
        teamOptions.addListener(() -> {
            teamReadAt = Long.MIN_VALUE / 2;
            map.repaint();
        });
        mouse.setInspect(unitId -> {
            readoutFocus.inspect(unitId);
            map.repaint();
        });
        map.setMapBackground(tactical::background);
        // the mission clock ticks once a second
        repeat(1000, event -> map.repaint());
        this.enemyThreat = new EnemyThreat(client::getGame, client::getLocalPlayer, side, reach);
        CommanderOverlayPainter overlayPainter = new CommanderOverlayPainter(client::getGame, side, selection, groups,
              orders, mouse::getSelectionBox, paths, overlay, hover::hoveredUnitId, reach, enemyThreat,
              hover::hoveredHex, () -> mouse.getArmed() == CommanderMapInput.Armed.MOVE, palette, type);
        SelectionSummary summary = new SelectionSummary(unitId -> client.getGame().getEntity(unitId),
              orders::effectiveOrders);
        overlayPainter.setTracks(tracks, unit -> side.isEnemy(unit) ? unit.getShortName()
              : Messages.getString("Commander.label.extended", unit.getShortName(),
              summary.orderText(orders.effectiveOrders(unit))));
        // the bot's intent for each of the player's units, under the orders and marks
        IntentPainter intent = new IntentPainter(client::getGame, side, orders::effectiveOrders, paths, this::botView,
              deviations, enemyThreat, tracks, overlay, selection, palette, type,
              (unit, start, projection) -> deviations.project(unit.getId(), start, projection,
                    client.getGame().getCurrentRound()));
        map.addMapLayer(intent);
        overlayPainter.setBadges(unit -> (side.isOwnUnit(unit) && overlay.showsIntent()
              && filter.intent(selection.contains(unit.getId()))) ? IntentPainter.badgeFor(unit,
              orders.effectiveOrders(unit), botView().behavior(unit.getId()), client.getGame(),
              orders::effectiveOrders) : null);
        // the commander's control measures, and the one being drawn
        map.addMapLayer(new ControlMeasurePainter(measures, mouse::drawingHexes, palette, type));
        measures.addListener(() -> SwingUtilities.invokeLater(map::repaint));
        // formations: ghost places while a move is aimed, and each member's link to its leader
        map.addMapLayer(new FormationGhosts(client::getGame, side, selection, orders, hover::hoveredHex,
              () -> mouse.getArmed() == CommanderMapInput.Armed.MOVE, mouse::getRightDrag, reach, palette, type));
        map.addMapLayer(overlayPainter);
        // zoomed out, formations as lances
        map.addMapLayer(new LanceAggregate(client::getGame, side, orders::effectiveOrders, palette, type));
        // the selected unit's arcs, and the overview inset
        map.addMapLayer(new ArcView(client::getGame, side, selection, overlay, hover::hoveredHex,
              hover::hoveredUnitId, palette, type));
        OverviewInset overview = new OverviewInset(client::getGame, side, overlay, palette);
        map.addMapLayer(overview);
        mouse.setOverviewClick((x, y) -> {
            Point2D.Double world = overview.worldAt(x, y);
            if (world == null) {
                return false;
            }
            map.getViewport().centerOn(world.x, world.y, map.getWidth(), map.getHeight());
            map.repaint();
            return true;
        });
        this.overview = overview;
        overlay.addListener(() -> SwingUtilities.invokeLater(() -> {
            // a clean map: the lists over it go with the readouts
            if (alertList != null) {
                alertList.setVisible(!overlay.hidesHud());
            }
        }));
        // declutter: what the map leaves out, and a selection dims the rest
        intent.setFilter(filter);
        intent.setStaged(orders::isStaged);
        overlayPainter.setFilter(filter);
        tactical.setFilter(filter);
        map.setTrailsShown(() -> filter.shows(DisplayFilter.Layer.TRAILS));
        map.setUnitLook(this::unitLook);
        filter.addListener(() -> SwingUtilities.invokeLater(map::repaint));
        tactical.setWhyLines(() -> whyLines);
        selection.addListener(() -> whyLines = List.of());
        // the units' symbols: BattleTech's counters, or military symbols, as chosen in View
        CommanderSymbols symbols = new CommanderSymbols(side, client::getLocalPlayer, palette);
        Runnable useSymbols = () -> map.setSymbolPainter(overlay.showsTacticalSymbols() ? symbols : null);
        useSymbols.run();
        overlay.addListener(() -> SwingUtilities.invokeLater(useSymbols));
        tracks.addListener(map::repaint);
        installAlerts();
        // the measuring line follows the mouse while its key is held
        map.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(java.awt.event.MouseEvent event) {
                if (measure.isActive()) {
                    measure.hover(map.coordsAt(event.getX(), event.getY()));
                    map.repaint();
                }
            }

            @Override
            public void mouseDragged(java.awt.event.MouseEvent event) {
                mouseMoved(event);
            }
        });
        // a threat key held as the map loses the keyboard never sees its release
        map.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent event) {
                overlay.setThreatHeld(false);
                if (measure.isActive()) {
                    measure.stop();
                    map.repaint();
                }
            }
        });
        overlay.addListener(map::repaint);
        mouse.install();

        logArea.setEditable(false);
        logArea.setFocusable(false);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setFont(new Font(MMConstants.FONT_SANS_SERIF, Font.PLAIN, UIUtil.scaleForGUI(12)));
        logArea.setText(Messages.getString("Commander.log.help"));
        logPanel.add(new JScrollPane(logArea), BorderLayout.CENTER);
        log.addListener(() -> SwingUtilities.invokeLater(this::showLog));

        selection.addListener(map::repaint);
        animation = new Timer(ANIMATION_MILLIS, event -> {
            if (orders.isAnimating() || walks.isAnimating()) {
                map.repaint();
            }
        });
        animation.start();

        client.getGame().addGameListener(new GameListenerAdapter() {
            @Override
            public void gameEntityChange(GameEntityChangeEvent event) {
                // planned against actual: a unit of the side has moved
                java.util.Vector<megamek.common.units.UnitLocation> steps = event.getMovePath();
                Entity moved = event.getEntity();
                if ((steps != null) && !steps.isEmpty() && (moved != null) && side.isOwnUnit(moved)) {
                    List<Coords> path = steps.stream().map(megamek.common.units.UnitLocation::coords).toList();
                    int unitId = moved.getId();
                    SwingUtilities.invokeLater(() -> deviations.moved(unitId, path, botView().decision(unitId))
                          .ifPresent(CommanderInterface.this::reportDeviation));
                }
                SwingUtilities.invokeLater(CommanderInterface.this::gameChanged);
            }

            @Override
            public void gameEntityNew(GameEntityNewEvent event) {
                SwingUtilities.invokeLater(CommanderInterface.this::gameChanged);
            }

            @Override
            public void gameEntityRemove(GameEntityRemoveEvent event) {
                SwingUtilities.invokeLater(CommanderInterface.this::gameChanged);
            }

            @Override
            public void gamePlayerChat(GamePlayerChatEvent event) {
                // an order the server refused: its reason goes in the order log too, not only in the chat
                String message = event.getMessage();
                if ((message != null) && isOrderRefusal(message)) {
                    log.add(Messages.getString("Commander.log.serverRefused", message.trim()));
                    SwingUtilities.invokeLater(() -> classifier.refused(message));
                }
            }

            @Override
            public void gamePhaseChange(GamePhaseChangeEvent event) {
                if (!event.getNewPhase().isMovement()) {
                    // the moves are over: every unit stands where it stopped before anything fires
                    walks.finishAll();
                }
                SwingUtilities.invokeLater(() -> {
                    reachability.clear();
                    gameChanged();
                });
            }
        });
    }

    /**
     * Registers the keys; without a controller the window has no key binds.
     */
    public void registerKeys(@Nullable MegaMekController controller) {
        if (controller != null) {
            keys.register(controller);
        }
    }

    /**
     * @param botName the bot whose units the player commands
     */
    public void setCommandedBot(@Nullable String botName) {
        side.setCommandedBotName(botName);
        SwingUtilities.invokeLater(this::gameChanged);
    }

    public CommanderUnitList getUnitList() {
        return unitList;
    }

    /**
     * @return the roster of the enemies the player's side can see
     */
    public CommanderUnitList getEnemyList() {
        return enemyList;
    }

    /**
     * @return the panel showing the selected units and what they are doing
     */
    public CommanderSelectionPanel getSelectionPanel() {
        return selectionPanel;
    }

    public JPanel getLogPanel() {
        return logPanel;
    }

    public UnitSelection getSelection() {
        return selection;
    }

    public UnitGroups getGroups() {
        return groups;
    }

    public CommanderLog getLog() {
        return log;
    }

    public CommanderOrderSender getOrders() {
        return orders;
    }

    public CommanderSide getSide() {
        return side;
    }

    public CommanderKeyBinds getKeys() {
        return keys;
    }

    // every repeating timer the window starts, stopped when it closes so none keeps the closed window alive
    private final List<Timer> timers = new ArrayList<>();

    /**
     * Starts a timer that repeats while the window is open.
     *
     * @param millis how often it fires
     * @param action what it does each time
     *
     * @return the timer, started
     */
    Timer repeat(int millis, java.awt.event.ActionListener action) {
        Timer timer = new Timer(millis, action);
        timers.add(timer);
        timer.start();
        return timer;
    }

    /** @return the repeating timers running now, for the tests */
    List<Timer> runningTimers() {
        return timers.stream().filter(Timer::isRunning).toList();
    }

    /**
     * Stops every timer and the path worker when the window closes, so nothing keeps the closed window alive.
     */
    public void dispose() {
        animation.stop();
        timers.forEach(Timer::stop);
        if (toasts != null) {
            toasts.dispose();
        }
        paths.shutdown();
    }

    public MoveAnimator getWalks() {
        return walks;
    }

    /**
     * @param messages from now on, the server and radio messages the map shows at its bottom, oldest first
     */
    public void showMessages(Supplier<List<String>> messages) {
        // the radio has its own tab: the map's bottom left holds the alert list in its place
        this.messages = messages;
    }

    /**
     * @param bots from now on, the bots this program runs, by name; the team readout reads the plan of the one that
     *             plays the player's side
     */
    public void setBots(Supplier<Map<String, ? extends AbstractClient>> bots) {
        this.bots = bots;
    }

    /**
     * @return which parts of the team readout are shown
     */
    public TeamReadoutOptions getTeamOptions() {
        return teamOptions;
    }

    /**
     * @return the parts of the team readout that are on, read from the bot at most every half second
     */
    private List<TeamReadout.Section> teamSections(TeamReadout team) {
        if (!teamOptions.showsAny()) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        if ((now - teamReadAt) >= TEAM_REFRESH_MILLIS) {
            teamSections = team.sections(teamOptions, selection.getIds());
            teamReadAt = now;
        }
        return teamSections;
    }

    /**
     * @return the bot that plays the player's side, if this program runs it and it is a Princess or CASPAR bot
     */
    private @Nullable Princess commandedBot() {
        String name = side.getCommandedBotName();
        Map<String, ? extends AbstractClient> running = bots.get();
        AbstractClient bot = (name == null) ? null : running.get(name);
        if (bot instanceof Princess princess) {
            return princess;
        }
        // until a bot is named, the first CASPAR bot of the side
        for (AbstractClient candidate : running.values()) {
            if ((candidate instanceof Princess princess) && (princess.getAIType() == megamek.client.bot.AIType.CASPAR)
                  && (candidate.getLocalPlayer() != null) && (client.getLocalPlayer() != null)
                  && !candidate.getLocalPlayer().isEnemyOf(client.getLocalPlayer())) {
                return princess;
            }
        }
        return null;
    }

    /** What the side's bot said on the radio, oldest first. */
    private List<String> commandedBotMessages() {
        Princess bot = commandedBot();
        if (bot == null) {
            return List.of();
        }
        // the bot's chat comes as its own player's line, or relayed by the server as "Name: message"
        String own = bot.getName() + "> ";
        String relayed = ">> " + bot.getName() + ": ";
        // its progress reports ("Moving ... paths to consider") say nothing of its reasons, and are left out
        return messages.get().stream().filter(line -> line.startsWith(own) || line.startsWith(relayed))
              .map(line -> line.substring(line.startsWith(own) ? own.length() : relayed.length()))
              .filter(line -> !line.contains("paths to consider")).toList();
    }

    /** The player's own units on the board, in the game's order. */
    private List<Integer> ownUnitIds() {
        return client.getGame().getEntitiesVector().stream().filter(side::isOrderable)
              .filter(unit -> unit.getPosition() != null).map(Entity::getId).toList();
    }

    /**
     * The alerts: the classifier feeding the events, the list over the map's bottom left, the toasts near its top, the
     * marks on the units, and the flashing that repaints only the marks.
     */
    private void installAlerts() {
        classifier = new EventClassifier(client::getGame, side, orders::effectiveOrders, tracks, events);
        AlertActions actions = new AlertActions() {
            @Override
            public void goTo(CommanderEvents.Event event) {
                jumpTo(event);
            }

            @Override
            public void acknowledge(CommanderEvents.Event event) {
                events.acknowledge(event.id());
                map.repaint();
            }

            @Override
            public void dismiss(CommanderEvents.Event event) {
                events.dismiss(event.id());
                map.repaint();
            }

            @Override
            public void remedy(CommanderEvents.Event event, CommanderEvents.Remedy remedy) {
                applyRemedy(event, remedy);
            }

            @Override
            public void highlight(@Nullable Integer unitId) {
                highlightedAlertUnit = unitId;
                map.repaint();
            }
        };
        alertList = new CommanderAlertList(events, palette, type, actions);
        toasts = new CommanderToasts(events, palette, type, actions, System::currentTimeMillis);
        markers = new AlertMarkers(events, palette, type, overlay, System::currentTimeMillis,
              () -> highlightedAlertUnit);
        map.addMapLayer(markers);
        markers.setFilter(filter);
        map.setLayout(new MapOverlayLayout(alertList, toasts, type));
        map.add(toasts);
        map.add(alertList);
        // the behaviour drawer, at the right of the map
        behaviorDrawer = new CommanderBehaviorDrawer(this::commandedBot, client::sendChat);
        behaviorDrawer.setVisible(false);
        ((MapOverlayLayout) map.getLayout()).addDrawer(behaviorDrawer);
        map.add(behaviorDrawer);
        events.addListener(() -> SwingUtilities.invokeLater(map::repaint));
        // alerts leave the list by themselves as they age: it is looked at again every second
        repeat(1000, tick -> alertList.repaint());
        events.addPauseListener(event -> SwingUtilities.invokeLater(() -> pauser.run()));
        // the marks flash about twice a second until acknowledged: only their own places are painted again
        repeat((int) (AlertMarkers.FLASH_MILLIS / 2), tick -> {
            if (!overlay.reducesFlashing()) {
                for (java.awt.Rectangle mark : markers.lastMarks()) {
                    map.repaint(mark);
                }
            }
        });
    }

    /** Centres the map on an alert's unit and, if it is the player's, selects it. */
    private void jumpTo(CommanderEvents.Event event) {
        lastAlertJumped = event.id();
        event.unitId().ifPresent(unitId -> {
            Entity unit = client.getGame().getEntity(unitId);
            Point2D.Double at = map.paintedUnitCenter(unitId);
            if ((at == null) && (unit != null) && (unit.getPosition() != null)) {
                at = map.hexCenter(unit.getPosition());
            }
            if (at == null) {
                // a unit gone from the board - destroyed, or an enemy lost from sight: where the side last knew it
                Entity gone = client.getGame().getOutOfGameEntity(unitId);
                Coords last = ((gone != null) && (gone.getPosition() != null)) ? gone.getPosition()
                      : tracks.track(unitId).map(TrackStore.Track::hex).orElse(null);
                if (last != null) {
                    at = map.hexCenter(last);
                }
            }
            if (at != null) {
                map.getViewport().centerOn(at.x, at.y, map.getWidth(), map.getHeight());
            }
            if ((unit != null) && side.isOrderable(unit)) {
                selection.replace(List.of(unitId));
            }
            map.repaint();
        });
    }

    private void applyRemedy(CommanderEvents.Event event, CommanderEvents.Remedy remedy) {
        Integer unitId = event.unitId().orElse(null);
        Entity unit = (unitId == null) ? null : client.getGame().getEntity(unitId);
        if (unit == null) {
            return;
        }
        switch (remedy) {
            case HOLD -> orders.hold(List.of(unitId));
            case CANCEL -> orders.stop(List.of(unitId));
            case REROUTE -> {
                selection.replace(List.of(unitId));
                command(CardCommand.MOVE);
            }
            case RETARGET -> {
                if (side.isEnemy(unit) && !selection.isEmpty()) {
                    orders.attack(List.copyOf(selection.getIds()), unit, false);
                } else {
                    jumpTo(event);
                    command(CardCommand.ATTACK);
                }
            }
            case CONFIRM -> {
                if (event.type() == CommanderEvents.Type.LOSS_THRESHOLD) {
                    // the force withdraws by its home edge, as the loss threshold says
                    orders.withdraw(ownUnitIds(), (homeEdge == null) ? nearestEdge(client.getGame()) : homeEdge);
                } else {
                    log.add(Messages.getString("Commander.log.confirmed", unit.getShortName()));
                }
            }
        }
        events.acknowledge(event.id());
        map.repaint();
    }

    /** The control measures: phase lines crossed, enemies in areas (sending prepared orders), objectives lost. */
    private void watchMeasures(Game game) {
        List<Entity> own = game.getEntitiesVector().stream().filter(side::isOwnUnit).toList();
        Map<Integer, Coords> enemies = new java.util.HashMap<>();
        tracks.tracks().stream().filter(TrackStore.Track::isCurrent).forEach(track -> enemies.put(track.unitId(),
              track.hex()));
        for (ControlMeasures.Happening happening : measures.check(own, enemies)) {
            log.add(happening.text());
            if (happening.fired() != null) {
                // a decision point reached: its prepared order goes as ordinary moves
                measures.measure(happening.fired().targetId()).ifPresent(target -> sendToMeasure(
                      happening.fired().unitIds(), target));
                events.raise(CommanderEvents.Type.AREA_ENTERED, happening.unitIds(), happening.text(), null,
                      game.getCurrentRound(), game.getPhase());
            } else if (happening.measure().kind() == ControlMeasures.Kind.AREA) {
                events.raise(CommanderEvents.Type.AREA_ENTERED, happening.unitIds(), happening.text(), null,
                      game.getCurrentRound(), game.getPhase());
            } else if (happening.measure().kind() == ControlMeasures.Kind.OBJECTIVE) {
                events.raise(CommanderEvents.Type.OBJECTIVE_LOST, List.of(), happening.text(), null,
                      game.getCurrentRound(), game.getPhase());
            }
        }
    }

    /** The loss threshold: reached, an urgent alert offering the withdrawal. */
    private void watchLosses(Game game) {
        if ((homeEdge == null) && (game.getCurrentRound() >= 1)) {
            homeEdge = nearestEdge(game);
        }
        int losses = intent.thresholdReachedNow(game, side);
        if (losses >= 0) {
            events.raise(CommanderEvents.Type.LOSS_THRESHOLD, ownUnitIds(), Messages.getString(
                  "Commander.event.lossThreshold", losses, intent.getLossThreshold()), null, game.getCurrentRound(),
                  game.getPhase());
        }
    }

    /** The board edge nearest the side's units as they stand: its home edge, worked out at the start. */
    private megamek.common.OffBoardDirection nearestEdge(Game game) {
        Board board = game.getBoard();
        List<Entity> own = game.getEntitiesVector().stream().filter(side::isOwnUnit)
              .filter(unit -> unit.getPosition() != null).toList();
        if ((board == null) || own.isEmpty()) {
            return megamek.common.OffBoardDirection.SOUTH;
        }
        double x = own.stream().mapToInt(unit -> unit.getPosition().getX()).average().orElse(0);
        double y = own.stream().mapToInt(unit -> unit.getPosition().getY()).average().orElse(0);
        double[] distances = { y, board.getHeight() - 1 - y, board.getWidth() - 1 - x, x };
        megamek.common.OffBoardDirection[] edges = { megamek.common.OffBoardDirection.NORTH,
              megamek.common.OffBoardDirection.SOUTH, megamek.common.OffBoardDirection.EAST,
              megamek.common.OffBoardDirection.WEST };
        int nearest = 0;
        for (int index = 1; index < distances.length; index++) {
            if (distances[index] < distances[nearest]) {
                nearest = index;
            }
        }
        return edges[nearest];
    }

    /** Sends units to a control measure: along a line each to its own hex, else to its middle. */
    private void sendToMeasure(List<Integer> unitIds, ControlMeasures.Measure measure) {
        List<Entity> units = unitIds.stream().map(client.getGame()::getEntity).filter(java.util.Objects::nonNull)
              .toList();
        if (measure.kind() == ControlMeasures.Kind.PHASE_LINE) {
            orders.moveEach(ControlMeasures.destinations(measure, units), measure.name());
        } else {
            orders.mark(measure.center(), false);
            orders.move(unitIds, measure.center(), false);
            log.add(Messages.getString("Commander.log.toMeasure", units.size(), measure.name()));
        }
        map.repaint();
    }

    /**
     * @param measure the control measure the selected units are sent to
     */
    public void sendSelectedTo(ControlMeasures.Measure measure) {
        sendToMeasure(List.copyOf(selection.getIds()), measure);
    }

    /**
     * Starts drawing a control measure on the map.
     *
     * @param kind its kind
     */
    public void drawMeasure(ControlMeasures.Kind kind) {
        log.add(Messages.getString("Commander.log.drawMeasure", kind.displayName()));
        mouse.startDrawing(kind, (drawnKind, hexes) -> {
            ControlMeasures.Measure measure = measures.add(drawnKind, hexes);
            log.add(Messages.getString("Commander.log.measureDrawn", measure.name()));
        });
    }

    /** @return the synchronisation strip, under the map */
    public CommanderSyncStrip getSyncStrip() {
        if (syncStrip == null) {
            syncStrip = new CommanderSyncStrip(client::getGame, side, selection, this::syncCells, palette, type);
            syncStrip.setVisible(overlay.showsSyncStrip());
            overlay.addListener(() -> SwingUtilities.invokeLater(() -> {
                if (syncStrip.isVisible() != overlay.showsSyncStrip()) {
                    syncStrip.setVisible(overlay.showsSyncStrip());
                    syncStrip.getParent().revalidate();
                }
            }));
            repeat(1000, tick -> syncStrip.repaint());
        }
        return syncStrip;
    }

    /** A unit's row of the synchronisation strip. */
    private List<SyncPlan.Cell> syncCells(Entity unit) {
        UnitOrders given = orders.effectiveOrders(unit);
        java.util.Optional<List<Coords>> path = given.hasRoute() ? paths.pathOf(unit, given.getRoute())
              : java.util.Optional.empty();
        int round = client.getGame().getCurrentRound();
        Coords lastWent = null;
        for (DeviationTracker.RoundRecord record : deviations.history()) {
            if ((record.round() == round - 1) && record.executed().containsKey(unit.getId())) {
                List<Coords> went = record.executed().get(unit.getId());
                lastWent = went.get(went.size() - 1);
            }
        }
        String target = given.getAttackOrder().map(attack -> client.getGame().getEntity(attack.getTargetId()))
              .filter(java.util.Objects::nonNull).map(CommanderOverlayPainter::shortLabel).orElse(null);
        return SyncPlan.cells(given, path, Math.max(1, unit.getRunMP()), round, lastWent, target);
    }

    /** @return the commander's control measures */
    public ControlMeasures getMeasures() {
        return measures;
    }

    /** @return the intent and rules of engagement row, under the command card */
    public CommanderIntentRow getIntentRow() {
        if (intentRow == null) {
            intentRow = new CommanderIntentRow(intent, rule -> orders.applyContactRule(ownUnitIds(), rule));
            commandCard.addStaging(new CommanderCommandCard.Staging() {
                @Override
                public void staging(boolean staging) {
                    orders.setStaging(staging);
                }

                @Override
                public boolean isStaging() {
                    return orders.isStaging();
                }

                @Override
                public void go() {
                    orders.go();
                    map.repaint();
                }

                @Override
                public int staged() {
                    return orders.stagedCount();
                }
            });
            orders.addStagingListener(() -> SwingUtilities.invokeLater(() -> {
                commandCard.refreshStaging();
                map.repaint();
            }));
            // the purpose and end state set CASPAR's behaviour dials, through the bot's own behaviour commands
            Object[] applied = { null };
            intent.addListener(() -> {
                Object key = List.of(intent.getPurposeChoice(), intent.getEndStateChoice());
                if (key.equals(applied[0])) {
                    return;
                }
                applied[0] = key;
                Map<megamek.client.bot.princess.ChatCommands, Integer> dials = CommanderIntent.dialsOf(
                      intent.getPurposeChoice(), intent.getEndStateChoice());
                Princess bot = commandedBot();
                if (dials.isEmpty() || (bot == null)) {
                    return;
                }
                StringBuilder set = new StringBuilder();
                dials.forEach((dial, value) -> {
                    client.sendChat(CommanderBehaviorDrawer.commandLine(bot.getName(), dial, String.valueOf(value)));
                    set.append(dial.name().toLowerCase().replace('_', ' ')).append(' ').append(value).append("  ");
                });
                log.add(Messages.getString("Commander.log.intentDials", intent.getPurposeChoice().displayName(),
                      intent.getEndStateChoice().displayName(), set.toString().trim()));
                SwingUtilities.invokeLater(behaviorDrawer::refresh);
            });
            String[] logged = { "" };
            intent.addListener(() -> {
                // logged when what it says changes, not on every switch of the contact rule
                String line = Messages.getString("Commander.log.intent", intent.getPurpose(),
                      intent.getEndStateChoice().displayName(), intent.getLossThreshold());
                if (!line.equals(logged[0])) {
                    logged[0] = line;
                    log.add(line);
                }
            });
        }
        return intentRow;
    }

    /** What can be read of the side's bot, for its intent on the map; nothing while it does not run here. */
    private BotView botView() {
        Princess bot = commandedBot();
        if (bot == null) {
            return BotView.NONE;
        }
        return new BotView() {
            @Override
            public java.util.Optional<Decision> decision(int unitId) {
                return bot.getUnitBehaviorTracker().lastDecision(unitId)
                      .map(made -> new Decision(made.round(), made.rule(), made.detail()));
            }

            @Override
            public java.util.Optional<String> behavior(int unitId) {
                Entity unit = client.getGame().getEntity(unitId);
                var type = (unit == null) ? null : bot.getUnitBehaviorTracker().getCachedBehaviorType(unit);
                return java.util.Optional.ofNullable(type).map(Enum::name);
            }

            @Override
            public java.util.Optional<Coords> waypoint(int unitId) {
                Entity unit = client.getGame().getEntity(unitId);
                return (unit == null) ? java.util.Optional.empty()
                      : bot.getUnitBehaviorTracker().getWaypointForEntity(unit);
            }

            @Override
            public java.util.Optional<Alternative> alternative(int unitId) {
                return bot.getUnitBehaviorTracker().lastAlternative(unitId).map(weighed -> new Alternative(
                      weighed.round(), weighed.chosenEnd(), weighed.chosenRank(), weighed.rejectedEnd(),
                      weighed.rejectedRank()));
            }
        };
    }

    /**
     * @return where a unit's order stands: issued, acknowledged, in progress, complete, blocked, suspended or
     *       overridden
     */
    public OrderStatus.Status statusOf(Entity unit) {
        return orderStatus.statusOf(unit, orders.effectiveOrders(unit), orders.isPending(unit),
              botView().decision(unit.getId()), client.getGame().getCurrentRound());
    }

    /** The bot put a player's order aside: an urgent alert, once a unit and round. */
    private void raiseOverrides(Game game) {
        BotView view = botView();
        for (Entity unit : game.getEntitiesVector()) {
            if (!side.isOwnUnit(unit)) {
                continue;
            }
            var decision = view.decision(unit.getId());
            UnitOrders given = unit.getUnitOrders();
            boolean hasOrder = given.hasRoute() || given.hasAttackOrder() || given.getFormation().isPresent();
            if (decision.isPresent() && hasOrder && (decision.get().round() == game.getCurrentRound())
                  && (BotReasons.deviationOf(decision.get().rule(), decision.get().detail())
                  == BotReasons.Deviation.OVERRIDE)
                  && overridesRaised.add(unit.getId() + "@" + game.getCurrentRound())) {
                events.raise(CommanderEvents.Type.BOT_OVERRIDE, List.of(unit.getId()),
                      Messages.getString("Commander.event.override", unit.getShortName(),
                            BotReasons.sentence(decision.get().rule(), decision.get().detail())), null,
                      game.getCurrentRound(), game.getPhase());
            }
        }
    }

    /**
     * A unit left its projection: an override is an urgent alert. Called when a move is compared with its projection.
     *
     * @param deviation how it left it
     */
    public void reportDeviation(DeviationTracker.Deviation deviation) {
        Entity unit = client.getGame().getEntity(deviation.unitId());
        if ((unit != null) && (deviation.kind() == BotReasons.Deviation.OVERRIDE)
              && overridesRaised.add(unit.getId() + "@" + deviation.round())) {
            events.raise(CommanderEvents.Type.BOT_OVERRIDE, List.of(unit.getId()),
                  Messages.getString("Commander.event.override", unit.getShortName(), deviation.reason()), null,
                  deviation.round(), client.getGame().getPhase());
        }
        map.repaint();
    }

    /** "Why?" for the first selected unit: shown beside the hex readout until the selection changes. */
    public void explainSelected() {
        if (selection.isEmpty()) {
            return;
        }
        Entity unit = client.getGame().getEntity(selection.getIds().iterator().next());
        if (unit == null) {
            return;
        }
        BotView view = botView();
        UnitOrders given = orders.effectiveOrders(unit);
        int threats = given.getNextWaypoint().map(hex -> enemyThreat.reachingAt(hex).size()).orElse(0);
        List<String> answer = WhyAnswer.answer(unit, given, statusOf(unit), view.decision(unit.getId()),
              view.behavior(unit.getId()), view.alternative(unit.getId()), deviations.deviationOf(unit.getId()),
              threats);
        whyLines = answer;
        log.add(String.join(" / ", answer));
        map.repaint();
    }

    /** @return where units left their projections */
    public DeviationTracker getDeviations() {
        return deviations;
    }

    /** Jumps to the next open alert with a unit, most urgent first. */
    public void nextAlert() {
        CommanderEvents.Event next = AlertMarkers.next(events.open(), lastAlertJumped);
        if (next != null) {
            jumpTo(next);
        }
    }

    /**
     * @param pauser from now on, pauses the game when an alert's kind is set to pause it
     */
    public void setPauser(Runnable pauser) {
        this.pauser = pauser;
    }

    /** @return the commander's events */
    public CommanderEvents getEvents() {
        return events;
    }

    /**
     * @return the side's unit nearest the enemy that can see it, for the contact report
     */
    private java.util.Optional<Entity> spotterOf(Entity enemy) {
        Game game = client.getGame();
        return game.getEntitiesVector().stream()
              .filter(unit -> (unit.getPosition() != null) && !side.isEnemy(unit) && !unit.isDestroyed())
              .filter(unit -> unit.getPosition().distance(enemy.getPosition()) <= SPOTTING_HEXES)
              .sorted(java.util.Comparator.comparingInt(unit -> unit.getPosition().distance(enemy.getPosition())))
              .filter(unit -> {
                  try {
                      return megamek.common.compute.Compute.canSee(game, unit, enemy);
                  } catch (RuntimeException unknown) {
                      return false;
                  }
              }).findFirst();
    }

    /** How far the side's units look for a spotter or an empty hex, in hexes. */
    private static final int SPOTTING_HEXES = 30;

    /**
     * @return {@code true} if a unit of the side can see the hex now
     */
    private boolean isWatched(Coords hex) {
        Game game = client.getGame();
        Board board = game.getBoard();
        if ((board == null) || !board.contains(hex)) {
            return false;
        }
        megamek.common.HexTarget target = new megamek.common.HexTarget(hex, board,
              megamek.common.units.Targetable.TYPE_HEX_CLEAR);
        return game.getEntitiesVector().stream()
              .filter(unit -> (unit.getPosition() != null) && !side.isEnemy(unit) && !unit.isDestroyed())
              .filter(unit -> unit.getPosition().distance(hex) <= SPOTTING_HEXES)
              .anyMatch(unit -> {
                  try {
                      return megamek.common.compute.Compute.canSee(game, unit, target, false, null, null);
                  } catch (RuntimeException unknown) {
                      return false;
                  }
              });
    }

    /**
     * @return what the side knows of each enemy
     */
    public TrackStore getTracks() {
        return tracks;
    }

    /** A unit's readout with, for the player's units, where its order stands and the bot's reason in plain words. */
    private List<String> withIntent(int unitId, List<String> lines) {
        Entity unit = client.getGame().getEntity(unitId);
        if ((unit == null) || !side.isOwnUnit(unit) || lines.isEmpty()) {
            return lines;
        }
        List<String> more = new java.util.ArrayList<>(lines);
        more.add(Messages.getString("Commander.readout.status", statusOf(unit).text()));
        botView().decision(unitId).ifPresent(decision -> more.add(Messages.getString("Commander.readout.reason",
              BotReasons.sentence(decision.rule(), decision.detail()))));
        return more;
    }

    /** How a unit is drawn: as the slicer sets its side and kind, and dimmed while something else is selected. */
    private megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel.UnitLook unitLook(Entity unit) {
        DisplayFilter.Show show = filter.showOf(side.isEnemy(unit) ? DisplayFilter.Side.ENEMY
              : DisplayFilter.Side.OWN, DisplayFilter.Kind.of(unit));
        float opacity = DisplayFilter.opacity(selection.contains(unit.getId()), !selection.isEmpty());
        // zoomed out, a formation's units are dots under its lance's bracket
        boolean inLance = side.isOwnUnit(unit) && LanceAggregate.aggregates(map)
              && orders.effectiveOrders(unit).getFormation().isPresent();
        return new megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel.UnitLook(
              show == DisplayFilter.Show.HIDDEN, (show == DisplayFilter.Show.DOT) || inLance, opacity);
    }

    /** @return what the map leaves out */
    public DisplayFilter getFilter() {
        return filter;
    }

    /** A unit's colour on the map: the own force's hue for the player's side and its allies, the enemy's else. */
    private java.awt.Color unitColour(Entity unit) {
        return palette.colour(side.isEnemy(unit) ? CommanderPalette.Role.ENEMY : CommanderPalette.Role.OWN);
    }

    /**
     * @return the window's colours
     */
    public CommanderPalette getPalette() {
        return palette;
    }

    /**
     * Selects every unit the player orders that is on the board.
     */
    public void selectAllOwn() {
        selection.replace(ownUnitIds());
    }

    /**
     * @return the bar above the map with its display switches
     */
    public CommanderMapBar getMapBar() {
        return mapBar;
    }

    /**
     * @return the Formation button's menu
     */
    public CommanderFormationMenu getFormationMenu() {
        return formationMenu;
    }

    /**
     * @return the command card: the orders for the selected units, each with its key
     */
    public CommanderCommandCard getCommandCard() {
        return commandCard;
    }

    /**
     * Gives a command from the command card, by its button or its key.
     *
     * @param command the command
     */
    public void command(CardCommand command) {
        List<Integer> selected = List.copyOf(selection.getIds());
        switch (command) {
            case MOVE -> {
                mouse.arm(CommanderMapInput.Armed.MOVE);
                orders.armed(false);
            }
            case ATTACK -> {
                mouse.arm(CommanderMapInput.Armed.ATTACK);
                orders.armed(true);
            }
            case FIRE_ON_MOVE -> {
                mouse.arm(CommanderMapInput.Armed.FIRE_ON_MOVE);
                orders.armedFireOnTheMove();
            }
            case HOLD -> orders.hold(selected);
            case STOP -> orders.stop(selected);
            case RESUME -> orders.resume(selected);
            case FORMATION -> commandCard.showMenu(CardCommand.FORMATION, formationMenu.build());
            case CENTER -> keys().centerOnSelection();
            case NEXT_IN_HEX -> readoutFocus.next();
        }
        map.repaint();
    }

    private KeyActions keys() {
        return keyActions;
    }

    /**
     * @return what the map draws besides units and orders
     */
    public OverlayOptions getOverlay() {
        return overlay;
    }

    /**
     * Centers the map on the board, now if the map has its size, else as soon as it is laid out.
     */
    public void centerMapWhenShown() {
        centerMapOnBoard();
        // the window may still grow, as it is laid out or maximised: keep the board in the middle on every resize
        // until the player pans or zooms the map themselves
        map.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                MapViewport viewport = map.getViewport();
                boolean untouched = (viewport.getOffsetX() == centredOffsetX) && (viewport.getOffsetY() == centredOffsetY)
                      && (viewport.getScale() == 1.0);
                if (untouched || !centred) {
                    centerMapOnBoard();
                } else {
                    map.removeComponentListener(this);
                }
            }
        });
    }

    /**
     * Puts the middle of the board in the middle of the map.
     */
    public void centerMapOnBoard() {
        Board board = client.getGame().getBoard();
        if ((board == null) || (board.getWidth() == 0) || (board.getHeight() == 0)) {
            return;
        }
        Point2D.Double topLeft = map.hexCenter(new Coords(0, 0));
        Point2D.Double bottomRight = map.hexCenter(new Coords(board.getWidth() - 1, board.getHeight() - 1));
        if ((map.getWidth() <= 0) || (map.getHeight() <= 0)) {
            return;
        }
        map.getViewport().centerOn((topLeft.x + bottomRight.x) / 2, (topLeft.y + bottomRight.y) / 2, map.getWidth(),
              map.getHeight());
        centredOffsetX = map.getViewport().getOffsetX();
        centredOffsetY = map.getViewport().getOffsetY();
        centred = true;
        map.repaint();
    }

    private void gameChanged() {
        Game game = client.getGame();
        tracks.refresh();
        if (classifier != null) {
            classifier.update();
            raiseOverrides(game);
            watchMeasures(game);
            watchLosses(game);
        }
        selection.retainOnly(unitId -> side.isOrderable(game.getEntity(unitId)));
        groups.prune(unitId -> isAlive(game.getEntity(unitId)));
        unitList.refresh();
        enemyList.refresh();
        selectionPanel.repaint();
        map.repaint();
    }

    /** The server's replies to a refused unit order, as patterns made from their message texts. */
    private static final List<Pattern> ORDER_REFUSALS = Stream.of("UnitOrder.cmd.notBot", "UnitOrder.cmd.notCaspar",
          "UnitOrder.cmd.notOrderable", "UnitOrder.cmd.notAllowed", "UnitOrder.cmd.targetNotSeen",
          "UnitOrder.cmd.targetNotEnemy").map(CommanderInterface::refusalPattern).toList();

    /**
     * @return a pattern matching the message with any text in place of its {0}-style parameters
     */
    private static Pattern refusalPattern(String key) {
        String template = Messages.getString(key);
        StringBuilder regex = new StringBuilder();
        for (String part : template.split("\\{\\d+}", -1)) {
            if (!regex.isEmpty()) {
                regex.append(".+");
            }
            regex.append(Pattern.quote(part));
        }
        return Pattern.compile(regex.toString());
    }

    /**
     * @param message a chat line from the server
     *
     * @return {@code true} if it tells the player a unit order was refused
     */
    static boolean isOrderRefusal(String message) {
        for (Pattern refusal : ORDER_REFUSALS) {
            if (refusal.matcher(message).find()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAlive(@Nullable Entity entity) {
        return (entity != null) && !entity.isDestroyed() && !entity.isDoomed();
    }

    private void showLog() {
        // each line after the time it was given
        List<String> lines = log.getStampedLines();
        int from = Math.max(0, lines.size() - 50);
        logArea.setText(String.join("\n", lines.subList(from, lines.size())));
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    /** What the Commander keys do. */
    private final class KeyActions implements CommanderKeyBinds.Actions {
        @Override
        public void pan(int deltaX, int deltaY) {
            map.getViewport().pan(deltaX, deltaY);
            map.repaint();
        }

        @Override
        public void clearSelection() {
            // Esc first gives up a measure being drawn, then cancels an armed order, then clears the selection
            if (mouse.cancelDrawing()) {
                log.add(Messages.getString("Commander.log.drawCancelled"));
            } else if (mouse.disarm()) {
                orders.cancelArmed();
            } else {
                selection.clear();
            }
        }

        @Override
        public void command(CardCommand command) {
            CommanderInterface.this.command(command);
        }

        @Override
        public void showThreat(boolean held) {
            overlay.setThreatHeld(held);
        }

        @Override
        public void toggleOwnRanges() {
            overlay.setShowsWeaponRanges(!overlay.showsWeaponRanges());
        }

        @Override
        public void measure(boolean held) {
            if (held) {
                // from the hex the map last saw the mouse on
                measure.start(hoveredHex.get());
            } else {
                measure.stop();
            }
            map.repaint();
        }

        @Override
        public void toggleColourKey() {
            overlay.setShowsColourKey(!overlay.showsColourKey());
        }

        @Override
        public void nextAlert() {
            CommanderInterface.this.nextAlert();
        }

        @Override
        public void why() {
            explainSelected();
        }

        @Override
        public void go() {
            if (orders.go() > 0) {
                map.repaint();
            }
        }

        @Override
        public void hideHud() {
            overlay.setHidesHud(!overlay.hidesHud());
        }

        @Override
        public void declutter() {
            filter.cycleLevel();
            log.add(Messages.getString("Commander.log.declutter", filter.getLevel().displayName()));
        }

        @Override
        public void saveGroup(int number) {
            groups.save(number, selection.getIds());
            log.add(selection.isEmpty() ? Messages.getString("Commander.log.groupCleared", number)
                  : Messages.getString("Commander.log.groupSaved", number, selection.size()));
            map.repaint();
            unitList.repaint();
            enemyList.repaint();
        }

        @Override
        public void selectGroup(int number) {
            Game game = client.getGame();
            List<Integer> members = groups.members(number, unitId -> isAlive(game.getEntity(unitId)));
            selection.replace(members.stream().filter(unitId -> side.isOrderable(game.getEntity(unitId))).toList());
        }

        @Override
        public void addGroup(int number) {
            Game game = client.getGame();
            List<Integer> members = groups.members(number, unitId -> isAlive(game.getEntity(unitId)));
            selection.add(members.stream().filter(unitId -> side.isOrderable(game.getEntity(unitId))).toList());
        }

        @Override
        public void centerOnGroup(int number) {
            centerOnSelection();
        }

        void centerOnSelection() {
            double sumX = 0;
            double sumY = 0;
            int count = 0;
            for (int unitId : selection.getIds()) {
                Point2D.Double center = map.paintedUnitCenter(unitId);
                if (center != null) {
                    sumX += center.x;
                    sumY += center.y;
                    count++;
                }
            }
            if (count > 0) {
                map.getViewport().centerOn(sumX / count, sumY / count, map.getWidth(), map.getHeight());
                map.repaint();
            }
        }
    }
}
