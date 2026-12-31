/*
 * Copyright (C) 2023-2026 The MegaMek Team. All Rights Reserved.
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

package megamek.client.ui.clientGUI.audio;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.GUIPreferences;
import megamek.logging.MMLogger;

public class SoundManager implements AudioService {
    private static final MMLogger logger = MMLogger.create(SoundManager.class);

    private static final GUIPreferences GUIP = GUIPreferences.getInstance();

    private final Map<SoundType, Sound> sounds = new EnumMap<>(SoundType.class);
    private boolean closed;

    /**
     * Loads the sound files from the paths given in the client settings
     */
    @Override
    public synchronized void loadSoundFiles() {
        if (closed) {
            return;
        }

        releaseSounds();
        sounds.put(SoundType.BING_CHAT, new Sound(loadSoundClip(GUIP.getSoundBingFilenameChat())));
        sounds.put(SoundType.BING_MY_TURN, new Sound(loadSoundClip(GUIP.getSoundBingFilenameMyTurn())));
        sounds.put(SoundType.BING_OTHERS_TURN, new Sound(loadSoundClip(GUIP.getSoundBingFilenameOthersTurn())));
        sounds.put(SoundType.BING_PING, new Sound(loadSoundClip(GUIP.getSoundBingFilenamePing())));
        setVolume();
    }

    @Override
    public synchronized void close() {
        closed = true;
        releaseSounds();
    }

    private void releaseSounds() {
        sounds.values().forEach(Sound::close);
        sounds.clear();
    }

    /**
     * Starts playback of a sound if it has been loaded
     *
     * @param id - SoundType enum indicating which sound to play
     */
    @Override
    public void playSound(SoundType id) {
        boolean muted = switch (id) {
            case BING_CHAT -> GUIP.getSoundMuteChat();
            case BING_MY_TURN -> GUIP.getSoundMuteMyTurn();
            case BING_OTHERS_TURN -> GUIP.getSoundMuteOthersTurn();
            case BING_PING -> GUIP.getSoundMutePing();
        };
        if (!muted) {
            playSoundNoMute(id);
        }
    }

    /**
     * Starts playback of a sound if it has been loaded, with no mutes.
     *
     * @param id - SoundType enum indicating which sound to play
     */
    @Override
    public synchronized void playSoundNoMute(SoundType id) {
        Sound sound = sounds.get(id);
        if (sound != null) {
            sound.play();
        }
    }

    /**
     * Sets the output volume of all sounds that are loaded
     */
    @Override
    public synchronized void setVolume() {
        for (var sound : sounds.values()) {
            setVolume(sound);
        }
    }

    private @Nullable Clip loadSoundClip(@Nullable String filename) {
        if ((filename == null) || filename.isBlank()) {
            return null;
        }

        final File file = new File(filename);

        if (!file.exists()) {
            logger.error("{} {}", Messages.getString("SoundManager.failedToLoadAudioFile"), filename);
            return null;
        }

        Clip clip = null;
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(file)) {
            clip = AudioSystem.getClip();
            clip.open(ais);
            return clip;
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | IllegalArgumentException |
              IllegalStateException | SecurityException ex) {
            if (clip != null) {
                clip.close();
            }
            logger.error(ex, "SoundManager was unable to load the sound");
            return null;
        }
    }

    private void setVolume(final Sound sound) {
        final float volume = GUIP.getMasterVolume() / 100.0f;

        sound.setVolume(volume);
    }
}
