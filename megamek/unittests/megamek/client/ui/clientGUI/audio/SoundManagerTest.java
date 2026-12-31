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
package megamek.client.ui.clientGUI.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;

import megamek.client.ui.clientGUI.GUIPreferences;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class SoundManagerTest {
    private final List<Clip> clips = new ArrayList<>();

    private void mockStreams(MockedStatic<AudioSystem> audio) {
        audio.when(() -> AudioSystem.getAudioInputStream(any(File.class)))
              .thenAnswer(invocation -> mock(AudioInputStream.class));
    }

    private Clip newClip() {
        Clip clip = mock(Clip.class);
        clips.add(clip);
        return clip;
    }

    @Test
    void reloadReleasesOldClipsAndShutdownIgnoresLateCallbacks() {
        try (MockedStatic<AudioSystem> audio = mockStatic(AudioSystem.class)) {
            mockStreams(audio);
            audio.when(AudioSystem::getClip).thenAnswer(invocation -> newClip());
            SoundManager manager = new SoundManager();
            manager.playSoundNoMute(SoundType.BING_CHAT);
            manager.loadSoundFiles();
            assertEquals(4, clips.size());
            List<Clip> original = List.copyOf(clips);

            manager.loadSoundFiles();
            original.forEach(clip -> verify(clip).close());
            manager.playSoundNoMute(SoundType.BING_PING);
            verify(clips.getLast()).start();
            verify(original.getLast(), never()).start();

            manager.close();
            manager.close();
            manager.loadSoundFiles();
            manager.setVolume();
            manager.playSound(SoundType.BING_PING);
            manager.playSoundNoMute(SoundType.BING_PING);
            assertEquals(8, clips.size());
            clips.forEach(clip -> verify(clip).close());
            verify(clips.getLast()).start();
        }
    }

    @Test
    void failedOpenClosesTheAcquiredLineAndLeavesOtherSoundsUsable() throws Exception {
        Clip failed = mock(Clip.class);
        doThrow(new LineUnavailableException()).when(failed).open(any(AudioInputStream.class));
        try (MockedStatic<AudioSystem> audio = mockStatic(AudioSystem.class);
              SoundManager manager = new SoundManager()) {
            mockStreams(audio);
            audio.when(AudioSystem::getClip).thenReturn(failed).thenAnswer(invocation -> newClip());
            manager.loadSoundFiles();
            verify(failed).close();
            manager.playSoundNoMute(SoundType.BING_CHAT);
            verify(failed, never()).start();
            manager.playSoundNoMute(SoundType.BING_PING);
            verify(clips.getLast()).start();
        }
        verify(failed).close();
        clips.forEach(clip -> verify(clip).close());
    }

    @Test
    void missingSoundDoesNotShiftOtherSoundsOrBypassMute() {
        GUIPreferences preferences = GUIPreferences.getInstance();
        String chat = preferences.getSoundBingFilenameChat();
        boolean muted = preferences.getSoundMuteMyTurn();
        try (MockedStatic<AudioSystem> audio = mockStatic(AudioSystem.class);
              SoundManager manager = new SoundManager()) {
            mockStreams(audio);
            audio.when(AudioSystem::getClip).thenAnswer(invocation -> newClip());
            preferences.setSoundBingFilenameChat("");
            preferences.setSoundMuteMyTurn(true);
            manager.loadSoundFiles();
            assertEquals(3, clips.size());
            manager.playSoundNoMute(SoundType.BING_CHAT);
            manager.playSound(SoundType.BING_MY_TURN);
            clips.forEach(clip -> verify(clip, never()).start());
            manager.playSoundNoMute(SoundType.BING_MY_TURN);
            verify(clips.getFirst()).start();
        } finally {
            preferences.setSoundBingFilenameChat(chat);
            preferences.setSoundMuteMyTurn(muted);
        }
        clips.forEach(clip -> verify(clip).close());
    }
}
