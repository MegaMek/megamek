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

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

import megamek.client.ui.Messages;
import megamek.common.orders.ContactRule;

/**
 * The intent and rules of engagement row under the command card: the force's purpose and end state, the losses at
 * which it withdraws, the contact rule as weapons free, tight or hold, and staging - orders given while Stage is on are
 * the commander's own; staging and Go are orders, and are on the command card.
 */
public final class CommanderIntentRow extends JPanel {

    /** What the row's controls do. */
    public interface Actions {
        /** @param rule the force's contact rule, chosen */
        void contactRule(ContactRule rule);
    }

    private final Actions actions;

    /** How long after the last key the note is kept. */
    static final int NOTE_KEPT_AFTER_MILLIS = 1000;

    /**
     * @param intent  the commander's intent, which the row sets
     * @param actions what the contact rule does
     */
    public CommanderIntentRow(CommanderIntent intent, Actions actions) {
        super(new GridBagLayout());
        this.actions = actions;
        setName("commanderIntentRow");
        setBorder(BorderFactory.createTitledBorder(Messages.getString("Commander.intent.title")));
        GridBagConstraints at = new GridBagConstraints();
        at.insets = new Insets(1, 3, 1, 3);
        at.anchor = GridBagConstraints.WEST;
        at.fill = GridBagConstraints.HORIZONTAL;
        at.gridy = 0;
        at.gridx = 0;
        add(new JLabel(Messages.getString("Commander.intent.purpose")), at);
        // the purpose sets CASPAR's behaviour dials; the end state shifts them
        JComboBox<CommanderIntent.Purpose> purpose = new JComboBox<>(CommanderIntent.Purpose.values());
        purpose.setName("commanderIntentPurpose");
        purpose.setFocusable(false);
        purpose.setSelectedItem(intent.getPurposeChoice());
        purpose.setRenderer(renderer(CommanderIntent.Purpose::displayName, CommanderIntent.Purpose::tooltip));
        purpose.setToolTipText(Messages.getString("Commander.intent.purpose.tooltip"));
        purpose.addActionListener(event -> intent.setPurposeChoice((CommanderIntent.Purpose)
              purpose.getSelectedItem()));
        at.gridx = 1;
        at.weightx = 1;
        add(purpose, at);
        at.gridy = 1;
        at.gridx = 0;
        at.weightx = 0;
        add(new JLabel(Messages.getString("Commander.intent.endState")), at);
        JComboBox<CommanderIntent.EndState> endState = new JComboBox<>(CommanderIntent.EndState.values());
        endState.setName("commanderIntentEndState");
        endState.setFocusable(false);
        endState.setSelectedItem(intent.getEndStateChoice());
        endState.setRenderer(renderer(CommanderIntent.EndState::displayName, CommanderIntent.EndState::tooltip));
        endState.setToolTipText(Messages.getString("Commander.intent.endState.tooltip"));
        endState.addActionListener(event -> intent.setEndStateChoice((CommanderIntent.EndState)
              endState.getSelectedItem()));
        at.gridx = 1;
        at.weightx = 1;
        add(endState, at);
        at.gridy = 2;
        at.gridx = 0;
        at.weightx = 0;
        add(new JLabel(Messages.getString("Commander.intent.note")), at);
        JTextField note = new JTextField(intent.getPurpose(), 18);
        note.setName("commanderIntentNote");
        note.setToolTipText(Messages.getString("Commander.intent.note.tooltip"));
        note.addActionListener(event -> intent.setPurpose(note.getText()));
        // kept a moment after the typing stops, as well as on Enter or leaving the field: an edit is never lost
        javax.swing.Timer keep = new javax.swing.Timer(NOTE_KEPT_AFTER_MILLIS,
              event -> intent.setPurpose(note.getText()));
        keep.setRepeats(false);
        note.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent event) {
                keep.restart();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent event) {
                keep.restart();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent event) {
                keep.restart();
            }
        });
        note.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent event) {
                intent.setPurpose(note.getText());
            }
        });
        at.gridx = 1;
        at.weightx = 1;
        add(note, at);
        at.weightx = 0;
        // the loss threshold and the contact rule, each on its own line as the purpose is: on one line the column cut
        // the contact rule off
        at.gridy = 3;
        at.gridx = 0;
        add(new JLabel(Messages.getString("Commander.intent.losses")), at);
        JComboBox<String> losses = new JComboBox<>();
        for (int percent : CommanderIntent.THRESHOLDS) {
            losses.addItem((percent == 0) ? Messages.getString("Commander.intent.losses.none")
                  : Messages.getString("Commander.intent.losses.percent", percent));
        }
        losses.setName("commanderIntentLosses");
        losses.setToolTipText(Messages.getString("Commander.intent.losses.tooltip"));
        losses.setSelectedIndex(Math.max(0, CommanderIntent.THRESHOLDS.indexOf(intent.getLossThreshold())));
        losses.setFocusable(false);
        losses.addActionListener(event -> intent.setLossThreshold(CommanderIntent.THRESHOLDS.get(
              losses.getSelectedIndex())));
        at.gridx = 1;
        at.weightx = 1;
        add(losses, at);
        at.gridy = 4;
        at.gridx = 0;
        at.weightx = 0;
        add(new JLabel(Messages.getString("Commander.intent.contactRule")), at);
        JComboBox<ContactRule> contact = new JComboBox<>(new ContactRule[] { ContactRule.BREAK,
                                                                             ContactRule.TURN_AND_FIRE,
                                                                             ContactRule.HOLD });
        contact.setName("commanderIntentContactRule");
        contact.setFocusable(false);
        contact.setSelectedItem(intent.getContactRule());
        contact.setRenderer(renderer((ContactRule rule) -> Messages.getString("Commander.intent.roe." + rule.name()),
              (ContactRule rule) -> Messages.getString("Commander.intent.roe." + rule.name() + ".tooltip")));
        contact.setToolTipText(Messages.getString("Commander.intent.roe."
              + intent.getContactRule().name() + ".tooltip"));
        contact.addActionListener(event -> {
            ContactRule rule = (ContactRule) contact.getSelectedItem();
            if ((rule != null) && (rule != intent.getContactRule())) {
                contact.setToolTipText(Messages.getString("Commander.intent.roe." + rule.name() + ".tooltip"));
                intent.setContactRule(rule);
                actions.contactRule(rule);
            }
        });
        at.gridx = 1;
        at.weightx = 1;
        add(contact, at);
        at.weightx = 0;
    }

    /** A list cell showing a choice's name, with its tooltip. */
    private static <T> javax.swing.ListCellRenderer<Object> renderer(java.util.function.Function<T, String> name,
          java.util.function.Function<T, String> tooltip) {
        return new javax.swing.DefaultListCellRenderer() {
            @Override
            @SuppressWarnings("unchecked")
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                  boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, (value == null) ? ""
                      : name.apply((T) value), index, isSelected, cellHasFocus);
                label.setToolTipText((value == null) ? null : tooltip.apply((T) value));
                return label;
            }
        };
    }


}
