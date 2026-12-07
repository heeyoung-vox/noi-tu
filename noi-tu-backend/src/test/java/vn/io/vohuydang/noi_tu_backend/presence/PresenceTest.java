package vn.io.vohuydang.noi_tu_backend.presence;

import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import vn.io.vohuydang.noi_tu_backend.game.SoloGames;
import vn.io.vohuydang.noi_tu_backend.match.MatchQueue;
import vn.io.vohuydang.noi_tu_backend.room.Rooms;

class PresenceTest {

    private final Rooms rooms = mock(Rooms.class);
    private final MatchQueue queue = mock(MatchQueue.class);
    private final SoloGames solo = mock(SoloGames.class);
    private final Presence presence = new Presence(rooms, queue, solo);

    @Test
    void aPlayerIsAwayOnlyWhenTheirLastSessionCloses() {
        presence.connected("p", "tab1");
        presence.connected("p", "tab2");

        presence.disconnected("p", "tab1");
        verify(rooms, never()).markAway("p");

        presence.disconnected("p", "tab2");
        verify(rooms).markAway("p");
        verify(queue).markAway("p");
        verify(solo).markAway("p");
    }

    @Test
    void connectingAgainAfterBeingAwayMarksThemPresent() {
        presence.connected("p", "tab1");
        presence.disconnected("p", "tab1");
        clearInvocations(rooms, queue, solo);

        presence.connected("p", "tab2");

        verify(rooms).markPresent("p");
        verify(queue).markPresent("p");
        verify(solo).markPresent("p");
    }

    @Test
    void closingAnUnknownSessionDoesNothing() {
        presence.disconnected("p", "ghost");

        verify(rooms, never()).markAway("p");
    }
}
