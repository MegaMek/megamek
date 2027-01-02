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
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;

import jakarta.annotation.Nullable;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.client.bot.princess.BehaviorSettingsFactory;
import megamek.client.bot.princess.ChatCommands;
import megamek.client.bot.princess.Princess;
import megamek.client.ui.Messages;

/**
 * The behaviour drawer, at the right of the map: the side's bot, its behaviour preset and the five dials CASPAR plays by
 * - caution, avoidance, aggression, mutual support and bravery - each a slider from 0 to 10 showing the bot's own value.
 * Only these, which CASPAR honours, are offered. A change goes to the bot as its own behaviour command, as the Set
 * Behavior menu sends it.
 */
public final class CommanderBehaviorDrawer extends JPanel {

    /** The dials, by their command, with their bundle keys. */
    static final Map<ChatCommands, String> DIALS = new LinkedHashMap<>();

    static {
        DIALS.put(ChatCommands.CAUTION, "Bot.commands.caution");
        DIALS.put(ChatCommands.AVOID, "Bot.commands.avoid");
        DIALS.put(ChatCommands.AGGRESSION, "Bot.commands.aggression");
        DIALS.put(ChatCommands.MUTUAL_SUPPORT, "Bot.commands.mutualSupport");
        DIALS.put(ChatCommands.BRAVERY, "Bot.commands.bravery");
    }

    private final Supplier<Princess> bot;
    private final Consumer<String> chat;
    private final JLabel title = new JLabel();
    private final Map<ChatCommands, JSlider> sliders = new LinkedHashMap<>();
    private final JComboBox<String> preset = new JComboBox<>();
    private boolean filling;

    /**
     * @param bot  the bot that plays the side, or {@code null} when it does not run in this program
     * @param chat sends a chat line
     */
    public CommanderBehaviorDrawer(Supplier<Princess> bot, Consumer<String> chat) {
        super(new BorderLayout(4, 4));
        this.bot = bot;
        this.chat = chat;
        setName("commanderBehaviorDrawer");
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(
              Messages.getString("Commander.drawer.title")), BorderFactory.createEmptyBorder(2, 4, 4, 4)));
        add(title, BorderLayout.NORTH);
        JPanel dials = new JPanel(new GridLayout(0, 1, 2, 2));
        for (String name : BehaviorSettingsFactory.getInstance().getBehaviorNameList()) {
            preset.addItem(name);
        }
        preset.setName("commanderDrawerPreset");
        preset.setFocusable(false);
        preset.addActionListener(event -> {
            if (!filling && (preset.getSelectedItem() != null)) {
                send(ChatCommands.BEHAVIOR, String.valueOf(preset.getSelectedItem()));
            }
        });
        dials.add(new JLabel(Messages.getString("Commander.drawer.preset")));
        dials.add(preset);
        for (Map.Entry<ChatCommands, String> dial : DIALS.entrySet()) {
            JSlider slider = new JSlider(0, 10, 5);
            slider.setName("commanderDrawer-" + dial.getKey().name());
            slider.setMajorTickSpacing(5);
            slider.setMinorTickSpacing(1);
            slider.setPaintTicks(true);
            slider.setSnapToTicks(true);
            slider.setFocusable(false);
            JLabel label = new JLabel();
            slider.addChangeListener(event -> {
                label.setText(Messages.getString("Commander.drawer.dial", Messages.getString(dial.getValue()),
                      slider.getValue()));
                if (!filling && !slider.getValueIsAdjusting()) {
                    send(dial.getKey(), String.valueOf(slider.getValue()));
                }
            });
            sliders.put(dial.getKey(), slider);
            dials.add(label);
            dials.add(slider);
        }
        add(dials, BorderLayout.CENTER);
        JButton close = new JButton(Messages.getString("Commander.alerts.close"));
        close.setFocusable(false);
        close.addActionListener(event -> setVisible(false));
        add(close, BorderLayout.SOUTH);
        refresh();
    }

    /** @return the slider of a dial, for the checks */
    public JSlider slider(ChatCommands dial) {
        return sliders.get(dial);
    }

    /** Reads the bot's values again into the drawer. */
    public void refresh() {
        Princess playing = bot.get();
        filling = true;
        try {
            if (playing == null) {
                title.setText(Messages.getString("Commander.drawer.noBot"));
                setControlsEnabled(false);
                return;
            }
            setControlsEnabled(true);
            BehaviorSettings settings = playing.getBehaviorSettings();
            title.setText(Messages.getString("Commander.drawer.bot", playing.getName(), settings.getDescription()));
            preset.setSelectedItem(settings.getDescription());
            sliders.get(ChatCommands.CAUTION).setValue(settings.getFallShameIndex());
            sliders.get(ChatCommands.AVOID).setValue(settings.getSelfPreservationIndex());
            sliders.get(ChatCommands.AGGRESSION).setValue(settings.getHyperAggressionIndex());
            sliders.get(ChatCommands.MUTUAL_SUPPORT).setValue(settings.getMutualSupportIndex());
            sliders.get(ChatCommands.BRAVERY).setValue(settings.getBraveryIndex());
        } finally {
            filling = false;
        }
    }

    private void setControlsEnabled(boolean enabled) {
        preset.setEnabled(enabled);
        sliders.values().forEach(slider -> slider.setEnabled(enabled));
    }

    /** Sends a behaviour command to the bot, as the Set Behavior menu does. */
    private void send(ChatCommands command, @Nullable String value) {
        Princess playing = bot.get();
        if (playing != null) {
            chat.accept(commandLine(playing.getName(), command, value));
        }
    }

    /**
     * @return the chat line that gives a bot a behaviour command, such as "Blue: ag : 7"
     */
    static String commandLine(String botName, ChatCommands command, @Nullable String value) {
        return botName + ": " + command.getAbbreviation() + ((value != null) ? " : " + value : "");
    }
}
