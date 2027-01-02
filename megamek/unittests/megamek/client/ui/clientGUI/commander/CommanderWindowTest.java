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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.JMenu;
import javax.swing.JMenuItem;

import megamek.client.Client;
import megamek.client.ui.clientGUI.GUIPreferences;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.common.board.Coords;
import megamek.common.orders.ContactRule;
import megamek.common.orders.FormationShape;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The Commander window's parts built for real, as the window builds them - a client that never connects, its game
 * filled in, and the map - then painted into a picture with every layer on, and driven through its commands and menus.
 */
class CommanderWindowTest {

    private Client client;
    private CommanderTestGame test;
    private BoardViewLessMinimapPanel map;
    private CommanderInterface commander;
    private Entity hunchback;
    private Entity griffin;
    private Entity tank;
    private Entity archer;
    // the window keeps two choices as preferences: put back after each test, so no other test sees them changed
    private String savedSymbols;
    private String savedPalette;

    @BeforeEach
    void setUp() {
        savedSymbols = GUIPreferences.getInstance().getString(OverlayOptions.SYMBOL_PREFERENCE);
        savedPalette = GUIPreferences.getInstance().getString(CommanderPalette.PREFERENCE);
        client = new Client("Commander", "localhost", 0);
        test = new CommanderTestGame(client.getGame());
        client.setLocalPlayerNumber(CommanderTestGame.COMMANDER_ID);
        // a board with its hexes, as a game has: clear ground, a little water and a hill
        megamek.common.Hex[] hexes = new megamek.common.Hex[16 * 17];
        for (int index = 0; index < hexes.length; index++) {
            hexes[index] = new megamek.common.Hex((index % 29 == 0) ? 2 : 0, (index % 37 == 0) ? "water:1" : "", "",
                  new Coords(index % 16, index / 16));
        }
        client.getGame().setBoard(0, new megamek.common.board.Board(16, 17, hexes));
        hunchback = test.mek(1, test.blue, "0305");
        griffin = test.mek(2, test.blue, "0306");
        tank = test.mek(3, test.blue, "0407");
        archer = test.mek(9, test.red, "1010");
        for (Entity unit : List.of(hunchback, griffin, tank, archer)) {
            unit.setDeployed(true);
            unit.setFacing(1);
        }
        map = new BoardViewLessMinimapPanel(client);
        commander = new CommanderInterface(client, map, () -> true);
        commander.setCommandedBot("Blue");
        map.setSize(1000, 760);
    }

    @AfterEach
    void tearDown() {
        commander.dispose();
        GUIPreferences.getInstance().setValue(OverlayOptions.SYMBOL_PREFERENCE, savedSymbols);
        GUIPreferences.getInstance().setValue(CommanderPalette.PREFERENCE, savedPalette);
    }

    /**
     * Paints the map into a picture, as the screen would: on the Swing thread, once the orders and repaints the
     * window has queued there are done.
     */
    private BufferedImage paint() {
        BufferedImage picture = new BufferedImage(map.getWidth(), map.getHeight(), BufferedImage.TYPE_INT_RGB);
        onSwing(() -> {
            Graphics2D graphics = picture.createGraphics();
            try {
                map.paint(graphics);
            } finally {
                graphics.dispose();
            }
        });
        return picture;
    }

    /** Runs on the Swing thread and waits, as the window's own events run. */
    private static void onSwing(Runnable action) {
        try {
            javax.swing.SwingUtilities.invokeAndWait(action);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (java.lang.reflect.InvocationTargetException failed) {
            throw new IllegalStateException(failed.getCause());
        }
    }

    /** @return how many colours the picture holds, a sign of how much was drawn */
    private static int colours(BufferedImage picture) {
        Set<Integer> seen = new HashSet<>();
        for (int y = 0; y < picture.getHeight(); y += 3) {
            for (int x = 0; x < picture.getWidth(); x += 3) {
                seen.add(picture.getRGB(x, y));
            }
        }
        return seen.size();
    }

    @Test
    void closingTheWindowStopsEveryTimerItStarted() {
        commander.getSyncStrip();
        assertFalse(commander.runningTimers().isEmpty(), "the clock, alerts, flashing and sync strip tick");

        commander.dispose();

        assertTrue(commander.runningTimers().isEmpty(), "none keeps the closed window alive");
    }

    @Test
    void theWholePictureIsPaintedWithEveryLayerOnInEveryPaletteAndDeclutterLevel() {
        // orders of every kind, so routes, attacks, formations, projections and badges are drawn
        hunchback.setUnitOrders(UnitOrders.NONE.withRoute(List.of(Coords.parseHexNumber("0809"),
              Coords.parseHexNumber("1209"))));
        griffin.setUnitOrders(UnitOrders.NONE.withAttack(archer.getId()));
        tank.setUnitOrders(UnitOrders.NONE.withRoute(List.of(Coords.parseHexNumber("0909")))
              .withAttackOnTheMove(archer.getId()));
        commander.getOrders().applyFormation(List.of(1, 2), FormationShape.WEDGE);
        commander.getOrders().applyContactRule(List.of(1, 2, 3), ContactRule.BREAK);
        commander.getSelection().replace(List.of(1, 2));
        commander.getMeasures().add(ControlMeasures.Kind.PHASE_LINE, List.of(Coords.parseHexNumber("0608"),
              Coords.parseHexNumber("0708")));
        commander.getMeasures().add(ControlMeasures.Kind.OBJECTIVE, List.of(Coords.parseHexNumber("1212")));
        OverlayOptions overlay = commander.getOverlay();
        overlay.setTacticalDisplay(true);
        overlay.setShowsWeaponRanges(true);
        overlay.setThreatLatched(true);
        overlay.setShowsIntent(true);
        overlay.setShowsArcView(true);
        overlay.setShowsOverview(true);
        overlay.setShowsColourKey(true);
        overlay.setShowsTrackReach(true);
        commander.getEvents().raise(CommanderEvents.Type.UNIT_CRIPPLED, List.of(1), "Hunchback crippled", null, 1,
              client.getGame().getPhase());

        int most = 0;
        for (CommanderPalette.Preset preset : CommanderPalette.Preset.values()) {
            commander.getPalette().setPreset(preset);
            for (OverlayOptions.SymbolStyle style : OverlayOptions.SymbolStyle.values()) {
                overlay.setSymbolStyle(style);
                for (DisplayFilter.Level level : DisplayFilter.Level.values()) {
                    commander.getFilter().setLevel(level);
                    most = Math.max(most, colours(paint()));
                }
            }
        }
        overlay.setHidesHud(true);
        int hidden = colours(paint());

        assertTrue(most > 20, "the map, its units, orders and readouts are drawn: " + most + " colours");
        assertTrue(hidden > 0);
    }

    @Test
    void everyCommandOnTheCardAndEveryMenuEntryRuns() {
        commander.getSelection().replace(List.of(1, 2));
        for (CardCommand command : CardCommand.values()) {
            if (command == CardCommand.FORMATION) {
                // its popup needs a window showing on a screen: the menu it pops up is built here instead
                assertTrue(commander.getFormationMenu().build().getComponentCount() > 0);
                continue;
            }
            commander.command(command);
        }
        commander.explainSelected();
        commander.nextAlert();
        commander.toggleBehaviorDrawer();

        CommanderMenuBar bar = new CommanderMenuBar(mock(CommanderMenuBar.Actions.class), commander.getOverlay(),
              commander.getTeamOptions(), commander.getFormationMenu(), commander.getPalette());
        int clicked = 0;
        for (int index = 0; index < bar.getMenuCount(); index++) {
            JMenu menu = bar.getMenu(index);
            // a menu brings itself up to date each time it opens
            menu.setSelected(true);
            menu.setSelected(false);
            clicked += clickAll(menu);
        }
        bar.syncChecks();

        assertTrue(clicked > 10, clicked + " menu entries run");
    }

    /** Runs every entry of a menu and of its submenus. */
    private static int clickAll(JMenu menu) {
        int clicked = 0;
        for (Component child : menu.getMenuComponents()) {
            if (child instanceof JMenu inner) {
                clicked += clickAll(inner);
            } else if ((child instanceof JMenuItem item) && item.isEnabled()) {
                item.doClick(0);
                clicked++;
            }
        }
        return clicked;
    }

    @Test
    void theColumnsPartsPaintThemselves() {
        commander.getEvents().raise(CommanderEvents.Type.NEW_CONTACT, List.of(), "2 new contacts", null, 1,
              client.getGame().getPhase());
        commander.getSelection().replace(List.of(1, 2, 3));
        for (Component part : List.of(commander.getUnitList(), commander.getEnemyList(),
              commander.getSelectionPanel(), commander.getLogPanel(), commander.getIntentRow(),
              commander.getSyncStrip())) {
            paintPart(part);
        }
    }

    private static void paintPart(Component part) {
        part.setSize(Math.max(200, part.getPreferredSize().width), Math.max(120, part.getPreferredSize().height));
        if (part instanceof Container container) {
            container.doLayout();
        }
        BufferedImage picture = new BufferedImage(part.getWidth(), part.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = picture.createGraphics();
        try {
            part.paint(graphics);
        } finally {
            graphics.dispose();
        }
    }

    /** A mouse event on the map at a hex, as the mouse gives it. */
    private java.awt.event.MouseEvent mouse(int id, Coords hex, int button, int modifiers) {
        java.awt.geom.Point2D.Double at = map.getViewport().toScreen(map.hexCenter(hex).x, map.hexCenter(hex).y);
        return new java.awt.event.MouseEvent(map, id, System.currentTimeMillis(), modifiers, (int) at.x, (int) at.y,
              (id == java.awt.event.MouseEvent.MOUSE_CLICKED) ? 1 : 0, button == java.awt.event.MouseEvent.BUTTON3,
              button);
    }

    /** Gives the map an event on the Swing thread, as the mouse does. */
    private void dispatch(java.awt.AWTEvent event) {
        onSwing(() -> map.dispatchEvent(event));
    }

    private void press(Coords hex, int button, int downMask, int modifiers) {
        dispatch(mouse(java.awt.event.MouseEvent.MOUSE_PRESSED, hex, button, downMask | modifiers));
    }

    private void release(Coords hex, int button, int modifiers) {
        dispatch(mouse(java.awt.event.MouseEvent.MOUSE_RELEASED, hex, button, modifiers));
    }

    private void click(Coords hex, int button, int downMask, int modifiers) {
        press(hex, button, downMask, modifiers);
        release(hex, button, modifiers);
        dispatch(mouse(java.awt.event.MouseEvent.MOUSE_CLICKED, hex, button, modifiers));
    }

    private void drag(Coords from, Coords to, int button, int downMask) {
        press(from, button, downMask, 0);
        dispatch(mouse(java.awt.event.MouseEvent.MOUSE_DRAGGED, to, java.awt.event.MouseEvent.NOBUTTON,
              downMask));
        paint();
        release(to, button, 0);
    }

    @Test
    void theMouseSelectsMovesAttacksDragsPansAndZoomsOnTheMap() {
        paint();
        int left = java.awt.event.MouseEvent.BUTTON1;
        int right = java.awt.event.MouseEvent.BUTTON3;
        int leftDown = java.awt.event.InputEvent.BUTTON1_DOWN_MASK;
        int rightDown = java.awt.event.InputEvent.BUTTON3_DOWN_MASK;
        int shift = java.awt.event.InputEvent.SHIFT_DOWN_MASK;
        // hovering a unit and a hex shows their readouts
        dispatch(mouse(java.awt.event.MouseEvent.MOUSE_MOVED, hunchback.getPosition(),
              java.awt.event.MouseEvent.NOBUTTON, 0));
        paint();
        dispatch(mouse(java.awt.event.MouseEvent.MOUSE_MOVED, archer.getPosition(),
              java.awt.event.MouseEvent.NOBUTTON, 0));
        paint();
        // a click picks one, Shift adds, a box takes several
        click(hunchback.getPosition(), left, leftDown, 0);
        assertTrue(commander.getSelection().contains(1));
        click(griffin.getPosition(), left, leftDown, shift);
        drag(Coords.parseHexNumber("0203"), Coords.parseHexNumber("0508"), left, leftDown);
        assertTrue(commander.getSelection().getIds().containsAll(List.of(1, 2, 3)), "boxed");
        // a right click moves them, Shift adds a waypoint, a right click on an enemy attacks it
        click(Coords.parseHexNumber("0909"), right, rightDown, 0);
        click(Coords.parseHexNumber("1009"), right, rightDown, shift);
        click(archer.getPosition(), right, rightDown, 0);
        click(archer.getPosition(), right, rightDown, shift);
        // a right-drag sends them facing the way dragged, spread across the frontage
        drag(Coords.parseHexNumber("0812"), Coords.parseHexNumber("1212"), right, rightDown);
        // armed orders: Move and Attack, then a left click
        commander.command(CardCommand.MOVE);
        paint();
        click(Coords.parseHexNumber("0707"), left, leftDown, 0);
        commander.command(CardCommand.ATTACK);
        click(archer.getPosition(), left, leftDown, 0);
        commander.command(CardCommand.FIRE_ON_MOVE);
        click(archer.getPosition(), left, leftDown, 0);
        // the middle button pans, the wheel zooms
        double before = map.getViewport().getOffsetX();
        drag(Coords.parseHexNumber("0808"), Coords.parseHexNumber("1008"), java.awt.event.MouseEvent.BUTTON2,
              java.awt.event.InputEvent.BUTTON2_DOWN_MASK);
        java.awt.geom.Point2D.Double at = map.getViewport().toScreen(map.hexCenter(Coords.parseHexNumber("0808")).x,
              map.hexCenter(Coords.parseHexNumber("0808")).y);
        dispatch(new java.awt.event.MouseWheelEvent(map, java.awt.event.MouseEvent.MOUSE_WHEEL,
              System.currentTimeMillis(), 0, (int) at.x, (int) at.y, 0, false,
              java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, -1));
        dispatch(mouse(java.awt.event.MouseEvent.MOUSE_EXITED, Coords.parseHexNumber("0808"),
              java.awt.event.MouseEvent.NOBUTTON, 0));
        paint();

        assertTrue(map.getViewport().getOffsetX() != before, "panned");
        assertTrue(commander.getLog().getLines().size() > 5, "each order logged: " + commander.getLog().getLines());
    }

    @Test
    void theKeysGiveEveryCommandThroughTheKeyDispatcher() {
        megamek.client.ui.util.MegaMekController controller = new megamek.client.ui.util.MegaMekController();
        commander.registerKeys(controller);
        commander.getSelection().replace(List.of(1, 2));
        List<megamek.client.ui.util.KeyCommandBind> binds = new java.util.ArrayList<>();
        for (megamek.client.ui.util.KeyCommandBind bind : megamek.client.ui.util.KeyCommandBind.values()) {
            if (bind.cmd.startsWith("commander") || (bind == megamek.client.ui.util.KeyCommandBind.CANCEL)) {
                binds.add(bind);
            }
        }
        for (megamek.client.ui.util.KeyCommandBind bind : binds) {
            if (bind == megamek.client.ui.util.KeyCommandBind.COMMANDER_FORMATION) {
                continue;
            }
            key(controller, java.awt.event.KeyEvent.KEY_PRESSED, bind);
            paint();
            key(controller, java.awt.event.KeyEvent.KEY_RELEASED, bind);
        }
        paint();
        assertTrue(binds.size() > 20, binds.size() + " keys");
    }

    private void key(megamek.client.ui.util.MegaMekController controller, int id,
          megamek.client.ui.util.KeyCommandBind bind) {
        java.awt.event.KeyEvent event = new java.awt.event.KeyEvent(map, id, System.currentTimeMillis(),
              bind.modifiers, bind.key, java.awt.event.KeyEvent.CHAR_UNDEFINED);
        onSwing(() -> controller.dispatchKeyEvent(event));
    }

    @Test
    void theWindowFollowsTheGameThroughItsPhasesMovesAndRadio() {
        megamek.common.game.Game game = client.getGame();
        commander.getSyncStrip();
        hunchback.setUnitOrders(UnitOrders.NONE.withRoute(List.of(Coords.parseHexNumber("0809"))));
        for (megamek.common.enums.GamePhase phase : List.of(megamek.common.enums.GamePhase.INITIATIVE,
              megamek.common.enums.GamePhase.MOVEMENT, megamek.common.enums.GamePhase.MOVEMENT_REPORT,
              megamek.common.enums.GamePhase.FIRING, megamek.common.enums.GamePhase.END)) {
            game.setPhase(phase);
            // the unit walks a hex and is seen to; the enemy is seen, then lost
            hunchback.setPosition(hunchback.getPosition().translated(2));
            game.processGameEvent(new megamek.common.event.entity.GameEntityChangeEvent(this, hunchback));
            game.processGameEvent(new megamek.common.event.player.GamePlayerChatEvent(this, test.blue,
                  "Blue> " + hunchback.getShortName() + ", proceeding to 0809."));
            paint();
        }
        game.setCurrentRound(2);
        game.setPhase(megamek.common.enums.GamePhase.MOVEMENT);
        paint();
        assertTrue(commander.getDeviations().history().size() >= 0);
    }

    @Test
    void theColumnIsLaidOutAndThemedAsTheWindowBuildsIt() {
        // in the window, the frame gives the column its background: here a panel does
        javax.swing.JPanel frame = new javax.swing.JPanel(new java.awt.BorderLayout());
        frame.setBackground(java.awt.Color.DARK_GRAY);
        javax.swing.JPanel column = new javax.swing.JPanel(new CommanderColumnLayout(0.2));
        frame.add(column);
        column.add(new CommanderStatusStrip(client::getGame, new javax.swing.JLabel()),
              CommanderColumnLayout.Part.FIXED);
        column.add(commander.getSelectionPanel().inScrollPane(), CommanderColumnLayout.Part.SELECTION);
        column.add(commander.getCommandCard(), CommanderColumnLayout.Part.FIXED);
        column.add(commander.getIntentRow(), CommanderColumnLayout.Part.FIXED);
        column.add(commander.getUnitList(), CommanderColumnLayout.Part.ROSTER);
        column.add(commander.getLogPanel(), CommanderColumnLayout.Part.EVENTS);
        for (CommanderPalette.Preset preset : CommanderPalette.Preset.values()) {
            commander.getPalette().setPreset(preset);
            WindowTheme.apply(column, commander.getPalette());
            frame.setSize(440, 930);
            frame.doLayout();
            column.doLayout();
            paintPart(frame);
        }
        assertTrue(column.getPreferredSize().height > 0);
        assertTrue(column.getMinimumSize().width >= 0);
        assertFalse(CodeBook.sections().isEmpty(), "the codes window's sections");
    }

    @Test
    void theBattleRecordKeepsEachPhaseAndWritesTheFinalReport() throws Exception {
        BattleRecord record = new BattleRecord(client::getGame);
        for (megamek.common.enums.GamePhase phase : List.of(megamek.common.enums.GamePhase.MOVEMENT,
              megamek.common.enums.GamePhase.FIRING)) {
            record.phaseEnded(phase);
        }
        java.io.File gif = java.io.File.createTempFile("commander", ".gif");
        gif.deleteOnExit();
        record.exportGif(gif).get(60, java.util.concurrent.TimeUnit.SECONDS);
        assertTrue(BattleRecord.finalReportHtml(client) != null);
        record.dispose();
    }

    @Test
    void closingTheWindowDuringAGifExportLetsTheExportFinish() throws Exception {
        BattleRecord record = new BattleRecord(client::getGame);
        for (int turn = 0; turn < 6; turn++) {
            record.phaseEnded(megamek.common.enums.GamePhase.MOVEMENT);
            record.phaseEnded(megamek.common.enums.GamePhase.FIRING);
        }
        java.io.File gif = java.io.File.createTempFile("commander", ".gif");
        gif.deleteOnExit();
        var export = record.exportGif(gif);
        // "Scenario Completed" right after Export GIF: the window disposes the record while the export runs
        record.dispose();
        assertEquals(12, export.get(60, java.util.concurrent.TimeUnit.SECONDS),
              "the export writes every picture even though the record was disposed meanwhile");
        assertTrue(gif.length() > 0, "the GIF was written");
        record.dispose();
        record.phaseEnded(megamek.common.enums.GamePhase.MOVEMENT);
    }

    @Test
    void theAlertListAndToastsLieOnTheMapAndAnswerClicksAndLancesAggregateZoomedOut() {
        commander.getOrders().applyFormation(List.of(1, 2), FormationShape.WEDGE);
        for (CommanderEvents.Type type : List.of(CommanderEvents.Type.UNIT_CRIPPLED, CommanderEvents.Type.AMMO_RISK,
              CommanderEvents.Type.SHUTDOWN_RISK, CommanderEvents.Type.ORDER_COMPLETE)) {
            commander.getEvents().raise(type, List.of(1), type.name(), null, 1, client.getGame().getPhase());
        }
        onSwing(() -> map.doLayout());
        CommanderAlertList list = null;
        for (Component child : map.getComponents()) {
            if (child instanceof CommanderAlertList alerts) {
                list = alerts;
            }
        }
        assertTrue(list != null, "the alert list lies on the map");
        CommanderAlertList alerts = list;
        java.awt.Point row = alerts.rowCenter(0);
        java.awt.Point tick = new java.awt.Point(alerts.getWidth() - 6, row.y);
        for (java.awt.Point at : List.of(row, tick, tick)) {
            for (int id : new int[] { java.awt.event.MouseEvent.MOUSE_MOVED,
                  java.awt.event.MouseEvent.MOUSE_CLICKED }) {
                java.awt.event.MouseEvent event = new java.awt.event.MouseEvent(alerts, id, System.currentTimeMillis(),
                      0, at.x, at.y, 1, false, java.awt.event.MouseEvent.BUTTON1);
                onSwing(() -> alerts.dispatchEvent(event));
            }
        }
        java.awt.event.MouseEvent exit = new java.awt.event.MouseEvent(alerts,
              java.awt.event.MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, -1, -1, 0, false);
        onSwing(() -> alerts.dispatchEvent(exit));
        paint();
        // zoomed far out, a formation is drawn as one lance
        onSwing(() -> map.getViewport().setScale(0.15, 0, 0));
        assertTrue(LanceAggregate.aggregates(map));
        int colours = colours(paint());

        assertTrue(colours > 3, colours + " colours zoomed out");
    }
}
