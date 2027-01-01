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

import java.awt.Component;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

import megamek.client.ui.Messages;
import megamek.client.ui.util.KeyCommandBind;

/**
 * The Commander window's menu bar, so every command and switch can be found without knowing its key: File for the
 * game's record once it is over (the GIF of the battle, the final report), View for what the map shows (the team
 * readout's parts, weapon ranges, enemy threat, the tactical display), and Command for every order the command card
 * and the keys give.
 *
 * <p>Each entry shows its key but does not bind it: the keys stay in {@link KeyCommandBind}, where players change
 * them, so a key never acts twice. Only the menus live here; what each entry does is the window's.</p>
 */
public final class CommanderMenuBar extends JMenuBar {

    /**
     * What the menus do; the Commander window supplies it.
     */
    public interface Actions {
        /** Orders the selected units as a command card button does. */
        void command(CardCommand command);

        /** Pauses the game, or lets it go on. */
        void pauseOrContinue();

        /** Selects all the units the player orders. */
        void selectAll();

        /** Clears the selection. */
        void clearSelection();

        /** Asks where to save the GIF of the battle, and saves it. */
        void exportGif();

        /** Prints the battle's final report. */
        void printFinalReport();

        /** @return {@code true} once the game is over, when its record can be saved */
        boolean isGameOver();

        /** @return {@code true} while the game is paused */
        boolean isPaused();

        /** Opens the alert settings. */
        default void alertSettings() {}

        /** Opens the layer manager. */
        default void layers() {}

        /** Opens the Codes window. */
        default void codes() {}

        /** Opens the after-action view. */
        default void afterAction() {}

        /** @param kind starts drawing a control measure of this kind */
        default void drawMeasure(ControlMeasures.Kind kind) {}

        /** @return the control measures drawn, offered as targets */
        default java.util.List<ControlMeasures.Measure> measures() {
            return java.util.List.of();
        }

        /** @param measure sends the selected units to it */
        default void toMeasure(ControlMeasures.Measure measure) {}

        /** Prepares an order on an area of interest. */
        default void prepareTrigger() {}

        /** Takes every control measure off the map. */
        default void clearMeasures() {}

        /** Sends the staged orders. */
        default void go() {}

        /** Explains why the selected unit does what it does. */
        default void why() {}
    }

    private final Actions actions;
    private final OverlayOptions overlay;
    private final TeamReadoutOptions team;
    private final CommanderPalette palette;

    /**
     * @param actions       what the entries do
     * @param overlay       what the map draws
     * @param team          which parts of the team readout are shown
     * @param formationMenu the formation menu, the same as the Formation button's
     * @param palette       the window's colours, chosen in View, Palette
     */
    public CommanderMenuBar(Actions actions, OverlayOptions overlay, TeamReadoutOptions team,
          CommanderFormationMenu formationMenu, CommanderPalette palette) {
        this.actions = actions;
        this.palette = palette;
        this.overlay = overlay;
        this.team = team;
        setName("commanderMenuBar");
        add(fileMenu());
        add(viewMenu());
        add(commandMenu(formationMenu));
        add(displayMenu());
    }

    private JMenu fileMenu() {
        JMenu file = new JMenu(Messages.getString("Commander.menu.file"));
        file.setName("commanderMenuFile");
        JMenuItem gif = new JMenuItem(Messages.getString("Commander.menu.exportGif"));
        gif.setName("commanderExportGif");
        gif.addActionListener(event -> actions.exportGif());
        JMenuItem report = new JMenuItem(Messages.getString("Commander.menu.printReport"));
        report.setName("commanderPrintReport");
        report.addActionListener(event -> actions.printFinalReport());
        JMenuItem afterAction = new JMenuItem(Messages.getString("Commander.menu.afterAction"));
        afterAction.setName("commanderAfterAction");
        afterAction.addActionListener(event -> actions.afterAction());
        file.add(afterAction);
        file.addSeparator();
        file.add(gif);
        file.add(report);
        // the record is the whole battle: it is ready once the game is over
        refreshOnOpen(file, () -> {
            boolean over = actions.isGameOver();
            for (JMenuItem item : new JMenuItem[] { gif, report }) {
                item.setEnabled(over);
                item.setToolTipText(over ? null : Messages.getString("Commander.menu.atTheEnd"));
            }
        });
        return file;
    }

    private JMenu viewMenu() {
        JMenu view = new JMenu(Messages.getString("Commander.menu.view"));
        view.setName("commanderMenuView");
        JMenu myTeam = new JMenu(Messages.getString("Commander.menu.myTeam"));
        myTeam.setName("commanderMenuMyTeam");
        JCheckBoxMenuItem plan = check("commanderViewPlan", Messages.getString("Commander.menu.plan"),
              team::showsPlan, team::setShowsPlan);
        if (!team.isDebugEnabled()) {
            // the bot's plan is a debug view: shown, so it can be found, but only usable while debugging
            plan.setEnabled(false);
            plan.setToolTipText(Messages.getString("Commander.menu.plan.debugOnly",
                  TeamReadoutOptions.DEBUG_PROPERTY));
        }
        myTeam.add(plan);
        myTeam.add(check("commanderViewOrders", Messages.getString("Commander.menu.standingOrders"),
              team::showsStandingOrders, team::setShowsStandingOrders));
        myTeam.add(check("commanderViewBehaviors", Messages.getString("Commander.menu.behaviors"),
              team::showsBehaviors, team::setShowsBehaviors));
        view.add(myTeam);
        view.addSeparator();
        view.add(check("commanderViewRanges", Messages.getString("Commander.menu.ownRanges",
              CardCommand.keyText(KeyCommandBind.COMMANDER_OWN_RANGES)),
              overlay::showsWeaponRanges, overlay::setShowsWeaponRanges));
        view.add(check("commanderViewThreat", Messages.getString("Commander.menu.threat",
              CardCommand.keyText(KeyCommandBind.COMMANDER_THREAT)), overlay::isThreatLatched,
              overlay::setThreatLatched));
        view.add(check("commanderViewTactical", Messages.getString("Commander.tactical.toggle"),
              overlay::isTacticalDisplay, overlay::setTacticalDisplay));
        view.addSeparator();
        JMenuItem alerts = new JMenuItem(Messages.getString("Commander.menu.alerts"));
        alerts.setName("commanderViewAlerts");
        alerts.addActionListener(event -> actions.alertSettings());
        view.add(alerts);
        view.add(check("commanderViewSyncStrip", Messages.getString("Commander.menu.syncStrip"),
              overlay::showsSyncStrip, overlay::setShowsSyncStrip));
        refreshOnOpen(view, this::syncChecks);
        return view;
    }

    /** The Display menu: the palette, the symbols, the layers and what the map draws over itself. */
    private JMenu displayMenu() {
        JMenu display = new JMenu(Messages.getString("Commander.menu.display"));
        display.setName("commanderMenuDisplay");
        // the colours: a few named sets rather than colour pickers, so the meanings stay as they are
        JMenuItem heading = new JMenuItem(Messages.getString("Commander.menu.palette"));
        heading.setEnabled(false);
        display.add(heading);
        javax.swing.ButtonGroup choice = new javax.swing.ButtonGroup();
        List<javax.swing.JRadioButtonMenuItem> presets = new java.util.ArrayList<>();
        for (CommanderPalette.Preset preset : CommanderPalette.Preset.values()) {
            javax.swing.JRadioButtonMenuItem item = new javax.swing.JRadioButtonMenuItem(preset.displayName(),
                  palette.getPreset() == preset);
            item.setName("commanderPalette-" + preset.name());
            item.addActionListener(event -> palette.setPreset(preset));
            choice.add(item);
            presets.add(item);
            display.add(item);
        }
        refreshOnOpen(display, () -> presets.forEach(item -> item.setSelected(("commanderPalette-"
              + palette.getPreset().name()).equals(item.getName()))));
        // the units' symbols: the map's own counters or military symbols, whatever the palette
        display.addSeparator();
        JMenuItem symbolsHeading = new JMenuItem(Messages.getString("Commander.menu.symbols"));
        symbolsHeading.setEnabled(false);
        display.add(symbolsHeading);
        javax.swing.ButtonGroup symbolChoice = new javax.swing.ButtonGroup();
        List<javax.swing.JRadioButtonMenuItem> styles = new java.util.ArrayList<>();
        for (OverlayOptions.SymbolStyle style : OverlayOptions.SymbolStyle.values()) {
            javax.swing.JRadioButtonMenuItem item = new javax.swing.JRadioButtonMenuItem(style.displayName(),
                  overlay.getSymbolStyle() == style);
            item.setName("commanderSymbols-" + style.name());
            item.addActionListener(event -> overlay.setSymbolStyle(style));
            symbolChoice.add(item);
            styles.add(item);
            display.add(item);
        }
        refreshOnOpen(display, () -> styles.forEach(item -> item.setSelected(("commanderSymbols-"
              + overlay.getSymbolStyle().name()).equals(item.getName()))));
        JMenuItem codes = new JMenuItem(Messages.getString("Commander.menu.codes"));
        codes.setName("commanderViewCodes");
        codes.addActionListener(event -> actions.codes());
        display.add(codes);
        JMenuItem layers = new JMenuItem(Messages.getString("Commander.menu.layers",
              CardCommand.keyText(KeyCommandBind.COMMANDER_DECLUTTER)));
        layers.setName("commanderViewLayers");
        layers.addActionListener(event -> actions.layers());
        display.add(layers);
        display.add(check("commanderViewArcs", Messages.getString("Commander.arc.toggle"), overlay::showsArcView,
              overlay::setShowsArcView));
        display.add(check("commanderViewOverview", Messages.getString("Commander.menu.overview"),
              overlay::showsOverview, overlay::setShowsOverview));
        display.add(check("commanderViewHideHud", Messages.getString("Commander.menu.hideHud",
              CardCommand.keyText(KeyCommandBind.COMMANDER_HIDE_HUD)), overlay::hidesHud, overlay::setHidesHud));
        display.add(check("commanderViewColourKey", Messages.getString("Commander.menu.colourKey",
              CardCommand.keyText(KeyCommandBind.COMMANDER_COLOUR_KEY)), overlay::showsColourKey,
              overlay::setShowsColourKey));
        refreshOnOpen(display, this::syncChecks);
        return display;
    }

    private JMenu commandMenu(CommanderFormationMenu formationMenu) {
        JMenu command = new JMenu(Messages.getString("Commander.menu.command"));
        command.setName("commanderMenuCommand");
        refreshOnOpen(command, () -> {
            command.removeAll();
            for (CardCommand order : CardCommand.values()) {
                if (order == CardCommand.FORMATION) {
                    JMenu formation = new JMenu(Messages.getString("Commander.formation.button"));
                    formation.setName("commanderMenuFormation");
                    for (Component entry : formationMenu.build().getComponents()) {
                        formation.add(entry);
                    }
                    command.add(formation);
                } else {
                    command.add(CommanderContextMenu.item("commanderMenu-" + order.name(),
                          CommanderContextMenu.stripKey(order), order.keyText(), true,
                          () -> actions.command(order)));
                }
            }
            command.addSeparator();
            // control measures: drawn on the map, then used as order targets
            for (ControlMeasures.Kind kind : ControlMeasures.Kind.values()) {
                command.add(CommanderContextMenu.item("commanderDraw-" + kind.name(),
                      Messages.getString("Commander.menu.draw", kind.displayName()), "", true,
                      () -> actions.drawMeasure(kind)));
            }
            for (ControlMeasures.Measure measure : actions.measures()) {
                command.add(CommanderContextMenu.item("commanderSendTo-" + measure.id(), Messages.getString(
                      "Commander.menu.sendTo", Messages.getString("Commander.context.toMeasure."
                            + measure.kind().name(), measure.name())), "", true, () -> actions.toMeasure(measure)));
            }
            command.add(CommanderContextMenu.item("commanderTrigger", Messages.getString("Commander.menu.trigger"),
                  "", true, actions::prepareTrigger));
            command.add(CommanderContextMenu.item("commanderClearMeasures",
                  Messages.getString("Commander.menu.clearMeasures"), "", true, actions::clearMeasures));
            command.addSeparator();
            command.add(CommanderContextMenu.item("commanderMenuGo", Messages.getString("Commander.menu.go"),
                  CardCommand.keyText(KeyCommandBind.COMMANDER_GO), true, actions::go));
            command.add(CommanderContextMenu.item("commanderMenuWhy", Messages.getString("Commander.menu.why",
                  CardCommand.keyText(KeyCommandBind.COMMANDER_WHY)), "", true, actions::why));
            command.addSeparator();
            command.add(CommanderContextMenu.item("commanderMenuSelectAll",
                  Messages.getString("Commander.menu.selectAll"), "", true, actions::selectAll));
            command.add(CommanderContextMenu.item("commanderMenuClear",
                  Messages.getString("Commander.menu.clearSelection"),
                  CardCommand.keyText(KeyCommandBind.CANCEL), true, actions::clearSelection));
            command.addSeparator();
            command.add(CommanderContextMenu.item("commanderMenuPause", Messages.getString(actions.isPaused()
                  ? "Commander.menu.continue" : "Commander.menu.pause"), Messages.getString("Commander.menu.space"),
                  true, actions::pauseOrContinue));
        });
        return command;
    }

    private static JCheckBoxMenuItem check(String name, String text, BooleanSupplier isOn,
          java.util.function.Consumer<Boolean> set) {
        JCheckBoxMenuItem item = new JCheckBoxMenuItem(text, isOn.getAsBoolean());
        item.setName(name);
        item.addActionListener(event -> set.accept(item.isSelected()));
        return item;
    }

    /** Brings a menu up to date each time it opens, and its check boxes with the switches set elsewhere. */
    private void refreshOnOpen(JMenu menu, Runnable refresh) {
        menu.addMenuListener(new MenuListener() {
            @Override
            public void menuSelected(MenuEvent event) {
                refresh.run();
            }

            @Override
            public void menuDeselected(MenuEvent event) {}

            @Override
            public void menuCanceled(MenuEvent event) {}
        });
    }

    /**
     * Sets the View menu's check boxes from the switches, which the bar above the map and the keys also set.
     */
    public void syncChecks() {
        syncChecks(this);
    }

    private void syncChecks(java.awt.Container container) {
        for (Component child : (container instanceof JMenu menu) ? menu.getMenuComponents()
              : container.getComponents()) {
            if (child instanceof JCheckBoxMenuItem item) {
                item.setSelected(switch (String.valueOf(item.getName())) {
                    case "commanderViewPlan" -> team.showsPlan();
                    case "commanderViewOrders" -> team.showsStandingOrders();
                    case "commanderViewBehaviors" -> team.showsBehaviors();
                    case "commanderViewRanges" -> overlay.showsWeaponRanges();
                    case "commanderViewThreat" -> overlay.isThreatLatched();
                    case "commanderViewTactical" -> overlay.isTacticalDisplay();
                    case "commanderViewColourKey" -> overlay.showsColourKey();
                    case "commanderViewSyncStrip" -> overlay.showsSyncStrip();
                    case "commanderViewArcs" -> overlay.showsArcView();
                    case "commanderViewOverview" -> overlay.showsOverview();
                    case "commanderViewHideHud" -> overlay.hidesHud();
                    default -> item.isSelected();
                });
            } else if (child instanceof java.awt.Container inner) {
                syncChecks(inner);
            }
        }
    }
}
