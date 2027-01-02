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

import java.awt.GridLayout;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.AbstractButton;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;

import megamek.client.ui.Messages;
import megamek.client.ui.util.UIUtil;
import megamek.client.ui.widget.MegaMekButton;
import megamek.client.ui.widget.SkinSpecification;

/**
 * The Commander window's command card: a small grid of the orders the player gives the selected units, each button
 * showing its key, as RTS command cards do, so the button teaches the key that bypasses it. Right-clicking the map
 * still moves and attacks at once; the card's Move and Attack arm the next left click instead.
 *
 * <p>Only the buttons live here; what each does is the window's to decide.</p>
 */
public final class CommanderCommandCard extends JPanel {

    private final Map<CardCommand, AbstractButton> buttons = new EnumMap<>(CardCommand.class);

    /**
     * @param onCommand called with the command a button gives
     */
    public CommanderCommandCard(Consumer<CardCommand> onCommand) {
        super(new GridLayout(0, 4, 2, 2));
        setName("commanderCommandCard");
        for (CardCommand command : CardCommand.values()) {
            if (!command.isOnCard()) {
                continue;
            }
            MegaMekButton button = new MegaMekButton(command.buttonText(),
                  SkinSpecification.UIComponents.PhaseDisplayButton.getComp());
            button.setToolTipText(command.tooltip());
            button.setFocusable(false);
            button.setName((command == CardCommand.FORMATION) ? "commanderFormationButton"
                  : "commanderCard-" + command.name());
            // Shift is Attack's modifier: a Shift-click on it gives fire on the move, as Shift+A does
            button.addActionListener(event -> onCommand.accept(((command == CardCommand.ATTACK)
                  && ((event.getModifiers() & java.awt.event.ActionEvent.SHIFT_MASK) != 0))
                  ? CardCommand.FIRE_ON_MOVE : command));
            buttons.put(command, button);
            add(button);
        }
        setPreferredSize(UIUtil.scaleForGUI(400, 2 * 40));
    }

    /** Staging: orders held and drawn dashed until Go sends them all. */
    public interface Staging {
        /** @param staging {@code true} to hold orders until Go */
        void staging(boolean staging);

        /** @return {@code true} while orders are held */
        boolean isStaging();

        /** Sends every held order. */
        void go();

        /** @return how many orders are held */
        int staged();
    }

    private Staging staging;
    private MegaMekButton stageButton;
    private MegaMekButton goButton;

    /**
     * Adds Stage and Go to the card, after the orders: Stage holds the orders given from now on, drawn dashed; Go
     * sends them all at once.
     *
     * @param staging what the two buttons do
     */
    public void addStaging(Staging staging) {
        this.staging = staging;
        stageButton = new MegaMekButton("", SkinSpecification.UIComponents.PhaseDisplayButton.getComp());
        stageButton.setName("commanderStage");
        stageButton.setToolTipText(Messages.getString("Commander.intent.stage.tooltip"));
        stageButton.setFocusable(false);
        stageButton.addActionListener(event -> {
            staging.staging(!staging.isStaging());
            refreshStaging();
        });
        goButton = new MegaMekButton("", SkinSpecification.UIComponents.PhaseDisplayButton.getComp());
        goButton.setName("commanderGo");
        goButton.setToolTipText(Messages.getString("Commander.intent.go.tooltip"));
        goButton.setFocusable(false);
        goButton.addActionListener(event -> {
            staging.go();
            refreshStaging();
        });
        add(stageButton);
        add(goButton);
        setPreferredSize(UIUtil.scaleForGUI(400, 3 * 40));
        refreshStaging();
        revalidate();
    }

    /** Brings Stage's state and Go's count up to date. */
    public void refreshStaging() {
        if (staging == null) {
            return;
        }
        stageButton.setText(Messages.getString(staging.isStaging() ? "Commander.card.stageOn"
              : "Commander.card.stageOff"));
        int held = staging.staged();
        goButton.setText(Messages.getString("Commander.intent.go", held,
              CardCommand.keyText(megamek.client.ui.util.KeyCommandBind.COMMANDER_GO)));
        goButton.setEnabled(held > 0);
    }

    /**
     * @param command a command
     *
     * @return its button
     */
    public AbstractButton button(CardCommand command) {
        return buttons.get(command);
    }

    /**
     * Shows a menu under one of the card's buttons, such as the formation menu under Formation.
     *
     * @param command the button
     * @param menu    the menu
     */
    public void showMenu(CardCommand command, JPopupMenu menu) {
        AbstractButton button = buttons.get(command);
        menu.show(button, 0, button.getHeight());
    }
}
