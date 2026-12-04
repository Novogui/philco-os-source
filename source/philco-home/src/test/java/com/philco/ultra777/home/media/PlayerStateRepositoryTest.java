package com.philco.ultra777.home.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import com.philco.ultra777.home.media.PlaybackState.Status;
import com.philco.ultra777.home.media.PlayerStateRepository.Observer;

/**
 * Testes do repositorio singleton. Isolamento: registra/remove o proprio observer;
 * nao depende do estado inicial (que e compartilhado entre suites).
 */
public class PlayerStateRepositoryTest {

    @After public void tearDown() {
        PlayerStateRepository.get().removeObserver(observer);
    }

    private int notifications;
    private PlaybackState last;
    private final Observer observer = new Observer() {
        @Override public void onStateChanged(PlaybackState state) {
            notifications++;
            last = state;
        }
    };

    @Test public void singleton() {
        assertSame(PlayerStateRepository.get(), PlayerStateRepository.get());
    }

    @Test public void getStateNuncaNull() {
        // singleton compartilhado: outro teste pode ter publicado antes; so garante nao-null.
        assertTrue(PlayerStateRepository.get().getState() != null);
    }

    @Test public void publishNotificaObserver() {
        notifications = 0;
        PlayerStateRepository.get().addObserver(observer);
        PlaybackState published = new PlaybackState(Status.PLAYING, null, 500, 1500);
        PlayerStateRepository.get().publish(published);

        assertEquals(1, notifications);
        assertSame(published, last);
        assertSame(published, PlayerStateRepository.get().getState());
    }

    @Test public void addObserverIgnoraNull() {
        PlayerStateRepository.get().addObserver(null); // nao deve lançar
    }

    @Test public void removeObserverParaNotificacao() {
        notifications = 0;
        PlayerStateRepository.get().addObserver(observer);
        PlayerStateRepository.get().publish(new PlaybackState(Status.PLAYING, null, 1, 1));
        int afterAdd = notifications;
        assertTrue(afterAdd >= 1);

        PlayerStateRepository.get().removeObserver(observer);
        PlayerStateRepository.get().publish(new PlaybackState(Status.PAUSED, null, 2, 2));
        assertEquals(afterAdd, notifications); // nao recebeu mais
    }
}